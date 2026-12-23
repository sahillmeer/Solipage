package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Test
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.LibraryFilter
import org.solipage.app.domain.LibrarySortOption
import org.solipage.app.domain.NoteItem
import org.solipage.app.domain.NoteKind
import org.solipage.app.domain.NotesFilter

class LibraryFilteringTest {

    private val docs = listOf(
        DocumentItem(
            id = 1,
            contentUri = "content://1",
            title = "Optics Primer",
            fileName = "optics.pdf",
            format = DocumentFormat.PDF,
            mimeType = "application/pdf",
            sizeBytes = 5_000_000,
            addedAtMillis = 100,
            lastOpenedAtMillis = 200
        ),
        DocumentItem(
            id = 2,
            contentUri = "content://2",
            title = "Alpine Essays",
            fileName = "alpine.epub",
            format = DocumentFormat.EPUB,
            mimeType = "application/epub+zip",
            sizeBytes = 1_200_000,
            addedAtMillis = 300,
            lastOpenedAtMillis = 500
        ),
        DocumentItem(
            id = 3,
            contentUri = "content://3",
            title = "Field Journal",
            fileName = "journal.txt",
            format = DocumentFormat.TXT,
            mimeType = "text/plain",
            sizeBytes = 90_000,
            addedAtMillis = 400,
            lastOpenedAtMillis = null
        )
    )

    @Test
    fun filtersByQueryAndFormat() {
        val pdfOnly = LibraryFilter.filterAndSort(docs, "", DocumentFormat.PDF, LibrarySortOption.TITLE_ASC)
        assertEquals(listOf(1L), pdfOnly.map { it.id })

        val byQuery = LibraryFilter.filterAndSort(docs, "epub", null, LibrarySortOption.TITLE_ASC)
        assertEquals(listOf(2L), byQuery.map { it.id })
    }

    @Test
    fun sortsByRecentTitleAddedAndSize() {
        assertEquals(
            listOf(2L, 1L, 3L),
            LibraryFilter.filterAndSort(docs, "", null, LibrarySortOption.RECENTLY_OPENED).map { it.id }
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            LibraryFilter.filterAndSort(docs, "", null, LibrarySortOption.TITLE_ASC).map { it.id }
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            LibraryFilter.filterAndSort(docs, "", null, LibrarySortOption.RECENTLY_ADDED).map { it.id }
        )
        assertEquals(
            listOf(1L, 2L, 3L),
            LibraryFilter.filterAndSort(docs, "", null, LibrarySortOption.SIZE_DESC).map { it.id }
        )
    }

    @Test
    fun filtersNotesByKindAndText() {
        val notes = listOf(
            NoteItem(1, 1, "Optics Primer", NoteKind.HIGHLIGHT, "Light bends", "Snell's law", "p. 12", 1, 1),
            NoteItem(2, 2, "Alpine Essays", NoteKind.NOTE, "", "Check chapter 4 refs", "", 2, 2)
        )
        assertEquals(listOf(1L), NotesFilter.filter(notes, "snell", null).map { it.id })
        assertEquals(listOf(2L), NotesFilter.filter(notes, "", NoteKind.NOTE).map { it.id })
        assertEquals(listOf(1L), NotesFilter.filter(notes, "optics", NoteKind.HIGHLIGHT).map { it.id })
    }
}
