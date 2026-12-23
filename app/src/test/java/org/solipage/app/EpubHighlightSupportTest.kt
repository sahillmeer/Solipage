package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.epub.EpubDecorationSyncTracker
import org.solipage.app.data.epub.EpubHighlightSupport
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfNormalizedRect

class EpubHighlightSupportTest {

    private fun sampleLocator(href: String = "chapter1.xhtml", highlightText: String = "Quiet passage"): String {
        return """{"href":"$href","type":"application/xhtml+xml","locations":{"progression":0.25},"text":{"highlight":"$highlightText"}}"""
    }

    private fun epubHighlight(
        id: Long,
        documentId: Long = 10L,
        color: HighlightColor = HighlightColor.AMBER,
        selectedText: String = "Quiet passage",
        annotation: String = "",
        locatorJson: String? = sampleLocator()
    ): HighlightItem {
        return HighlightItem(
            id = id,
            documentId = documentId,
            format = DocumentFormat.EPUB,
            color = color,
            selectedText = selectedText,
            annotation = annotation,
            locatorJson = locatorJson,
            createdAtMillis = 1_700_000_000_000L,
            updatedAtMillis = 1_700_000_000_000L
        )
    }

    @Test
    fun highlightGroupNameMatchesContract() {
        assertEquals("solipage_highlights", EpubHighlightSupport.HIGHLIGHT_GROUP)
    }

    @Test
    fun validateDraftTrimsValidSelectionAndRejectsInvalidInputs() {
        val draft = EpubHighlightSupport.validateDraft("  ${sampleLocator()}  ", "  A calm morning.  ")
        assertNotNull(draft)
        assertEquals(sampleLocator(), draft!!.locatorJson)
        assertEquals("A calm morning.", draft.selectedText)

        // Blank or missing text
        assertNull(EpubHighlightSupport.validateDraft(sampleLocator(), ""))
        assertNull(EpubHighlightSupport.validateDraft(sampleLocator(), "   \n  "))
        assertNull(EpubHighlightSupport.validateDraft(sampleLocator(), null))

        // Invalid locator JSON
        assertNull(EpubHighlightSupport.validateDraft(null, "Valid text"))
        assertNull(EpubHighlightSupport.validateDraft("", "Valid text"))
        assertNull(EpubHighlightSupport.validateDraft("not-json", "Valid text"))
        assertNull(EpubHighlightSupport.validateDraft("""{"href":"ch1.xhtml"}""", "Missing type"))
        assertNull(EpubHighlightSupport.validateDraft("""{"type":"application/xhtml+xml"}""", "Missing href"))
        assertNull(EpubHighlightSupport.validateDraft("""{"href":"ch1.xhtml","type":"application/xhtml+xml"""", "Unclosed"))
        assertNull(EpubHighlightSupport.validateDraft("""{"href":"ch1.xhtml","type":"application/xhtml+xml"} trailing""", "Trailing"))
    }

    @Test
    fun decorationIdRoundTripAndRejection() {
        val id = EpubHighlightSupport.decorationId(42L)
        assertEquals(42L, EpubHighlightSupport.parseHighlightId(id))

        assertNull(EpubHighlightSupport.parseHighlightId(null))
        assertNull(EpubHighlightSupport.parseHighlightId(""))
        assertNull(EpubHighlightSupport.parseHighlightId("other_group_42"))
        assertNull(EpubHighlightSupport.parseHighlightId("solipage_hl_abc"))
        assertNull(EpubHighlightSupport.parseHighlightId("solipage_hl_0"))
        assertNull(EpubHighlightSupport.parseHighlightId("solipage_hl_-5"))
    }

    @Test
    fun allFiveColoursMapDistinctlyForLightAndDarkSurfaces() {
        val lightTints = HighlightColor.entries.map { EpubHighlightSupport.tintColorInt(it, isDarkSurface = false) }
        val darkTints = HighlightColor.entries.map { EpubHighlightSupport.tintColorInt(it, isDarkSurface = true) }

        assertEquals(5, HighlightColor.entries.size)
        assertEquals(5, lightTints.toSet().size)
        assertEquals(5, darkTints.toSet().size)
        assertNotEquals(lightTints, darkTints)
    }

    @Test
    fun buildDecorationSpecsFiltersStrictlyAndSortsDeterministically() {
        val validA = epubHighlight(id = 7L, color = HighlightColor.SAGE, locatorJson = sampleLocator("ch2.xhtml"))
        val validB = epubHighlight(id = 2L, color = HighlightColor.ROSE, locatorJson = sampleLocator("ch1.xhtml"))
        val otherDoc = epubHighlight(id = 3L, documentId = 99L)
        val unsaved = epubHighlight(id = 0L)
        val blankText = epubHighlight(id = 4L, selectedText = "   ")
        val badLocator = epubHighlight(id = 5L, locatorJson = """{"href":""}""")
        val pdfRow = HighlightItem(
            id = 6L,
            documentId = 10L,
            format = DocumentFormat.PDF,
            color = HighlightColor.SKY,
            selectedText = "PDF quote",
            pageIndex = 0,
            rects = listOf(PdfNormalizedRect(0.1f, 0.2f, 0.8f, 0.3f)),
            createdAtMillis = 1L,
            updatedAtMillis = 1L
        )

        val specs = EpubHighlightSupport.buildDecorationSpecs(
            documentId = 10L,
            highlights = listOf(validA, otherDoc, unsaved, blankText, badLocator, pdfRow, validB),
            isDarkSurface = false
        )

        assertEquals(listOf(2L, 7L), specs.map { it.highlightId })
        assertEquals(EpubHighlightSupport.decorationId(2L), specs[0].id)
        assertEquals(EpubHighlightSupport.tintColorInt(HighlightColor.ROSE, false), specs[0].tintColorInt)
        assertEquals(EpubHighlightSupport.tintColorInt(HighlightColor.SAGE, false), specs[1].tintColorInt)
    }

    @Test
    fun decorationSyncTrackerHandlesRestoreEditsDeletionAndAvoidsRedundantUpdates() {
        val tracker = EpubDecorationSyncTracker()

        // Initial empty book restoration applies once, then skips identical repeats
        val emptySpecs = EpubHighlightSupport.buildDecorationSpecs(10L, emptyList(), false)
        assertTrue(tracker.shouldApply(emptySpecs))
        tracker.markApplied(emptySpecs)
        assertFalse(tracker.shouldApply(emptySpecs))

        // Adding a highlight triggers apply
        val created = epubHighlight(id = 1L, color = HighlightColor.AMBER, annotation = "")
        val specsCreated = EpubHighlightSupport.buildDecorationSpecs(10L, listOf(created), false)
        assertTrue(tracker.shouldApply(specsCreated))
        tracker.markApplied(specsCreated)
        assertFalse(tracker.shouldApply(specsCreated))

        // Annotation-only update keeps visual decoration identical -> no redundant WebView redraw
        val annotationEdited = created.copy(annotation = "Remember for thesis", updatedAtMillis = 2_000L)
        val specsAnnotationOnly = EpubHighlightSupport.buildDecorationSpecs(10L, listOf(annotationEdited), false)
        assertFalse(tracker.shouldApply(specsAnnotationOnly))

        // Colour update triggers apply immediately
        val colourEdited = annotationEdited.copy(color = HighlightColor.LAVENDER, updatedAtMillis = 3_000L)
        val specsColourEdited = EpubHighlightSupport.buildDecorationSpecs(10L, listOf(colourEdited), false)
        assertTrue(tracker.shouldApply(specsColourEdited))
        tracker.markApplied(specsColourEdited)
        assertFalse(tracker.shouldApply(specsColourEdited))

        // Switching surface theme between light and dark updates decoration tint
        val specsDark = EpubHighlightSupport.buildDecorationSpecs(10L, listOf(colourEdited), true)
        assertTrue(tracker.shouldApply(specsDark))
        tracker.markApplied(specsDark)

        // Fragment recreation (reset) restores saved highlights
        tracker.reset()
        assertTrue(tracker.shouldApply(specsDark))
        tracker.markApplied(specsDark)

        // Deletion triggers apply
        val specsDeleted = EpubHighlightSupport.buildDecorationSpecs(10L, emptyList(), true)
        assertTrue(tracker.shouldApply(specsDeleted))
        tracker.markApplied(specsDeleted)
        assertFalse(tracker.shouldApply(specsDeleted))
    }

    @Test
    fun highlightUpdatesAndDeletionRespectSingleItemIdentity() {
        val first = epubHighlight(id = 1L, color = HighlightColor.AMBER, annotation = "Initial")
        val second = epubHighlight(id = 2L, color = HighlightColor.SKY, annotation = "Keep me")
        val list = listOf(first, second)

        val updatedList = list.map {
            if (it.id == 1L) it.copy(color = HighlightColor.SAGE, annotation = "Revised note") else it
        }
        assertEquals(HighlightColor.SAGE, updatedList.first { it.id == 1L }.color)
        assertEquals("Revised note", updatedList.first { it.id == 1L }.annotation)
        assertEquals(HighlightColor.SKY, updatedList.first { it.id == 2L }.color)
        assertEquals("Keep me", updatedList.first { it.id == 2L }.annotation)

        val afterDelete = updatedList.filterNot { it.id == 1L }
        assertEquals(listOf(2L), afterDelete.map { it.id })
    }
}
