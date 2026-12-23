package org.solipage.app.data.pdf

import org.solipage.app.data.reader.PageTurnFormat
import org.solipage.app.data.reader.PageTurnPolicy
import org.solipage.app.domain.PageTransitionStyle
import kotlin.math.max
import kotlin.math.roundToInt

enum class ReaderScrollMode(val label: String) {
    HORIZONTAL("Paged"),
    VERTICAL("Scroll")
}

data class PdfPageSize(
    val widthPt: Int,
    val heightPt: Int
) {
    val aspectRatio: Float
        get() = if (widthPt > 0 && heightPt > 0) widthPt.toFloat() / heightPt.toFloat() else DEFAULT_ASPECT_RATIO

    /**
     * Computes a bounded pixel bitmap size preserving the page's exact aspect ratio.
     * Prevents excessive allocations on modest Android devices even at high zoom.
     */
    fun targetBitmapSize(
        viewportWidthPx: Int,
        zoomFactor: Float = 1f,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        minWidthPx: Int = DEFAULT_MIN_WIDTH_PX
    ): Pair<Int, Int> {
        val safeViewport = viewportWidthPx.coerceAtLeast(minWidthPx)
        val safeZoom = zoomFactor.coerceIn(1f, 2.5f)
        val ratio = aspectRatio.coerceIn(0.25f, 4.0f)

        var width = (safeViewport * safeZoom).roundToInt().coerceAtLeast(minWidthPx)
        var height = (width / ratio).roundToInt().coerceAtLeast(1)

        val longest = max(width, height)
        if (longest > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / longest.toFloat()
            width = (width * scale).roundToInt().coerceAtLeast(1)
            height = (height * scale).roundToInt().coerceAtLeast(1)
        }
        return width to height
    }

    companion object {
        const val DEFAULT_WIDTH_PT = 612
        const val DEFAULT_HEIGHT_PT = 792
        const val DEFAULT_ASPECT_RATIO = DEFAULT_WIDTH_PT.toFloat() / DEFAULT_HEIGHT_PT.toFloat()
        const val DEFAULT_MAX_DIMENSION_PX = 2200
        const val DEFAULT_MIN_WIDTH_PX = 180

        val DEFAULT_LETTER = PdfPageSize(DEFAULT_WIDTH_PT, DEFAULT_HEIGHT_PT)
    }
}

sealed class PdfOpenError(val title: String, val message: String, val canRetry: Boolean = false) {
    data object MissingUri : PdfOpenError(
        title = "Missing file reference",
        message = "This entry does not have a valid file address. Remove it and import the document again."
    )

    data object PermissionDenied : PdfOpenError(
        title = "Access unavailable",
        message = "Solipage no longer has permission to read this file. Re-import it from your library to restore access.",
        canRetry = true
    )

    data object FileNotFound : PdfOpenError(
        title = "Document not found",
        message = "The original file may have been moved or deleted from your device."
    )

    data object PasswordProtected : PdfOpenError(
        title = "Password protected",
        message = "Encrypted PDFs cannot be opened in this version of Solipage yet."
    )

    data object InvalidOrCorrupt : PdfOpenError(
        title = "Unable to open PDF",
        message = "This file does not appear to be a valid PDF document or may be damaged."
    )

    data object EmptyDocument : PdfOpenError(
        title = "Empty PDF",
        message = "This PDF document contains no readable pages."
    )

    data object UnreadableStream : PdfOpenError(
        title = "Unreadable file",
        message = "Android's file provider did not supply a readable document stream.",
        canRetry = true
    )

    data class Unknown(val detail: String?) : PdfOpenError(
        title = "Could not open document",
        message = detail?.takeIf { it.isNotBlank() }
            ?: "An unexpected error occurred while opening this PDF.",
        canRetry = true
    )
}

data class PdfCacheKey(
    val pageIndex: Int,
    val widthBucketPx: Int,
    val theme: PdfAppearanceTheme = PdfAppearanceTheme.ORIGINAL
) {
    companion object {
        /**
         * Buckets requested widths into 128px steps so tiny layout jitter or zoom ticks
         * reuse cached bitmaps instead of thrashing allocations.
         */
        fun from(
            pageIndex: Int,
            requestedWidthPx: Int,
            theme: PdfAppearanceTheme = PdfAppearanceTheme.ORIGINAL
        ): PdfCacheKey {
            val safe = requestedWidthPx.coerceAtLeast(128)
            val bucket = ((safe + 127) / 128) * 128
            return PdfCacheKey(pageIndex = pageIndex, widthBucketPx = bucket, theme = theme)
        }
    }
}

/**
 * Pure-Kotlin bounded LRU cache for rendered PDF page bitmaps.
 *
 * API 26+ memory safety note: entries are dropped without calling Bitmap.recycle(),
 * avoiding "trying to use a recycled bitmap" crashes if Compose still holds a reference
 * during rapid flings or orientation changes. Android's NativeAllocationRegistry reclaims
 * native pixel memory automatically once unreachable.
 */
class PdfBitmapLruCache<V : Any>(
    private val maxBytes: Long,
    private val sizeOf: (V) -> Long,
    private val onEvict: ((PdfCacheKey, V) -> Unit)? = null
) {
    private val map = LinkedHashMap<PdfCacheKey, V>(16, 0.75f, true)
    private var currentBytes: Long = 0L

    @Synchronized
    fun get(key: PdfCacheKey): V? = map[key]

    @Synchronized
    fun put(key: PdfCacheKey, value: V) {
        val entryBytes = sizeOf(value).coerceAtLeast(1L)
        if (entryBytes > maxBytes) {
            onEvict?.invoke(key, value)
            return
        }
        val previous = map.put(key, value)
        if (previous != null) {
            currentBytes -= sizeOf(previous).coerceAtLeast(1L)
        }
        currentBytes += entryBytes
        trimToSize()
    }

    @Synchronized
    fun remove(key: PdfCacheKey): V? {
        val removed = map.remove(key) ?: return null
        currentBytes -= sizeOf(removed).coerceAtLeast(1L)
        onEvict?.invoke(key, removed)
        return removed
    }

    @Synchronized
    fun clear() {
        if (onEvict != null) {
            map.entries.forEach { (k, v) -> onEvict.invoke(k, v) }
        }
        map.clear()
        currentBytes = 0L
    }

    @Synchronized
    fun sizeBytes(): Long = currentBytes

    @Synchronized
    fun entryCount(): Int = map.size

    private fun trimToSize() {
        val iterator = map.entries.iterator()
        while (currentBytes > maxBytes && iterator.hasNext()) {
            val oldest = iterator.next()
            iterator.remove()
            currentBytes -= sizeOf(oldest.value).coerceAtLeast(1L)
            onEvict?.invoke(oldest.key, oldest.value)
        }
    }

    companion object {
        fun recommendedCacheBudgetBytes(maxHeapBytes: Long): Long {
            val eighth = maxHeapBytes / 8L
            return eighth.coerceIn(24L * 1024L * 1024L, 64L * 1024L * 1024L)
        }
    }
}

enum class EffectivePageTransition {
    INSTANT,
    SLIDE,
    PAGE_CURL,
    FLIP_3D
}

data class TransitionResolution(
    val requested: PageTransitionStyle,
    val effective: EffectivePageTransition,
    val isFallback: Boolean
)

/**
 * Maps persisted transition preferences to effective PDF transitions via [PageTurnPolicy].
 */
object PdfTransitionPolicy {
    fun resolve(
        style: PageTransitionStyle,
        reducedMotion: Boolean,
        scrollMode: ReaderScrollMode = ReaderScrollMode.HORIZONTAL
    ): TransitionResolution {
        val resolved = PageTurnPolicy.resolve(
            style = style,
            reducedMotion = reducedMotion,
            scrollMode = scrollMode,
            format = PageTurnFormat.PDF
        )
        return TransitionResolution(
            requested = resolved.requested,
            effective = resolved.effective,
            isFallback = resolved.isFallback
        )
    }
}

/**
 * Pure navigation & zoom math helpers shared across UI and JVM tests.
 */
object ReaderNavigationMath {
    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 4f
    const val DOUBLE_TAP_ZOOM = 2.2f

    fun clampPageIndex(pageIndex: Int, pageCount: Int): Int {
        if (pageCount <= 0) return 0
        return pageIndex.coerceIn(0, pageCount - 1)
    }

    fun oneBasedToZeroBased(pageNumber: Int, pageCount: Int): Int {
        return clampPageIndex(pageNumber - 1, pageCount)
    }

    fun zeroBasedToOneBased(pageIndex: Int, pageCount: Int): Int {
        if (pageCount <= 0) return 1
        return clampPageIndex(pageIndex, pageCount) + 1
    }

    fun nextPageIndex(currentIndex: Int, pageCount: Int): Int {
        return clampPageIndex(currentIndex + 1, pageCount)
    }

    fun previousPageIndex(currentIndex: Int, pageCount: Int): Int {
        return clampPageIndex(currentIndex - 1, pageCount)
    }

    fun parsePageJumpInput(raw: String, pageCount: Int): Int? {
        if (pageCount <= 0) return null
        val parsed = raw.trim().toIntOrNull() ?: return null
        return if (parsed in 1..pageCount) parsed else null
    }

    fun clampZoom(scale: Float): Float = scale.coerceIn(MIN_ZOOM, MAX_ZOOM)

    fun toggleDoubleTapZoom(currentZoom: Float): Float {
        return if (currentZoom > 1.15f) MIN_ZOOM else DOUBLE_TAP_ZOOM
    }

    fun clampPanOffset(
        offsetPx: Float,
        contentSizePx: Float,
        zoom: Float
    ): Float {
        if (zoom <= 1.001f || contentSizePx <= 0f) return 0f
        val maxPan = ((zoom - 1f) * contentSizePx) / 2f
        return offsetPx.coerceIn(-maxPan, maxPan)
    }

    fun renderZoomBucket(zoom: Float): Float {
        return when {
            zoom <= 1.25f -> 1f
            zoom <= 2.0f -> 1.75f
            else -> 2.3f
        }
    }
}

/**
 * Prevents excessive SQLite writes during rapid page scrubbing or continuous vertical scroll.
 */
class ReadingProgressTracker(
    private val minIntervalMillis: Long = 800L
) {
    private var lastSavedPage: Int = -1
    private var lastSavedTotal: Int = -1
    private var lastSavedAtMillis: Long = 0L

    fun seed(initialPage: Int, initialTotal: Int) {
        lastSavedPage = initialPage
        lastSavedTotal = initialTotal
    }

    fun shouldPersist(
        page: Int,
        totalPages: Int,
        nowMillis: Long,
        force: Boolean = false
    ): Boolean {
        if (totalPages <= 0 || page <= 0) return false
        val changed = page != lastSavedPage || totalPages != lastSavedTotal
        if (!changed) return false
        if (!force && lastSavedAtMillis > 0L && (nowMillis - lastSavedAtMillis) < minIntervalMillis) {
            return false
        }
        return true
    }

    fun markPersisted(page: Int, totalPages: Int, nowMillis: Long) {
        lastSavedPage = page
        lastSavedTotal = totalPages
        lastSavedAtMillis = nowMillis
    }
}

/**
 * Lightweight PDF header & metadata inspection utility (pure JVM-testable).
 * Does not load whole PDF files into memory.
 */
object PdfHeaderInspector {
    private val PDF_MAGIC = "%PDF-".encodeToByteArray()

    fun hasPdfSignature(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < PDF_MAGIC.size) return false
        // Per PDF spec, %PDF- may appear within the first 1024 bytes.
        val limit = minOf(headerBytes.size - PDF_MAGIC.size, 1024)
        for (start in 0..limit) {
            var matched = true
            for (i in PDF_MAGIC.indices) {
                if (headerBytes[start + i] != PDF_MAGIC[i]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }

    fun looksEncrypted(sampleBytes: ByteArray): Boolean {
        val text = sampleBytes.decodeToString(throwOnInvalidSequence = false)
        return text.contains("/Encrypt")
    }
}
