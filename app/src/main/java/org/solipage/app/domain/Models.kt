package org.solipage.app.domain

import java.util.Locale

enum class DocumentFormat(val label: String, val extensions: Set<String>) {
    PDF("PDF", setOf("pdf")),
    EPUB("EPUB", setOf("epub")),
    TXT("TXT", setOf("txt")),
    MARKDOWN("MD", setOf("md", "markdown")),
    CBZ("CBZ", setOf("cbz")),
    OTHER("FILE", emptySet());

    companion object {
        fun fromMimeAndName(mimeType: String?, displayName: String): DocumentFormat {
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            return when {
                mimeType.equals("application/pdf", ignoreCase = true) || ext == "pdf" -> PDF
                mimeType.equals("application/epub+zip", ignoreCase = true) || ext == "epub" -> EPUB
                mimeType.equals("text/plain", ignoreCase = true) || ext == "txt" -> TXT
                mimeType.equals("text/markdown", ignoreCase = true) || ext in setOf("md", "markdown") -> MARKDOWN
                mimeType.equals("application/vnd.comicbook+zip", ignoreCase = true) ||
                    mimeType.equals("application/x-cbz", ignoreCase = true) ||
                    ext == "cbz" -> CBZ
                else -> OTHER
            }
        }
    }
}

enum class LibrarySortOption(val label: String) {
    RECENTLY_OPENED("Recent"),
    RECENTLY_ADDED("Added"),
    TITLE_ASC("Title"),
    FORMAT("Format"),
    SIZE_DESC("Size")
}

enum class LibraryViewMode {
    GRID,
    LIST
}

enum class NoteKind(val label: String) {
    NOTE("Note"),
    HIGHLIGHT("Highlight")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

enum class PageTransitionStyle(val label: String, val description: String) {
    INSTANT("Instant", "Immediate cut with zero movement"),
    SLIDE("Slide", "Calm horizontal sheet glide"),
    PAGE_CURL("Page curl", "Cylindrical paper curl with shading"),
    FLIP_3D("3D flip", "Perspective leaf rotation around the spine")
}

enum class ReaderSurfaceTone(val label: String, val backgroundHex: Long, val inkHex: Long, val mutedInkHex: Long) {
    PAPER("Paper", 0xFFF7F4EE, 0xFF1E1B17, 0xFF6B6358),
    SEPIA("Sepia", 0xFFEEE4CF, 0xFF2B2216, 0xFF72604A),
    SLATE("Slate", 0xFF181715, 0xFFE8E2D7, 0xFF9E9689)
}

data class DocumentItem(
    val id: Long = 0,
    val contentUri: String,
    val title: String,
    val fileName: String,
    val format: DocumentFormat,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMillis: Long,
    val lastOpenedAtMillis: Long? = null,
    val lastPage: Int = 1,
    val totalPages: Int? = null,
    val coverHueIndex: Int = 0,
    val lastLocatorJson: String? = null,
    val readingProgression: Float? = null
) {
    val readableSize: String
        get() = formatFileSize(sizeBytes)

    val progressFraction: Float?
        get() {
            val total = totalPages
            if (total != null && total > 0) {
                return (lastPage.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
            val prog = readingProgression
            if (prog != null && prog.isFinite() && prog in 0f..1f) {
                return prog
            }
            return null
        }
}

data class CollectionItem(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAtMillis: Long,
    val documentCount: Int = 0,
    val previewTitles: List<String> = emptyList()
)

data class NoteItem(
    val id: Long = 0,
    val documentId: Long? = null,
    val documentTitle: String? = null,
    val kind: NoteKind,
    val excerpt: String = "",
    val body: String,
    val pageLabel: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class ReadingSessionItem(
    val id: Long = 0,
    val documentId: Long,
    val documentTitle: String,
    val documentFormat: DocumentFormat,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val endedAtMillis: Long? = null,
    val startPage: Int? = null,
    val endPage: Int? = null,
    val pagesRead: Int? = null,
    val startProgression: Float? = null,
    val endProgression: Float? = null,
    val progressionDelta: Float? = null,
    val isActive: Boolean = false
)

object LibraryFilter {
    fun filterAndSort(
        documents: List<DocumentItem>,
        query: String,
        formatFilter: DocumentFormat?,
        sortOption: LibrarySortOption
    ): List<DocumentItem> {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        val filtered = documents.filter { doc ->
            val matchesFormat = formatFilter == null || doc.format == formatFilter
            val matchesQuery = trimmed.isEmpty() ||
                doc.title.lowercase(Locale.ROOT).contains(trimmed) ||
                doc.fileName.lowercase(Locale.ROOT).contains(trimmed) ||
                doc.format.label.lowercase(Locale.ROOT).contains(trimmed)
            matchesFormat && matchesQuery
        }
        return when (sortOption) {
            LibrarySortOption.RECENTLY_OPENED -> filtered.sortedWith(
                compareByDescending<DocumentItem> { it.lastOpenedAtMillis ?: 0L }
                    .thenByDescending { it.addedAtMillis }
            )
            LibrarySortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.addedAtMillis }
            LibrarySortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase(Locale.ROOT) }
            LibrarySortOption.FORMAT -> filtered.sortedWith(
                compareBy<DocumentItem> { it.format.label }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            LibrarySortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
        }
    }
}

object NotesFilter {
    fun filter(
        notes: List<NoteItem>,
        query: String,
        kindFilter: NoteKind?
    ): List<NoteItem> {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        return notes.filter { note ->
            val matchesKind = kindFilter == null || note.kind == kindFilter
            val matchesQuery = trimmed.isEmpty() ||
                note.body.lowercase(Locale.ROOT).contains(trimmed) ||
                note.excerpt.lowercase(Locale.ROOT).contains(trimmed) ||
                (note.documentTitle?.lowercase(Locale.ROOT)?.contains(trimmed) == true)
            matchesKind && matchesQuery
        }
    }
}

fun cleanTitleFromFileName(fileName: String): String {
    val withoutExt = fileName.substringBeforeLast('.', fileName)
    val spaced = withoutExt.replace(Regex("[_]+"), " ").replace(Regex("\\s+"), " ").trim()
    return spaced.ifBlank { fileName.ifBlank { "Untitled document" } }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.ROOT, "%.1f GB", gb)
        mb >= 1.0 -> String.format(Locale.ROOT, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.ROOT, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatDurationQuietly(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val minutes = safe / 60
    val hours = minutes / 60
    val remMinutes = minutes % 60
    return when {
        hours > 0 && remMinutes > 0 -> "${hours}h ${remMinutes}m"
        hours > 0 -> "${hours}h"
        minutes > 0 -> "${minutes}m"
        safe >= 10 -> "${safe}s"
        else -> "Brief glance"
    }
}

fun stableCoverIndex(seed: String): Int {
    var hash = 17
    for (ch in seed) {
        hash = hash * 31 + ch.code
    }
    return (hash and 0x7fffffff) % 6
}
