package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.db.SolipageDatabase
import org.solipage.app.data.pdf.PdfHighlightCapability
import org.solipage.app.data.pdf.PdfSelectionCapabilities
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightFilter
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfHighlightRectCodec
import org.solipage.app.domain.PdfNormalizedRect

class HighlightModelsAndMigrationTest {

    @Test
    fun definesFiveHighlightColorsWithSafeFallback() {
        assertEquals(5, HighlightColor.entries.size)
        assertEquals(HighlightColor.SAGE, HighlightColor.fromNameOrDefault("SAGE"))
        assertEquals(HighlightColor.SKY, HighlightColor.fromNameOrDefault("sky"))
        assertEquals(HighlightColor.AMBER, HighlightColor.fromNameOrDefault("UNKNOWN"))
        assertEquals(HighlightColor.AMBER, HighlightColor.fromNameOrDefault(null))
    }

    @Test
    fun validatesAndRoundTripsNormalizedPdfRects() {
        val rects = listOf(
            PdfNormalizedRect(0.10f, 0.20f, 0.85f, 0.24f),
            PdfNormalizedRect(0.10f, 0.25f, 0.62f, 0.29f)
        )
        val encoded = PdfHighlightRectCodec.encode(rects)
        assertNotNull(encoded)

        val decoded = PdfHighlightRectCodec.decodeOrNull(encoded)
        assertNotNull(decoded)
        assertEquals(2, decoded!!.size)
        assertEquals(0.10f, decoded[0].left, 0.0005f)
        assertEquals(0.29f, decoded[1].bottom, 0.0005f)
    }

    @Test
    fun rejectsInvalidOrMalformedPdfRects() {
        assertFalse(PdfNormalizedRect(-0.1f, 0.2f, 0.5f, 0.3f).isValid())
        assertFalse(PdfNormalizedRect(0.1f, 0.2f, 1.1f, 0.3f).isValid())
        assertFalse(PdfNormalizedRect(0.5f, 0.2f, 0.5f, 0.3f).isValid())
        assertFalse(PdfNormalizedRect(0.1f, 0.4f, 0.5f, 0.2f).isValid())
        assertFalse(PdfNormalizedRect(Float.NaN, 0.2f, 0.5f, 0.3f).isValid())
        assertFalse(PdfNormalizedRect(0.1f, 0.2f, Float.POSITIVE_INFINITY, 0.3f).isValid())

        assertNull(PdfHighlightRectCodec.encode(emptyList()))
        assertNull(PdfHighlightRectCodec.encode(listOf(PdfNormalizedRect(0.6f, 0.2f, 0.2f, 0.3f))))

        assertNull(PdfHighlightRectCodec.decodeOrNull(null))
        assertNull(PdfHighlightRectCodec.decodeOrNull(""))
        assertNull(PdfHighlightRectCodec.decodeOrNull("[]"))
        assertNull(PdfHighlightRectCodec.decodeOrNull("not-json"))
        assertNull(PdfHighlightRectCodec.decodeOrNull("[[0.1,0.2,1.5,0.4]]"))
        assertNull(PdfHighlightRectCodec.decodeOrNull("[[0.5,0.2,0.2,0.4]]"))
        assertNull(PdfHighlightRectCodec.decodeOrNull("[[0.1,0.2,0.4]]"))
        assertNull(PdfHighlightRectCodec.decodeOrNull("[[0.1,0.2,0.4,0.5],junk]"))
    }

    @Test
    fun detectsPdfTextSelectionCapabilityByApiAndSdkExtension() {
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(26, 0))
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(30, 0))
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(31, 12))
        assertEquals(PdfHighlightCapability.REGION_ONLY, PdfSelectionCapabilities.resolveMode(34, 12))
        assertFalse(PdfSelectionCapabilities.resolveMode(34, 12).supportsNativeTextSelection)

        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V, PdfSelectionCapabilities.resolveMode(31, 13))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V, PdfSelectionCapabilities.resolveMode(33, 14))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V, PdfSelectionCapabilities.resolveMode(34, 13))
        assertTrue(PdfSelectionCapabilities.resolveMode(33, 13).supportsNativeTextSelection)

        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER, PdfSelectionCapabilities.resolveMode(35, 0))
        assertEquals(PdfHighlightCapability.NATIVE_PDF_RENDERER, PdfSelectionCapabilities.resolveMode(36, 0))
    }

    @Test
    fun filtersHighlightsByDocumentColorAndQuery() {
        val sample = listOf(
            HighlightItem(
                id = 1, documentId = 10, documentTitle = "Optics",
                format = DocumentFormat.PDF, color = HighlightColor.AMBER,
                selectedText = "Snell law governs refraction", annotation = "Check angle",
                pageIndex = 3, rects = listOf(PdfNormalizedRect(0.1f, 0.2f, 0.8f, 0.25f)),
                createdAtMillis = 1L, updatedAtMillis = 1L
            ),
            HighlightItem(
                id = 2, documentId = 20, documentTitle = "Meditations",
                format = DocumentFormat.EPUB, color = HighlightColor.SAGE,
                selectedText = "Waste no more time", annotation = "Book X",
                locatorJson = """{"href":"b10.xhtml","type":"application/xhtml+xml"}""",
                createdAtMillis = 2L, updatedAtMillis = 2L
            )
        )
        assertEquals(listOf(1L), HighlightFilter.filter(sample, documentId = 10L).map { it.id })
        assertEquals(listOf(2L), HighlightFilter.filter(sample, color = HighlightColor.SAGE).map { it.id })
        assertEquals(listOf(1L), HighlightFilter.filter(sample, query = "refraction").map { it.id })
        assertEquals(listOf(2L), HighlightFilter.filter(sample, query = "meditations").map { it.id })
        assertEquals(4, sample[0].pageNumberOneBased)
        assertNull(sample[1].pageNumberOneBased)
    }

    @Test
    fun migration2To3MatchesExpectedBoundsAndTables() {
        assertEquals(2, SolipageDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, SolipageDatabase.MIGRATION_2_3.endVersion)
        assertTrue(SolipageDatabase.SQL_CREATE_HIGHLIGHTS_TABLE.contains("CREATE TABLE IF NOT EXISTS `highlights`"))
        assertTrue(SolipageDatabase.SQL_CREATE_HIGHLIGHTS_TABLE.contains("ON DELETE CASCADE"))
        assertTrue(SolipageDatabase.SQL_CREATE_HIGHLIGHTS_INDEX_DOCUMENT.contains("`index_highlights_documentId`"))
        assertTrue(SolipageDatabase.SQL_CREATE_HIGHLIGHTS_INDEX_COLOR.contains("`index_highlights_color`"))
        assertTrue(SolipageDatabase.SQL_CREATE_HIGHLIGHTS_INDEX_DOC_PAGE.contains("`index_highlights_documentId_pageIndex`"))
    }
}
