package org.solipage.app.data.pdf

import android.graphics.Point
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.PdfRendererPreV
import android.graphics.pdf.models.selection.SelectionBoundary
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresExtension
import java.io.Closeable

/**
 * Isolated API-guarded bridges to Android's native PDF text selection APIs.
 *
 * Callers MUST check [PdfSelectionCapabilities.detect] before invoking these helpers
 * so older OS versions never attempt to resolve unavailable framework classes.
 */
internal object PdfNativeSelectionApi35 {
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun selectText(
        page: PdfRenderer.Page,
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ): PdfTextSelectionResult? {
        val width = page.width
        val height = page.height
        val (sx, sy) = PdfHighlightMath.normalizedToPagePoint(startNormX, startNormY, width, height)
        val (ex, ey) = PdfHighlightMath.normalizedToPagePoint(endNormX, endNormY, width, height)

        val selection = runCatching {
            page.selectContent(
                SelectionBoundary(Point(sx, sy)),
                SelectionBoundary(Point(ex, ey))
            )
        }.getOrNull() ?: return null

        val contents = selection.selectedTextContents
        if (contents.isEmpty()) return null

        val text = contents.joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+"), " ")
            .trim()
        val rawRects = contents.flatMap { content ->
            content.bounds.map { r -> PdfPointRect(r.left, r.top, r.right, r.bottom) }
        }
        val normalized = PdfHighlightMath.normalizePageBounds(rawRects, width.toFloat(), height.toFloat())
        if (text.isEmpty() || normalized.isEmpty()) return null
        return PdfTextSelectionResult(selectedText = text, normalizedRects = normalized)
    }
}

internal object PdfNativeSelectionPreV {
    @RequiresExtension(extension = Build.VERSION_CODES.S, version = 13)
    fun openSession(sourcePfd: ParcelFileDescriptor): Closeable? {
        return runCatching {
            val dup = ParcelFileDescriptor.dup(sourcePfd.fileDescriptor)
            try {
                val renderer = PdfRendererPreV(dup)
                PdfRendererPreVSession(dup, renderer)
            } catch (t: Throwable) {
                runCatching { dup.close() }
                throw t
            }
        }.getOrNull()
    }

    @RequiresExtension(extension = Build.VERSION_CODES.S, version = 13)
    fun selectTextFromSession(
        session: Closeable,
        pageIndex: Int,
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ): PdfTextSelectionResult? {
        val typed = session as? PdfRendererPreVSession ?: return null
        if (pageIndex !in 0 until typed.renderer.pageCount) return null
        return runCatching {
            typed.renderer.openPage(pageIndex).use { page ->
                selectText(page, startNormX, startNormY, endNormX, endNormY)
            }
        }.getOrNull()
    }

    @RequiresExtension(extension = Build.VERSION_CODES.S, version = 13)
    private class PdfRendererPreVSession(
        private val dupPfd: ParcelFileDescriptor,
        val renderer: PdfRendererPreV
    ) : Closeable {
        override fun close() {
            runCatching { renderer.close() }
            runCatching { dupPfd.close() }
        }
    }

    @RequiresExtension(extension = Build.VERSION_CODES.S, version = 13)
    fun selectText(
        page: PdfRendererPreV.Page,
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ): PdfTextSelectionResult? {
        val width = page.width
        val height = page.height
        val (sx, sy) = PdfHighlightMath.normalizedToPagePoint(startNormX, startNormY, width, height)
        val (ex, ey) = PdfHighlightMath.normalizedToPagePoint(endNormX, endNormY, width, height)

        val selection = runCatching {
            page.selectContent(
                SelectionBoundary(Point(sx, sy)),
                SelectionBoundary(Point(ex, ey))
            )
        }.getOrNull() ?: return null

        val contents = selection.selectedTextContents
        if (contents.isEmpty()) return null

        val text = contents.joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+"), " ")
            .trim()
        val rawRects = contents.flatMap { content ->
            content.bounds.map { r -> PdfPointRect(r.left, r.top, r.right, r.bottom) }
        }
        val normalized = PdfHighlightMath.normalizePageBounds(rawRects, width.toFloat(), height.toFloat())
        if (text.isEmpty() || normalized.isEmpty()) return null
        return PdfTextSelectionResult(selectedText = text, normalizedRects = normalized)
    }
}
