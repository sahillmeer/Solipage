package org.solipage.app.data.pdf

import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfNormalizedRect
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin 2D point and rectangle types so PDF highlight geometry can be
 * thoroughly JVM unit-tested without Android framework stubs.
 */
data class PdfPoint(val x: Float, val y: Float)

data class PdfPointRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

enum class PdfHighlightMode(val label: String) {
    TEXT("Text"),
    REGION("Region")
}

/**
 * Result of a native PDF text-selection query on a single page.
 */
data class PdfTextSelectionResult(
    val selectedText: String,
    val normalizedRects: List<PdfNormalizedRect>
)

/**
 * Draft PDF highlight captured on-page before persisting to Room.
 */
data class PdfHighlightDraft(
    val pageIndex: Int,
    val rects: List<PdfNormalizedRect>,
    val selectedText: String,
    val usedRegionFallback: Boolean = false
)

/**
 * Recorded on-screen bounds of a rendered PDF page inside the reader container
 * (in root coordinates, reflecting current zoom, pan, scroll, and rotation).
 */
data class PdfPageScreenBounds(
    val pageIndex: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(x: Float, y: Float): Boolean {
        return width > 0f && height > 0f && x in left..right && y in top..bottom
    }
}

/**
 * Pure coordinate conversion, normalization, hit-testing, theme tinting,
 * and per-page grouping helpers for PDF highlights.
 */
object PdfHighlightMath {

    /**
     * Converts a user drag in local page pixel space into a strictly valid normalized `[0..1]`
     * rectangle, returning `null` if page dimensions are invalid or the drag is too tiny.
     */
    fun normalizeDragRect(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        pageWidthPx: Float,
        pageHeightPx: Float,
        minNormalizedSpan: Float = 0.015f
    ): PdfNormalizedRect? {
        if (!pageWidthPx.isFinite() || !pageHeightPx.isFinite() || pageWidthPx <= 0f || pageHeightPx <= 0f) {
            return null
        }
        if (!startX.isFinite() || !startY.isFinite() || !endX.isFinite() || !endY.isFinite()) {
            return null
        }
        val left = (min(startX, endX) / pageWidthPx).coerceIn(0f, 1f)
        val right = (max(startX, endX) / pageWidthPx).coerceIn(0f, 1f)
        val top = (min(startY, endY) / pageHeightPx).coerceIn(0f, 1f)
        val bottom = (max(startY, endY) / pageHeightPx).coerceIn(0f, 1f)

        if ((right - left) < minNormalizedSpan || (bottom - top) < minNormalizedSpan) {
            return null
        }
        val rect = PdfNormalizedRect(left = left, top = top, right = right, bottom = bottom)
        return rect.takeIf { it.isValid() }
    }

    /**
     * Converts native `PdfRenderer` / `PdfRendererPreV` text bounds (PDF page points)
     * into clamped, strictly valid normalized `[0..1]` rectangles.
     */
    fun normalizePageBounds(
        bounds: List<PdfPointRect>,
        pageWidthPt: Float,
        pageHeightPt: Float
    ): List<PdfNormalizedRect> {
        if (!pageWidthPt.isFinite() || !pageHeightPt.isFinite() || pageWidthPt <= 0f || pageHeightPt <= 0f) {
            return emptyList()
        }
        return bounds.mapNotNull { b ->
            if (!b.left.isFinite() || !b.top.isFinite() || !b.right.isFinite() || !b.bottom.isFinite()) {
                return@mapNotNull null
            }
            val l = (min(b.left, b.right) / pageWidthPt).coerceIn(0f, 1f)
            val r = (max(b.left, b.right) / pageWidthPt).coerceIn(0f, 1f)
            val t = (min(b.top, b.bottom) / pageHeightPt).coerceIn(0f, 1f)
            val bt = (max(b.top, b.bottom) / pageHeightPt).coerceIn(0f, 1f)
            PdfNormalizedRect(l, t, r, bt).takeIf { it.isValid() }
        }
    }

    /**
     * Converts a normalized `[0..1]` rectangle back to pixel coordinates for Canvas drawing.
     */
    fun normalizedToCanvasRect(
        rect: PdfNormalizedRect,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): PdfPointRect {
        return PdfPointRect(
            left = rect.left * canvasWidthPx,
            top = rect.top * canvasHeightPx,
            right = rect.right * canvasWidthPx,
            bottom = rect.bottom * canvasHeightPx
        )
    }

    /**
     * Converts a screen/root pointer coordinate to normalized `[0..1]` page space using
     * the page's transformed screen bounds (accounting for zoom, pan, scroll, and rotation).
     */
    fun screenToNormalizedPoint(
        screenX: Float,
        screenY: Float,
        bounds: PdfPageScreenBounds
    ): PdfPoint? {
        if (!screenX.isFinite() || !screenY.isFinite() || !bounds.contains(screenX, screenY)) {
            return null
        }
        val normX = ((screenX - bounds.left) / bounds.width).coerceIn(0f, 1f)
        val normY = ((screenY - bounds.top) / bounds.height).coerceIn(0f, 1f)
        return PdfPoint(normX, normY)
    }

    /**
     * Converts a normalized point `[0..1]` to integer PDF page coordinates `(0..width, 0..height)`.
     */
    fun normalizedToPagePoint(
        normX: Float,
        normY: Float,
        pageWidthPt: Int,
        pageHeightPt: Int
    ): Pair<Int, Int> {
        val safeW = pageWidthPt.coerceAtLeast(1)
        val safeH = pageHeightPt.coerceAtLeast(1)
        val x = (normX.coerceIn(0f, 1f) * safeW).toInt().coerceIn(0, safeW)
        val y = (normY.coerceIn(0f, 1f) * safeH).toInt().coerceIn(0, safeH)
        return x to y
    }

    /**
     * Hit-tests a normalized page tap coordinate against the highlights on that page.
     * Uses small padding for comfortable touch targeting and prefers the smallest-area
     * matching rectangle when highlights overlap.
     */
    fun hitTest(
        pageHighlights: List<HighlightItem>,
        normX: Float,
        normY: Float,
        padding: Float = 0.012f
    ): HighlightItem? {
        if (!normX.isFinite() || !normY.isFinite() || normX !in 0f..1f || normY !in 0f..1f) {
            return null
        }
        var bestMatch: HighlightItem? = null
        var bestArea = Float.MAX_VALUE

        for (item in pageHighlights) {
            for (rect in item.rects) {
                if (!rect.isValid()) continue
                val hitLeft = (rect.left - padding).coerceAtLeast(0f)
                val hitRight = (rect.right + padding).coerceAtMost(1f)
                val hitTop = (rect.top - padding).coerceAtLeast(0f)
                val hitBottom = (rect.bottom + padding).coerceAtMost(1f)
                if (normX in hitLeft..hitRight && normY in hitTop..hitBottom) {
                    val area = (rect.right - rect.left) * (rect.bottom - rect.top)
                    if (area < bestArea) {
                        bestArea = area
                        bestMatch = item
                    }
                }
            }
        }
        return bestMatch
    }

    /**
     * Pre-groups stored highlights by zero-based PDF page index so frame rendering
     * performs O(1) lookup without querying the database.
     */
    fun groupHighlightsByPage(
        documentId: Long,
        highlights: List<HighlightItem>,
        pageCount: Int
    ): Map<Int, List<HighlightItem>> {
        if (pageCount <= 0 || highlights.isEmpty()) return emptyMap()
        val grouped = LinkedHashMap<Int, MutableList<HighlightItem>>()
        for (item in highlights) {
            if (item.id <= 0L) continue
            if (item.documentId != documentId) continue
            if (item.format != DocumentFormat.PDF) continue
            val pageIndex = item.pageIndex ?: continue
            if (pageIndex !in 0 until pageCount) continue
            val validRects = item.rects.filter { it.isValid() }
            if (validRects.isEmpty()) continue
            val sanitized = if (validRects.size == item.rects.size) item else item.copy(rects = validRects)
            grouped.getOrPut(pageIndex) { ArrayList() }.add(sanitized)
        }
        return grouped
    }

    fun findTargetHighlight(
        highlights: List<HighlightItem>,
        targetId: Long?
    ): HighlightItem? {
        if (targetId == null || targetId <= 0L) return null
        return highlights.find {
            it.id == targetId &&
                it.format == DocumentFormat.PDF &&
                it.pageIndex != null &&
                it.rects.any { r -> r.isValid() }
        }
    }

    /**
     * Computes theme-appropriate fill base color hex and opacity so highlights remain legible
     * over Original white pages, Warm Paper cream pages, and Dark Reading charcoal pages.
     */
    fun baseTintHex(color: HighlightColor, theme: PdfAppearanceTheme): Long {
        return when (theme) {
            PdfAppearanceTheme.DARK_READING -> color.darkHex
            PdfAppearanceTheme.ORIGINAL, PdfAppearanceTheme.WARM_PAPER -> color.lightHex
        }
    }

    fun overlayFillAlpha(theme: PdfAppearanceTheme): Float {
        return when (theme) {
            PdfAppearanceTheme.ORIGINAL -> 0.34f
            PdfAppearanceTheme.WARM_PAPER -> 0.36f
            PdfAppearanceTheme.DARK_READING -> 0.30f
        }
    }

    fun displayLabel(item: HighlightItem): String {
        val clean = item.selectedText.trim()
        if (clean.isNotEmpty()) return clean
        val pageLabel = item.pageNumberOneBased?.let { " · Page $it" }.orEmpty()
        return "Highlighted region$pageLabel"
    }

    fun defaultHighlightMode(capability: PdfHighlightCapability): PdfHighlightMode {
        return if (capability.supportsNativeTextSelection) PdfHighlightMode.TEXT else PdfHighlightMode.REGION
    }
}
