package org.solipage.app.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext

sealed class PdfOpenResult {
    data class Success(val document: PdfRendererDocument) : PdfOpenResult()
    data class Failure(val error: PdfOpenError) : PdfOpenResult()
}

/**
 * Thread-safe wrapper around Android's native [PdfRenderer].
 *
 * - Opens directly from SAF [ParcelFileDescriptor] without copying the PDF into memory.
 * - Serializes all native [PdfRenderer] calls through a [Mutex] on a confined single-thread
 *   IO dispatcher (required because [PdfRenderer] allows only one open page at a time).
 * - Caches page dimensions lazily and renders pages to bounded ARGB_8888 bitmaps stored in
 *   a memory-budgeted LRU cache.
 */
class PdfRendererDocument private constructor(
    private val fileDescriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    cacheBudgetBytes: Long
) : Closeable {

    val pageCount: Int = renderer.pageCount
    val selectionCapability: PdfHighlightCapability = PdfSelectionCapabilities.detect()

    private val mutex = Mutex()
    private val closed = AtomicBoolean(false)
    private var preVSelectionSession: Closeable? = null
    private val pageSizes = HashMap<Int, PdfPageSize>()
    private val bitmapCache = PdfBitmapLruCache<Bitmap>(
        maxBytes = cacheBudgetBytes,
        sizeOf = { it.allocationByteCount.toLong() }
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val renderDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val cleanupScope = CoroutineScope(SupervisorJob() + renderDispatcher)
    private val resourcesReleased = AtomicBoolean(false)

    fun isClosed(): Boolean = closed.get()

    fun getCachedPageSize(pageIndex: Int): PdfPageSize? {
        synchronized(pageSizes) {
            return pageSizes[pageIndex]
        }
    }

    fun getCachedBitmap(
        pageIndex: Int,
        requestedWidthPx: Int,
        theme: PdfAppearanceTheme = PdfAppearanceTheme.ORIGINAL
    ): Bitmap? {
        if (closed.get()) return null
        val key = PdfCacheKey.from(pageIndex, requestedWidthPx, theme)
        return bitmapCache.get(key)
    }

    suspend fun getPageSize(pageIndex: Int): PdfPageSize {
        if (pageIndex !in 0 until pageCount || closed.get()) return PdfPageSize.DEFAULT_LETTER
        getCachedPageSize(pageIndex)?.let { return it }

        return withContext(renderDispatcher) {
            coroutineContext.ensureActive()
            if (closed.get()) return@withContext PdfPageSize.DEFAULT_LETTER
            mutex.withLock {
                if (closed.get()) return@withLock PdfPageSize.DEFAULT_LETTER
                synchronized(pageSizes) {
                    pageSizes[pageIndex]?.let { return@withLock it }
                }
                val measured = runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        PdfPageSize(page.width, page.height)
                    }
                }.getOrDefault(PdfPageSize.DEFAULT_LETTER)
                synchronized(pageSizes) {
                    pageSizes[pageIndex] = measured
                }
                measured
            }
        }
    }

    suspend fun renderPage(
        pageIndex: Int,
        viewportWidthPx: Int,
        zoomFactor: Float = 1f,
        theme: PdfAppearanceTheme = PdfAppearanceTheme.ORIGINAL
    ): Bitmap? {
        if (pageIndex !in 0 until pageCount || closed.get()) return null
        val bucketedWidth = (viewportWidthPx * ReaderNavigationMath.renderZoomBucket(zoomFactor)).toInt()
        val themedKey = PdfCacheKey.from(pageIndex, bucketedWidth, theme)
        bitmapCache.get(themedKey)?.let { return it }

        val originalKey = PdfCacheKey.from(pageIndex, bucketedWidth, PdfAppearanceTheme.ORIGINAL)
        var rawBitmap = bitmapCache.get(originalKey)

        if (rawBitmap == null) {
            rawBitmap = withContext(renderDispatcher) {
                coroutineContext.ensureActive()
                if (closed.get()) return@withContext null

                mutex.withLock {
                    coroutineContext.ensureActive()
                    if (closed.get()) return@withLock null
                    bitmapCache.get(originalKey)?.let { return@withLock it }

                    val rendered = runCatching {
                        renderer.openPage(pageIndex).use { page ->
                            val pageSize = PdfPageSize(page.width, page.height)
                            synchronized(pageSizes) {
                                pageSizes[pageIndex] = pageSize
                            }
                            val (bmpWidth, bmpHeight) = pageSize.targetBitmapSize(
                                viewportWidthPx = originalKey.widthBucketPx,
                                zoomFactor = 1f
                            )
                            coroutineContext.ensureActive()

                            val bitmap = Bitmap.createBitmap(
                                bmpWidth,
                                bmpHeight,
                                Bitmap.Config.ARGB_8888
                            )
                            // PDFs have transparent backgrounds by default; fill crisp white sheet.
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)

                            page.render(
                                bitmap,
                                null,
                                null,
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                            )
                            bitmap
                        }
                    }.getOrNull()

                    if (rendered != null && !closed.get()) {
                        bitmapCache.put(originalKey, rendered)
                    }
                    rendered
                }
            }
        }

        val base = rawBitmap ?: return null
        if (theme == PdfAppearanceTheme.ORIGINAL || closed.get()) return base

        // Run colour transformation on Dispatchers.Default so neither the UI thread
        // nor the single-threaded PdfRenderer mutex is blocked.
        return withContext(Dispatchers.Default) {
            coroutineContext.ensureActive()
            if (closed.get()) return@withContext null
            bitmapCache.get(themedKey)?.let { return@withContext it }

            val transformed = PdfColorTransformer.transformBitmap(base, theme)
            if (!closed.get()) {
                bitmapCache.put(themedKey, transformed)
            }
            transformed
        }
    }

    /**
     * Queries native PDF text selection on API 35+ ([PdfRenderer.Page]) or API 31–34 with
     * S SDK Extension >= 13 ([android.graphics.pdf.PdfRendererPreV.Page]).
     *
     * Returns `null` on unsupported OS versions or when the selected area has no text layer
     * (e.g. scanned PDFs), allowing the UI to fall back seamlessly to manual region highlighting.
     */
    suspend fun selectText(
        pageIndex: Int,
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ): PdfTextSelectionResult? {
        if (pageIndex !in 0 until pageCount || closed.get()) return null
        if (!selectionCapability.supportsNativeTextSelection) return null

        return withContext(renderDispatcher) {
            coroutineContext.ensureActive()
            if (closed.get()) return@withContext null

            mutex.withLock {
                coroutineContext.ensureActive()
                if (closed.get()) return@withLock null

                when (selectionCapability) {
                    PdfHighlightCapability.NATIVE_PDF_RENDERER -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                            runCatching {
                                renderer.openPage(pageIndex).use { page ->
                                    PdfNativeSelectionApi35.selectText(
                                        page = page,
                                        startNormX = startNormX,
                                        startNormY = startNormY,
                                        endNormX = endNormX,
                                        endNormY = endNormY
                                    )
                                }
                            }.getOrNull()
                        } else {
                            null
                        }
                    }

                    PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val session = preVSelectionSession
                                ?: PdfNativeSelectionPreV.openSession(fileDescriptor)
                                    ?.also { preVSelectionSession = it }
                                ?: return@withLock null
                            PdfNativeSelectionPreV.selectTextFromSession(
                                session = session,
                                pageIndex = pageIndex,
                                startNormX = startNormX,
                                startNormY = startNormY,
                                endNormX = endNormX,
                                endNormY = endNormY
                            )
                        } else {
                            null
                        }
                    }

                    PdfHighlightCapability.REGION_ONLY -> null
                }
            }
        }
    }

    fun trimCache() {
        bitmapCache.clear()
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        bitmapCache.clear()
        // Release native PdfRenderer & PFD on the confined render dispatcher after any
        // in-flight page.render() completes, preventing PDFium crashes and main-thread stalls.
        cleanupScope.launch {
            mutex.withLock {
                if (resourcesReleased.compareAndSet(false, true)) {
                    runCatching { preVSelectionSession?.close() }
                    preVSelectionSession = null
                    runCatching { renderer.close() }
                    runCatching { fileDescriptor.close() }
                }
            }
        }
    }

    companion object {
        suspend fun openFromUri(context: Context, uriString: String?): PdfOpenResult {
            if (uriString.isNullOrBlank()) {
                return PdfOpenResult.Failure(PdfOpenError.MissingUri)
            }
            return withContext(Dispatchers.IO) {
                val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                    ?: return@withContext PdfOpenResult.Failure(PdfOpenError.MissingUri)

                val pfd = try {
                    context.contentResolver.openFileDescriptor(uri, "r")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext PdfOpenResult.Failure(mapOpenDescriptorException(e))
                }

                if (pfd == null) {
                    return@withContext PdfOpenResult.Failure(PdfOpenError.UnreadableStream)
                }

                if (!coroutineContext.isActive) {
                    runCatching { pfd.close() }
                    return@withContext PdfOpenResult.Failure(PdfOpenError.Unknown("Opening cancelled."))
                }

                val opened = openFromFileDescriptor(pfd)
                if (opened is PdfOpenResult.Success && !coroutineContext.isActive) {
                    opened.document.close()
                }
                opened
            }
        }

        internal fun mapOpenDescriptorException(error: Throwable): PdfOpenError = when (error) {
            is CancellationException -> throw error
            is SecurityException -> PdfOpenError.PermissionDenied
            is FileNotFoundException -> PdfOpenError.FileNotFound
            is IllegalArgumentException -> PdfOpenError.MissingUri
            is IOException -> PdfOpenError.Unknown(error.localizedMessage)
            else -> PdfOpenError.Unknown(error.localizedMessage)
        }

        fun openFromFileDescriptor(pfd: ParcelFileDescriptor): PdfOpenResult {
            return try {
                val renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) {
                    runCatching { renderer.close() }
                    runCatching { pfd.close() }
                    return PdfOpenResult.Failure(PdfOpenError.EmptyDocument)
                }
                val budget = PdfBitmapLruCache.recommendedCacheBudgetBytes(
                    Runtime.getRuntime().maxMemory()
                )
                PdfOpenResult.Success(
                    PdfRendererDocument(
                        fileDescriptor = pfd,
                        renderer = renderer,
                        cacheBudgetBytes = budget
                    )
                )
            } catch (e: CancellationException) {
                runCatching { pfd.close() }
                throw e
            } catch (_: SecurityException) {
                runCatching { pfd.close() }
                PdfOpenResult.Failure(PdfOpenError.PasswordProtected)
            } catch (_: IOException) {
                runCatching { pfd.close() }
                PdfOpenResult.Failure(PdfOpenError.InvalidOrCorrupt)
            } catch (_: IllegalArgumentException) {
                runCatching { pfd.close() }
                PdfOpenResult.Failure(PdfOpenError.InvalidOrCorrupt)
            } catch (e: Exception) {
                runCatching { pfd.close() }
                PdfOpenResult.Failure(PdfOpenError.Unknown(e.localizedMessage))
            }
        }
    }
}
