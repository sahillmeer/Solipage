package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.cleanTitleFromFileName
import org.solipage.app.domain.formatDurationQuietly
import org.solipage.app.domain.formatFileSize
import org.solipage.app.domain.stableCoverIndex

class ModelsAndFormattingTest {

    @Test
    fun detectsFormatsFromMimeAndExtension() {
        assertEquals(DocumentFormat.PDF, DocumentFormat.fromMimeAndName("application/pdf", "paper.bin"))
        assertEquals(DocumentFormat.PDF, DocumentFormat.fromMimeAndName(null, "lecture_notes.PDF"))
        assertEquals(DocumentFormat.EPUB, DocumentFormat.fromMimeAndName("application/epub+zip", "novel"))
        assertEquals(DocumentFormat.EPUB, DocumentFormat.fromMimeAndName("application/octet-stream", "book.epub"))
        assertEquals(DocumentFormat.TXT, DocumentFormat.fromMimeAndName("text/plain", "notes.txt"))
        assertEquals(DocumentFormat.MARKDOWN, DocumentFormat.fromMimeAndName(null, "syllabus.md"))
        assertEquals(DocumentFormat.CBZ, DocumentFormat.fromMimeAndName(null, "issue_01.cbz"))
        assertEquals(DocumentFormat.OTHER, DocumentFormat.fromMimeAndName("application/octet-stream", "archive.bin"))
    }

    @Test
    fun cleansTitleFromFileName() {
        assertEquals("Clean Architecture Notes", cleanTitleFromFileName("Clean_Architecture__Notes.pdf"))
        assertEquals("Untitled document", cleanTitleFromFileName("   "))
        assertEquals("draft", cleanTitleFromFileName("draft.epub"))
    }

    @Test
    fun formatsFileSizes() {
        assertEquals("Unknown size", formatFileSize(0L))
        assertEquals("512 B", formatFileSize(512L))
        assertEquals("2 KB", formatFileSize(2048L))
        assertEquals("2.5 MB", formatFileSize((2.5 * 1024 * 1024).toLong()))
        assertEquals("1.2 GB", formatFileSize((1.2 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatsDurationsQuietly() {
        assertEquals("Brief glance", formatDurationQuietly(4))
        assertEquals("45s", formatDurationQuietly(45))
        assertEquals("12m", formatDurationQuietly(12 * 60))
        assertEquals("2h", formatDurationQuietly(2 * 3600))
        assertEquals("1h 15m", formatDurationQuietly(75 * 60))
    }

    @Test
    fun coverIndexIsDeterministicAndBounded() {
        val first = stableCoverIndex("Meditations")
        val second = stableCoverIndex("Meditations")
        assertEquals(first, second)
        assertTrue(first in 0..5)
    }

    @Test
    fun progressFractionHandlesMissingAndValidTotals() {
        val docNoTotal = DocumentItem(
            contentUri = "content://a",
            title = "Essay",
            fileName = "essay.pdf",
            format = DocumentFormat.PDF,
            mimeType = "application/pdf",
            sizeBytes = 100,
            addedAtMillis = 1L,
            totalPages = null
        )
        assertNull(docNoTotal.progressFraction)

        val docWithTotal = docNoTotal.copy(lastPage = 25, totalPages = 100)
        assertEquals(0.25f, docWithTotal.progressFraction!!, 0.0001f)
    }
}
