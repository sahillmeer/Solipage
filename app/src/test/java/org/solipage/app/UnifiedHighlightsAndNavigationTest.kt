package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.epub.EpubHighlightSupport
import org.solipage.app.domain.CrossFormatHighlightNavigator
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightDuplicateGuard
import org.solipage.app.domain.HighlightFilter
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.HighlightLocationFormatter
import org.solipage.app.domain.MarginEntry
import org.solipage.app.domain.NoteItem
import org.solipage.app.domain.NoteKind
import org.solipage.app.domain.NotesContentTab
import org.solipage.app.domain.NotesSortOption
import org.solipage.app.domain.PdfNormalizedRect
import org.solipage.app.domain.UnifiedMarginEntriesBuilder
import org.solipage.app.ui.navigation.SolipageDestination

class UnifiedHighlightsAndNavigationTest {

    private val pdfDoc = DocumentItem(
        id = 1L,
        contentUri = "content://test/paper.pdf",
        title = "Foundations of Logic",
        fileName = "paper.pdf",
        format = DocumentFormat.PDF,
        mimeType = "application/pdf",
        sizeBytes = 1024L,
        addedAtMillis = 100L
    )

    private val epubDoc = DocumentItem(
        id = 2L,
        contentUri = "content://test/novel.epub",
        title = "The Silent Library",
        fileName = "novel.epub",
        format = DocumentFormat.EPUB,
        mimeType = "application/epub+zip",
        sizeBytes = 2048L,
        addedAtMillis = 200L
    )

    private val pdfHighlight = HighlightItem(
        id = 10L,
        documentId = 1L,
        documentTitle = pdfDoc.title,
        format = DocumentFormat.PDF,
        color = HighlightColor.AMBER,
        selectedText = "Axiom of clarity",
        annotation = "Cite in section 2",
        pageIndex = 3,
        rects = listOf(PdfNormalizedRect(0.1f, 0.2f, 0.8f, 0.25f)),
        createdAtMillis = 1_000L,
        updatedAtMillis = 3_000L
    )

    private val epubHighlight = HighlightItem(
        id = 11L,
        documentId = 2L,
        documentTitle = epubDoc.title,
        format = DocumentFormat.EPUB,
        color = HighlightColor.SAGE,
        selectedText = "Morning light over parchment",
        annotation = "Opening motif",
        locatorJson = """{"href":"ch1.xhtml","type":"application/xhtml+xml","title":"Chapter 1","locations":{"totalProgression":0.34}}""",
        createdAtMillis = 2_000L,
        updatedAtMillis = 5_000L
    )

    private val regionHighlight = HighlightItem(
        id = 12L,
        documentId = 1L,
        documentTitle = pdfDoc.title,
        format = DocumentFormat.PDF,
        color = HighlightColor.ROSE,
        selectedText = "",
        annotation = "Diagram 3",
        pageIndex = 8,
        rects = listOf(PdfNormalizedRect(0.2f, 0.3f, 0.7f, 0.6f)),
        createdAtMillis = 1_500L,
        updatedAtMillis = 2_000L
    )

    private val standaloneNote = NoteItem(
        id = 10L, // Intentionally matches pdfHighlight.id to verify stable key uniqueness
        documentId = null,
        documentTitle = null,
        kind = NoteKind.NOTE,
        excerpt = "",
        body = "Independent reading reflection",
        pageLabel = "",
        createdAtMillis = 4_000L,
        updatedAtMillis = 4_000L
    )

    private val linkedNote = NoteItem(
        id = 20L,
        documentId = 2L,
        documentTitle = epubDoc.title,
        kind = NoteKind.NOTE,
        excerpt = "",
        body = "Compare with chapter 4",
        pageLabel = "p. 88",
        createdAtMillis = 1_000L,
        updatedAtMillis = 1_000L
    )

    @Test
    fun allHighlightsAndNotesTabsMergeSortAndKeepUniqueKeys() {
        val all = UnifiedMarginEntriesBuilder.build(
            tab = NotesContentTab.ALL,
            highlights = listOf(pdfHighlight, epubHighlight, regionHighlight),
            notes = listOf(standaloneNote, linkedNote),
            query = ""
        )
        assertEquals(5, all.size)
        // Sorted descending by updatedAtMillis: epub(5000), standaloneNote(4000), pdf(3000), region(2000), linkedNote(1000)
        assertEquals(
            listOf("hl_11", "note_10", "hl_10", "hl_12", "note_20"),
            all.map { it.stableKey }
        )
        // Keys never collide even when numeric IDs overlap
        assertEquals(all.size, all.map { it.stableKey }.toSet().size)

        val onlyHighlights = UnifiedMarginEntriesBuilder.build(
            tab = NotesContentTab.HIGHLIGHTS,
            highlights = listOf(pdfHighlight, epubHighlight, regionHighlight),
            notes = listOf(standaloneNote, linkedNote),
            query = ""
        )
        assertEquals(3, onlyHighlights.size)
        assertTrue(onlyHighlights.all { it is MarginEntry.HighlightEntry })

        val onlyNotes = UnifiedMarginEntriesBuilder.build(
            tab = NotesContentTab.NOTES,
            highlights = listOf(pdfHighlight, epubHighlight, regionHighlight),
            notes = listOf(standaloneNote, linkedNote),
            query = ""
        )
        assertEquals(2, onlyNotes.size)
        assertTrue(onlyNotes.all { it is MarginEntry.NoteEntry })
    }

    @Test
    fun filteringByDocumentColourFormatAndQueryWorksCorrectly() {
        val highlights = listOf(pdfHighlight, epubHighlight, regionHighlight)

        assertEquals(listOf(10L, 12L), HighlightFilter.filter(highlights, documentId = 1L).map { it.id })
        assertEquals(listOf(11L), HighlightFilter.filter(highlights, color = HighlightColor.SAGE).map { it.id })
        assertEquals(listOf(10L, 12L), HighlightFilter.filter(highlights, format = DocumentFormat.PDF).map { it.id })
        assertEquals(listOf(11L), HighlightFilter.filter(highlights, format = DocumentFormat.EPUB).map { it.id })
        assertEquals(listOf(12L), HighlightFilter.filter(highlights, query = "diagram 3").map { it.id })

        // Highlight-specific filter on ALL tab suppresses unrelated notes
        val filteredAll = UnifiedMarginEntriesBuilder.build(
            tab = NotesContentTab.ALL,
            highlights = highlights,
            notes = listOf(standaloneNote, linkedNote),
            query = "",
            formatFilter = DocumentFormat.EPUB
        )
        assertEquals(listOf("hl_11"), filteredAll.map { it.stableKey })

        // Document filter on ALL tab retains notes linked to that document
        val docFilteredAll = UnifiedMarginEntriesBuilder.build(
            tab = NotesContentTab.ALL,
            highlights = highlights,
            notes = listOf(standaloneNote, linkedNote),
            query = "",
            documentFilterId = 2L
        )
        assertEquals(listOf("hl_11", "note_20"), docFilteredAll.map { it.stableKey })
    }

    @Test
    fun locationAndExcerptFormattersHandlePdfEpubAndRegionHighlights() {
        assertEquals("Page 4", HighlightLocationFormatter.formatLocation(pdfHighlight))
        assertEquals("Axiom of clarity", HighlightLocationFormatter.displayExcerpt(pdfHighlight))

        assertEquals("Page 9", HighlightLocationFormatter.formatLocation(regionHighlight))
        assertEquals("Highlighted region", HighlightLocationFormatter.displayExcerpt(regionHighlight))

        assertEquals("Chapter 1 · 34%", HighlightLocationFormatter.formatLocation(epubHighlight))
        assertEquals(
            "12%",
            HighlightLocationFormatter.formatEpubLocatorSummary(
                """{"href":"c.xhtml","type":"application/xhtml+xml","locations":{"progression":0.12}}"""
            )
        )
        assertEquals(
            "EPUB",
            HighlightLocationFormatter.formatEpubLocatorSummary("""{"href":"c.xhtml","type":"application/xhtml+xml"}""")
        )
    }

    @Test
    fun crossFormatNavigationResolvesValidTargetsAndRejectsMissingOrInvalidOnes() {
        val docs = listOf(pdfDoc, epubDoc)

        val pdfTarget = CrossFormatHighlightNavigator.resolveTarget(pdfHighlight, docs)
        assertNotNull(pdfTarget)
        assertEquals(1L, pdfTarget!!.documentId)
        assertEquals(10L, pdfTarget.highlightId)
        assertEquals(DocumentFormat.PDF, pdfTarget.format)
        assertEquals(3, pdfTarget.pageIndex)
        assertNull(pdfTarget.locatorJson)

        val epubTarget = CrossFormatHighlightNavigator.resolveTarget(epubHighlight, docs)
        assertNotNull(epubTarget)
        assertEquals(2L, epubTarget!!.documentId)
        assertEquals(11L, epubTarget.highlightId)
        assertEquals(DocumentFormat.EPUB, epubTarget.format)
        assertNull(epubTarget.pageIndex)
        assertEquals(epubHighlight.locatorJson, epubTarget.locatorJson)

        // Missing/deleted document
        assertNull(CrossFormatHighlightNavigator.resolveTarget(pdfHighlight, listOf(epubDoc)))
        // Format mismatch
        val wrongFormat = pdfHighlight.copy(format = DocumentFormat.EPUB, locatorJson = epubHighlight.locatorJson)
        assertNull(CrossFormatHighlightNavigator.resolveTarget(wrongFormat, docs))
        // Invalid PDF page / rects
        assertNull(CrossFormatHighlightNavigator.resolveTarget(pdfHighlight.copy(pageIndex = -1), docs))
        assertNull(CrossFormatHighlightNavigator.resolveTarget(pdfHighlight.copy(rects = emptyList()), docs))
        // Invalid EPUB locator
        assertNull(CrossFormatHighlightNavigator.resolveTarget(epubHighlight.copy(locatorJson = "bad-json"), docs))
        assertNull(CrossFormatHighlightNavigator.resolveTarget(epubHighlight.copy(locatorJson = null), docs))
    }

    @Test
    fun readerRouteEncodesOptionalHighlightIdCleanly() {
        assertEquals("reader/42", SolipageDestination.readerRoute(42L))
        assertEquals("reader/42", SolipageDestination.readerRoute(42L, null))
        assertEquals("reader/42", SolipageDestination.readerRoute(42L, 0L))
        assertEquals("reader/42?highlightId=7", SolipageDestination.readerRoute(42L, 7L))
    }

    @Test
    fun epubActiveDecorationSignatureUpdatesOnlyForTargetHighlight() {
        val baseSpecs = EpubHighlightSupport.buildDecorationSpecs(
            documentId = 2L,
            highlights = listOf(epubHighlight),
            isDarkSurface = false,
            activeHighlightId = null
        )
        val activeSpecs = EpubHighlightSupport.buildDecorationSpecs(
            documentId = 2L,
            highlights = listOf(epubHighlight),
            isDarkSurface = false,
            activeHighlightId = epubHighlight.id
        )
        assertFalse(baseSpecs.single().isActive)
        assertTrue(activeSpecs.single().isActive)
        assertNotEquals(
            EpubHighlightSupport.computeSignature(baseSpecs),
            EpubHighlightSupport.computeSignature(activeSpecs)
        )
    }

    @Test
    fun duplicateGuardMatchesIdenticalPdfAndEpubHighlightsAndRejectsDistinctOnes() {
        // Exact same PDF rect (within jitter tolerance) + text + page + doc -> duplicate
        assertTrue(
            HighlightDuplicateGuard.matchesPdf(
                existing = pdfHighlight,
                documentId = 1L,
                pageIndex = 3,
                rects = listOf(PdfNormalizedRect(0.102f, 0.201f, 0.799f, 0.251f)),
                selectedText = "Axiom of clarity"
            )
        )
        // Different page or document or text -> NOT duplicate
        assertFalse(
            HighlightDuplicateGuard.matchesPdf(
                existing = pdfHighlight,
                documentId = 1L,
                pageIndex = 4,
                rects = pdfHighlight.rects,
                selectedText = "Axiom of clarity"
            )
        )
        assertFalse(
            HighlightDuplicateGuard.matchesPdf(
                existing = pdfHighlight,
                documentId = 99L,
                pageIndex = 3,
                rects = pdfHighlight.rects,
                selectedText = "Axiom of clarity"
            )
        )
        assertFalse(
            HighlightDuplicateGuard.matchesPdf(
                existing = pdfHighlight,
                documentId = 1L,
                pageIndex = 3,
                rects = pdfHighlight.rects,
                selectedText = "Different excerpt"
            )
        )

        // EPUB locator match
        assertTrue(
            HighlightDuplicateGuard.matchesEpub(
                existing = epubHighlight,
                documentId = 2L,
                locatorJson = " ${epubHighlight.locatorJson} ",
                selectedText = " Morning light over parchment "
            )
        )
        assertFalse(
            HighlightDuplicateGuard.matchesEpub(
                existing = epubHighlight,
                documentId = 2L,
                locatorJson = epubHighlight.locatorJson!!,
                selectedText = "Other passage"
            )
        )
    }

    @Test
    fun sortForReaderFiltersToSingleDocumentAndOrdersPagesAndColor() {
        val list = listOf(regionHighlight, epubHighlight, pdfHighlight)
        // Doc 1 PDF sorted by pageIndex ascending (page 3 before page 8), excluding doc 2 EPUB
        assertEquals(listOf(10L, 12L), HighlightDuplicateGuard.sortForReader(list, documentId = 1L).map { it.id })
        // Colour filter inside reader
        assertEquals(listOf(12L), HighlightDuplicateGuard.sortForReader(list, documentId = 1L, colorFilter = HighlightColor.ROSE).map { it.id })
        assertTrue(HighlightDuplicateGuard.sortForReader(list, documentId = 1L, colorFilter = HighlightColor.SKY).isEmpty())
    }

    @Test
    fun notesSortOptionsOrderRecentOldestBookAndColorDeterministically() {
        val highlights = listOf(pdfHighlight, epubHighlight, regionHighlight)
        val notes = listOf(standaloneNote, linkedNote)

        val recent = UnifiedMarginEntriesBuilder.build(
            NotesContentTab.ALL, highlights, notes, "", sortOption = NotesSortOption.RECENT
        )
        assertEquals(listOf("hl_11", "note_10", "hl_10", "hl_12", "note_20"), recent.map { it.stableKey })

        val oldest = UnifiedMarginEntriesBuilder.build(
            NotesContentTab.ALL, highlights, notes, "", sortOption = NotesSortOption.OLDEST
        )
        assertEquals(listOf("note_20", "hl_12", "hl_10", "note_10", "hl_11"), oldest.map { it.stableKey })

        val byBook = UnifiedMarginEntriesBuilder.build(
            NotesContentTab.ALL, highlights, notes, "", sortOption = NotesSortOption.BOOK
        )
        // "Foundations of Logic" (page 3, page 8), then "The Silent Library" (hl_11, note_20), then standalone (note_10)
        assertEquals(listOf("hl_10", "hl_12", "hl_11", "note_20", "note_10"), byBook.map { it.stableKey })

        val byColor = UnifiedMarginEntriesBuilder.build(
            NotesContentTab.HIGHLIGHTS, highlights, notes, "", sortOption = NotesSortOption.COLOR
        )
        // AMBER (0), SAGE (1), ROSE (3)
        assertEquals(listOf("hl_10", "hl_11", "hl_12"), byColor.map { it.stableKey })
    }

    @Test
    fun formatShareableTextIncludesExcerptLocationSourceAndOptionalNote() {
        val pdfText = HighlightLocationFormatter.formatShareableText(pdfHighlight)
        assertTrue(pdfText.contains("\u201CAxiom of clarity\u201D"))
        assertTrue(pdfText.contains("Foundations of Logic"))
        assertTrue(pdfText.contains("Page 4"))
        assertTrue(pdfText.contains("Note: Cite in section 2"))

        val noNoteText = HighlightLocationFormatter.formatShareableText(regionHighlight.copy(annotation = ""))
        assertTrue(noNoteText.contains("Highlighted region"))
        assertFalse(noNoteText.contains("Note:"))
    }
}
