package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.PdfHighlightCapability
import org.solipage.app.data.pdf.PdfHighlightMath
import org.solipage.app.data.pdf.PdfHighlightMode
import org.solipage.app.data.pdf.PdfPageScreenBounds
import org.solipage.app.data.pdf.PdfPointRect
import org.solipage.app.data.pdf.PdfSelectionCapabilities
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfHighlightRectCodec
import org.solipage.app.domain.PdfNormalizedRect

class PdfHighlightSupportTest {

    private fun pdfHighlight(
        id: Long,
        documentId: Long = 10L,
        pageIndex: Int? = 2,
        rects: List<PdfNormalizedRect> = listOf(PdfNormalizedRect(0.1f, 0.2f, 0.6f, 0.25f)),
        color: HighlightColor = HighlightColor.AMBER,
        selectedText: String = "Measured clause",
        annotation: String = ""
    ): HighlightItem {
        return HighlightItem(
            id = id,
            documentId = documentId,
            format = DocumentFormat.PDF,
            color = color,
            selectedText = selectedText,
            annotation = annotation,
            pageIndex = pageIndex,
            rects = rects,
            createdAtMillis = 1_700_000_000_000L,
            updatedAtMillis = 1_700_000_000_000L
        )
    }

    @Test
    fun capabilityDetectionAndDefaultModeRespectApiAndSdkExtension() {
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(26, 0))
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(30, 15))
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(31, 12))
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(34, 12))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V, PdfSelectionCapabilities.resolveMode(31, 13))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V, PdfSelectionCapabilities.resolveMode(34, 14))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER, PdfSelectionCapabilities.resolveMode(35, 0))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER, PdfSelectionCapabilities.resolveMode(36, 15))

        assertEquals(PdfHighlightMode.REGION, PdfHighlightMath.defaultHighlightMode(PdfHighlightCapability.REGION_ONLY))
        assertEquals(PdfHighlightMode.TEXT, PdfHighlightMath.defaultHighlightMode(PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V))
        assertEquals(PdfHighlightMode.TEXT, PdfHighlightMath.defaultHighlightMode(PdfHighlightCapability.NATIVE_PDF_RENDERER))
    }

    @Test
    fun normalizeDragRectHandlesReverseDragsClampingAndRejectsTinyOrInvalidInputs() {
        val norm = PdfHighlightMath.normalizeDragRect(
            startX = 800f,
            startY = 600f,
            endX = 200f,
            endY = 200f,
            pageWidthPx = 1000f,
            pageHeightPx = 1000f
        )
        assertNotNull(norm)
        assertEquals(0.2f, norm!!.left, 0.0001f)
        assertEquals(0.2f, norm.top, 0.0001f)
        assertEquals(0.8f, norm.right, 0.0001f)
        assertEquals(0.6f, norm.bottom, 0.0001f)

        // Clamps out-of-bounds drag coordinates
        val clamped = PdfHighlightMath.normalizeDragRect(-50f, -20f, 1200f, 1300f, 1000f, 1000f)
        assertNotNull(clamped)
        assertEquals(0f, clamped!!.left, 0.0001f)
        assertEquals(0f, clamped.top, 0.0001f)
        assertEquals(1f, clamped.right, 0.0001f)
        assertEquals(1f, clamped.bottom, 0.0001f)

        // Rejects accidental tiny tap, invalid dimensions, and NaN/Inf
        assertNull(PdfHighlightMath.normalizeDragRect(100f, 100f, 105f, 105f, 1000f, 1000f))
        assertNull(PdfHighlightMath.normalizeDragRect(100f, 100f, 400f, 400f, 0f, 1000f))
        assertNull(PdfHighlightMath.normalizeDragRect(Float.NaN, 10f, 200f, 200f, 1000f, 1000f))
        assertNull(PdfHighlightMath.normalizeDragRect(10f, 10f, Float.POSITIVE_INFINITY, 200f, 1000f, 1000f))
    }

    @Test
    fun nativePagePointBoundsNormalizeAndConvertBackToCanvasCoordinates() {
        val pageWidthPt = 612f
        val pageHeightPt = 792f
        val normalized = PdfHighlightMath.normalizePageBounds(
            bounds = listOf(
                PdfPointRect(61.2f, 79.2f, 306f, 118.8f),
                PdfPointRect(100f, 200f, 100f, 220f), // zero-width invalid -> dropped
                PdfPointRect(Float.NaN, 0f, 50f, 50f) // NaN -> dropped
            ),
            pageWidthPt = pageWidthPt,
            pageHeightPt = pageHeightPt
        )
        assertEquals(1, normalized.size)
        val r = normalized.first()
        assertEquals(0.1f, r.left, 0.001f)
        assertEquals(0.1f, r.top, 0.001f)
        assertEquals(0.5f, r.right, 0.001f)
        assertEquals(0.15f, r.bottom, 0.001f)

        // Scaled portrait & rotated landscape canvases keep exact relative geometry
        val portrait = PdfHighlightMath.normalizedToCanvasRect(r, 1000f, 1400f)
        assertEquals(100f, portrait.left, 0.1f)
        assertEquals(140f, portrait.top, 0.1f)
        assertEquals(500f, portrait.right, 0.1f)
        assertEquals(210f, portrait.bottom, 0.1f)

        val landscape = PdfHighlightMath.normalizedToCanvasRect(r, 2000f, 1000f)
        assertEquals(200f, landscape.left, 0.1f)
        assertEquals(100f, landscape.top, 0.1f)
        assertEquals(1000f, landscape.right, 0.1f)
        assertEquals(150f, landscape.bottom, 0.1f)
    }

    @Test
    fun zoomAndPanScreenCoordinatesMapAccuratelyToNormalizedPagePointAndHitTest() {
        val highlight = pdfHighlight(
            id = 1L,
            rects = listOf(PdfNormalizedRect(0.25f, 0.40f, 0.75f, 0.50f))
        )
        // Base unzoomed bounds: 1000x1400 starting at (40, 120)
        // Simulated 2.0x zoom shifted by pan (-300, -400)
        val zoomedBounds = PdfPageScreenBounds(
            pageIndex = 2,
            left = -260f,
            top = -280f,
            right = 1740f,
            bottom = 2520f
        )
        // Center of highlight is (0.50, 0.45) -> screen (-260 + 1000, -280 + 1260) = (740, 980)
        val norm = PdfHighlightMath.screenToNormalizedPoint(740f, 980f, zoomedBounds)
        assertNotNull(norm)
        assertEquals(0.50f, norm!!.x, 0.001f)
        assertEquals(0.45f, norm.y, 0.001f)

        val hit = PdfHighlightMath.hitTest(listOf(highlight), norm.x, norm.y)
        assertEquals(1L, hit?.id)

        // Outside page bounds returns null
        assertNull(PdfHighlightMath.screenToNormalizedPoint(-300f, 500f, zoomedBounds))
        // Inside page but far from highlight returns null
        assertNull(PdfHighlightMath.hitTest(listOf(highlight), 0.10f, 0.90f))
    }

    @Test
    fun hitTestPrefersSmallestOverlappingHighlight() {
        val large = pdfHighlight(id = 1L, rects = listOf(PdfNormalizedRect(0.1f, 0.1f, 0.9f, 0.9f)))
        val small = pdfHighlight(id = 2L, rects = listOf(PdfNormalizedRect(0.4f, 0.4f, 0.6f, 0.5f)))
        val hit = PdfHighlightMath.hitTest(listOf(large, small), 0.5f, 0.45f)
        assertEquals(2L, hit?.id)
    }

    @Test
    fun groupHighlightsByPageFiltersInvalidRowsAndSupportsRestoration() {
        val validP0 = pdfHighlight(id = 1L, pageIndex = 0)
        val validP2 = pdfHighlight(id = 2L, pageIndex = 2)
        val otherDoc = pdfHighlight(id = 3L, documentId = 99L, pageIndex = 0)
        val epub = HighlightItem(
            id = 4L,
            documentId = 10L,
            format = DocumentFormat.EPUB,
            color = HighlightColor.ROSE,
            selectedText = "EPUB text",
            locatorJson = """{"href":"ch1.xhtml","type":"application/xhtml+xml"}""",
            createdAtMillis = 1L,
            updatedAtMillis = 1L
        )
        val outOfRangePage = pdfHighlight(id = 5L, pageIndex = 12)
        val negativePage = pdfHighlight(id = 6L, pageIndex = -1)
        val badRectOnly = pdfHighlight(id = 7L, pageIndex = 1, rects = listOf(PdfNormalizedRect(0.8f, 0.2f, 0.2f, 0.5f)))
        val mixedRects = pdfHighlight(
            id = 8L,
            pageIndex = 1,
            rects = listOf(
                PdfNormalizedRect(0.1f, 0.2f, 0.4f, 0.3f),
                PdfNormalizedRect(Float.NaN, 0.2f, 0.4f, 0.3f)
            )
        )

        val grouped = PdfHighlightMath.groupHighlightsByPage(
            documentId = 10L,
            highlights = listOf(validP0, validP2, otherDoc, epub, outOfRangePage, negativePage, badRectOnly, mixedRects),
            pageCount = 5
        )
        assertEquals(setOf(0, 1, 2), grouped.keys)
        assertEquals(listOf(1L), grouped[0]!!.map { it.id })
        assertEquals(listOf(8L), grouped[1]!!.map { it.id })
        assertEquals(1, grouped[1]!!.first().rects.size)
        assertEquals(listOf(2L), grouped[2]!!.map { it.id })
    }

    @Test
    fun codecRoundTripUpdatesAndDeletionPreserveIntegrity() {
        val rects = listOf(
            PdfNormalizedRect(0.1234f, 0.25f, 0.8765f, 0.3125f),
            PdfNormalizedRect(0.1f, 0.32f, 0.5f, 0.36f)
        )
        val encoded = PdfHighlightRectCodec.encode(rects)
        assertNotNull(encoded)
        val decoded = PdfHighlightRectCodec.decodeOrNull(encoded)
        assertNotNull(decoded)
        assertEquals(2, decoded!!.size)
        assertEquals(0.1234f, decoded[0].left, 0.0001f)

        val h1 = pdfHighlight(id = 1L, rects = decoded, color = HighlightColor.AMBER, annotation = "Original")
        val h2 = pdfHighlight(id = 2L, pageIndex = 4, color = HighlightColor.SKY, annotation = "Keep")
        val updated = listOf(h1, h2).map {
            if (it.id == 1L) it.copy(color = HighlightColor.LAVENDER, annotation = "Updated note") else it
        }
        assertEquals(HighlightColor.LAVENDER, updated.first { it.id == 1L }.color)
        assertEquals("Updated note", updated.first { it.id == 1L }.annotation)
        assertEquals(HighlightColor.SKY, updated.first { it.id == 2L }.color)

        val afterDelete = updated.filterNot { it.id == 1L }
        assertEquals(listOf(2L), afterDelete.map { it.id })

        val target = PdfHighlightMath.findTargetHighlight(afterDelete, 2L)
        assertEquals(2L, target?.id)
        assertEquals(4, target?.pageIndex)
        assertNull(PdfHighlightMath.findTargetHighlight(afterDelete, 999L))
    }

    @Test
    fun themeTintingAndRegionDisplayLabelsWorkAcrossAllThemes() {
        val lightAmber = PdfHighlightMath.baseTintHex(HighlightColor.AMBER, PdfAppearanceTheme.ORIGINAL)
        val warmAmber = PdfHighlightMath.baseTintHex(HighlightColor.AMBER, PdfAppearanceTheme.WARM_PAPER)
        val darkAmber = PdfHighlightMath.baseTintHex(HighlightColor.AMBER, PdfAppearanceTheme.DARK_READING)
        assertEquals(HighlightColor.AMBER.lightHex, lightAmber)
        assertEquals(HighlightColor.AMBER.lightHex, warmAmber)
        assertEquals(HighlightColor.AMBER.darkHex, darkAmber)
        assertTrue(PdfHighlightMath.overlayFillAlpha(PdfAppearanceTheme.ORIGINAL) in 0.2f..0.5f)
        assertTrue(PdfHighlightMath.overlayFillAlpha(PdfAppearanceTheme.WARM_PAPER) in 0.2f..0.5f)
        assertTrue(PdfHighlightMath.overlayFillAlpha(PdfAppearanceTheme.DARK_READING) in 0.2f..0.5f)

        val region = pdfHighlight(id = 1L, pageIndex = 6, selectedText = "   ")
        assertEquals("Highlighted region · Page 7", PdfHighlightMath.displayLabel(region))
        val text = pdfHighlight(id = 2L, pageIndex = 6, selectedText = "Exact quote")
        assertEquals("Exact quote", PdfHighlightMath.displayLabel(text))
        assertFalse(PdfHighlightMath.normalizedToPagePoint(1.5f, -0.5f, 612, 792).let { it.first < 0 || it.second < 0 })
    }
}
