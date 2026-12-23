package org.solipage.app.domain

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Five restrained literary highlight colours harmonized for light paper and dark reading surfaces.
 */
enum class HighlightColor(
    val label: String,
    val lightHex: Long,
    val darkHex: Long
) {
    AMBER("Amber", 0xFFE9C46A, 0xFFC9A64E),
    SAGE("Sage", 0xFF9CC5A1, 0xFF6E9E76),
    SKY("Sky", 0xFF90B8D8, 0xFF638FB3),
    ROSE("Rose", 0xFFDFA3A0, 0xFFB87875),
    LAVENDER("Lavender", 0xFFB8A9D4, 0xFF8C7DB0);

    companion object {
        fun fromNameOrDefault(raw: String?, fallback: HighlightColor = AMBER): HighlightColor {
            if (raw.isNullOrBlank()) return fallback
            return entries.find { it.name.equals(raw, ignoreCase = true) } ?: fallback
        }
    }
}

/**
 * Normalized rectangle in `[0.0, 1.0]` page coordinate space so PDF highlights scale
 * accurately across zoom levels, bitmap resolutions, viewport widths, and rotations.
 */
data class PdfNormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun isValid(): Boolean {
        return left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            left in 0f..1f && top in 0f..1f && right in 0f..1f && bottom in 0f..1f &&
            right > left && bottom > top
    }
}

/**
 * Zero-dependency compact JSON codec for lists of [PdfNormalizedRect]:
 * `[[left,top,right,bottom],...]`
 */
object PdfHighlightRectCodec {
    private val RECT_PATTERN = Regex(
        """\[\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*]"""
    )

    fun encode(rects: List<PdfNormalizedRect>): String? {
        if (rects.isEmpty()) return null
        if (rects.any { !it.isValid() }) return null
        return rects.joinToString(prefix = "[", postfix = "]", separator = ",") { r ->
            "[${formatCoord(r.left)},${formatCoord(r.top)},${formatCoord(r.right)},${formatCoord(r.bottom)}]"
        }
    }

    /**
     * Parses strictly validated normalized rectangles.
     * Returns null if the JSON is malformed, empty, or contains any invalid/out-of-bounds rect.
     */
    fun decodeOrNull(rawJson: String?): List<PdfNormalizedRect>? {
        if (rawJson.isNullOrBlank()) return null
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) return null
        val inner = trimmed.substring(1, trimmed.length - 1).trim()
        if (inner.isEmpty()) return null

        val matches = RECT_PATTERN.findAll(inner).toList()
        if (matches.isEmpty()) return null

        // Verify the entire inner string consists strictly of matched rect arrays separated by commas.
        val reconstructed = matches.joinToString(",") { it.value }
        val normalizedInner = inner.replace(Regex("\\s+"), "")
        val normalizedReconstructed = reconstructed.replace(Regex("\\s+"), "")
        if (normalizedInner != normalizedReconstructed) return null

        val parsed = ArrayList<PdfNormalizedRect>(matches.size)
        for (match in matches) {
            val l = match.groupValues[1].toFloatOrNull() ?: return null
            val t = match.groupValues[2].toFloatOrNull() ?: return null
            val r = match.groupValues[3].toFloatOrNull() ?: return null
            val b = match.groupValues[4].toFloatOrNull() ?: return null
            val rect = PdfNormalizedRect(l, t, r, b)
            if (!rect.isValid()) return null
            parsed.add(rect)
        }
        return parsed
    }

    private fun formatCoord(value: Float): String {
        val rounded = (value * 10000.0).roundToLong() / 10000.0
        return String.format(Locale.ROOT, "%.4f", rounded)
            .trimEnd('0')
            .let { if (it.endsWith(".")) "${it}0" else it }
    }
}

data class HighlightItem(
    val id: Long = 0,
    val documentId: Long,
    val documentTitle: String? = null,
    val format: DocumentFormat,
    val color: HighlightColor,
    val selectedText: String,
    val annotation: String = "",
    val pageIndex: Int? = null,
    val rects: List<PdfNormalizedRect> = emptyList(),
    val locatorJson: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    val pageNumberOneBased: Int?
        get() = pageIndex?.let { it + 1 }
}

enum class NotesContentTab(val label: String) {
    ALL("All"),
    HIGHLIGHTS("Highlights"),
    NOTES("Notes")
}

enum class NotesSortOption(val label: String) {
    RECENT("Recent"),
    OLDEST("Oldest"),
    BOOK("Book"),
    COLOR("Colour")
}

sealed interface MarginEntry {
    val stableKey: String
    val sortTimestampMillis: Long

    data class HighlightEntry(val highlight: HighlightItem) : MarginEntry {
        override val stableKey: String = "hl_${highlight.id}"
        override val sortTimestampMillis: Long = highlight.updatedAtMillis
    }

    data class NoteEntry(val note: NoteItem) : MarginEntry {
        override val stableKey: String = "note_${note.id}"
        override val sortTimestampMillis: Long = note.updatedAtMillis
    }
}

data class HighlightNavigationTarget(
    val documentId: Long,
    val highlightId: Long,
    val format: DocumentFormat,
    val pageIndex: Int?,
    val locatorJson: String?
)

object HighlightFilter {
    fun filter(
        highlights: List<HighlightItem>,
        documentId: Long? = null,
        color: HighlightColor? = null,
        query: String = "",
        format: DocumentFormat? = null
    ): List<HighlightItem> {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        return highlights.filter { item ->
            val matchesDoc = documentId == null || item.documentId == documentId
            val matchesColor = color == null || item.color == color
            val matchesFormat = format == null || item.format == format
            val matchesQuery = trimmed.isEmpty() ||
                item.selectedText.lowercase(Locale.ROOT).contains(trimmed) ||
                item.annotation.lowercase(Locale.ROOT).contains(trimmed) ||
                (item.documentTitle?.lowercase(Locale.ROOT)?.contains(trimmed) == true)
            matchesDoc && matchesColor && matchesFormat && matchesQuery
        }
    }
}

object HighlightLocationFormatter {
    private val TITLE_FIELD = Regex(""""title"\s*:\s*"([^"]+)"""")
    private val TOTAL_PROGRESSION_FIELD = Regex(""""totalProgression"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
    private val PROGRESSION_FIELD = Regex(""""progression"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")

    fun formatLocation(item: HighlightItem): String {
        return when (item.format) {
            DocumentFormat.PDF -> item.pageNumberOneBased?.let { "Page $it" } ?: "PDF"
            DocumentFormat.EPUB -> formatEpubLocatorSummary(item.locatorJson)
            else -> item.format.label
        }
    }

    fun formatEpubLocatorSummary(locatorJson: String?): String {
        if (locatorJson.isNullOrBlank()) return "EPUB"
        val chapter = TITLE_FIELD.find(locatorJson)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val pct = TOTAL_PROGRESSION_FIELD.find(locatorJson)?.groupValues?.get(1)?.toFloatOrNull()
            ?: PROGRESSION_FIELD.find(locatorJson)?.groupValues?.get(1)?.toFloatOrNull()
        val pctLabel = pct?.takeIf { it.isFinite() && it in 0f..1f }?.let { "${Math.round(it * 100f)}%" }
        return listOfNotNull(chapter, pctLabel).joinToString(" · ").ifEmpty { "EPUB" }
    }

    fun displayExcerpt(item: HighlightItem): String {
        val clean = item.selectedText.trim()
        return clean.ifEmpty { "Highlighted region" }
    }

    fun formatShareableText(item: HighlightItem): String = buildString {
        val excerpt = displayExcerpt(item)
        if (item.selectedText.isNotBlank()) {
            append("\u201C").append(excerpt).append("\u201D")
        } else {
            append(excerpt)
        }
        val source = listOfNotNull(
            item.documentTitle?.takeIf { it.isNotBlank() },
            formatLocation(item)
        ).joinToString(" \u00B7 ")
        if (source.isNotEmpty()) {
            append("\n— ").append(source)
        }
        if (item.annotation.isNotBlank()) {
            append("\n\nNote: ").append(item.annotation.trim())
        }
    }
}

/**
 * Pure-Kotlin helper preventing duplicate highlight rows on rapid taps or repeated saves
 * of the exact same PDF region/text or EPUB locator passage.
 */
object HighlightDuplicateGuard {
    fun matchesPdf(
        existing: HighlightItem,
        documentId: Long,
        pageIndex: Int,
        rects: List<PdfNormalizedRect>,
        selectedText: String,
        tolerance: Float = 0.004f
    ): Boolean {
        if (existing.documentId != documentId || existing.format != DocumentFormat.PDF) return false
        if (existing.pageIndex != pageIndex) return false
        if (!existing.selectedText.trim().equals(selectedText.trim(), ignoreCase = false)) return false
        if (existing.rects.size != rects.size || rects.isEmpty()) return false
        return existing.rects.zip(rects).all { (a, b) ->
            kotlin.math.abs(a.left - b.left) <= tolerance &&
                kotlin.math.abs(a.top - b.top) <= tolerance &&
                kotlin.math.abs(a.right - b.right) <= tolerance &&
                kotlin.math.abs(a.bottom - b.bottom) <= tolerance
        }
    }

    fun matchesEpub(
        existing: HighlightItem,
        documentId: Long,
        locatorJson: String,
        selectedText: String
    ): Boolean {
        if (existing.documentId != documentId || existing.format != DocumentFormat.EPUB) return false
        val normalizedLoc = locatorJson.trim()
        val existingLoc = existing.locatorJson?.trim() ?: return false
        return existingLoc == normalizedLoc && existing.selectedText.trim() == selectedText.trim()
    }

    fun sortForReader(
        highlights: List<HighlightItem>,
        documentId: Long,
        colorFilter: HighlightColor? = null
    ): List<HighlightItem> {
        return highlights
            .filter { it.documentId == documentId && (colorFilter == null || it.color == colorFilter) }
            .sortedWith(
                compareBy<HighlightItem> {
                    if (it.format == DocumentFormat.PDF) (it.pageIndex ?: Int.MAX_VALUE) else 0
                }.thenBy {
                    it.createdAtMillis
                }.thenBy {
                    it.id
                }
            )
    }
}

object UnifiedMarginEntriesBuilder {
    fun build(
        tab: NotesContentTab,
        highlights: List<HighlightItem>,
        notes: List<NoteItem>,
        query: String,
        documentFilterId: Long? = null,
        colorFilter: HighlightColor? = null,
        formatFilter: DocumentFormat? = null,
        sortOption: NotesSortOption = NotesSortOption.RECENT
    ): List<MarginEntry> {
        val hasHighlightOnlyFilter = colorFilter != null || formatFilter != null
        val filteredHighlights = if (tab == NotesContentTab.NOTES) {
            emptyList()
        } else {
            HighlightFilter.filter(
                highlights = highlights,
                documentId = documentFilterId,
                color = colorFilter,
                query = query,
                format = formatFilter
            ).map { MarginEntry.HighlightEntry(it) }
        }

        val filteredNotes = if (tab == NotesContentTab.HIGHLIGHTS || hasHighlightOnlyFilter) {
            emptyList()
        } else {
            NotesFilter.filter(notes, query, kindFilter = null)
                .filter { note -> documentFilterId == null || note.documentId == documentFilterId }
                .map { MarginEntry.NoteEntry(it) }
        }

        val combined = filteredHighlights + filteredNotes
        return when (sortOption) {
            NotesSortOption.RECENT -> combined.sortedByDescending { it.sortTimestampMillis }
            NotesSortOption.OLDEST -> combined.sortedBy { it.sortTimestampMillis }
            NotesSortOption.BOOK -> combined.sortedWith(
                compareBy<MarginEntry> { entry ->
                    when (entry) {
                        is MarginEntry.HighlightEntry ->
                            entry.highlight.documentTitle?.lowercase(Locale.ROOT) ?: "\uFFFF"
                        is MarginEntry.NoteEntry ->
                            entry.note.documentTitle?.lowercase(Locale.ROOT) ?: "\uFFFF"
                    }
                }.thenBy { entry ->
                    when (entry) {
                        is MarginEntry.HighlightEntry -> entry.highlight.pageIndex ?: Int.MAX_VALUE
                        is MarginEntry.NoteEntry -> Int.MAX_VALUE
                    }
                }.thenByDescending { it.sortTimestampMillis }
            )
            NotesSortOption.COLOR -> combined.sortedWith(
                compareBy<MarginEntry> { entry ->
                    when (entry) {
                        is MarginEntry.HighlightEntry -> entry.highlight.color.ordinal
                        is MarginEntry.NoteEntry -> Int.MAX_VALUE
                    }
                }.thenByDescending { it.sortTimestampMillis }
            )
        }
    }
}

object CrossFormatHighlightNavigator {
    fun resolveTarget(
        highlight: HighlightItem,
        documents: List<DocumentItem>
    ): HighlightNavigationTarget? {
        if (highlight.id <= 0L) return null
        val doc = documents.find { it.id == highlight.documentId } ?: return null
        if (doc.format != highlight.format) return null

        return when (highlight.format) {
            DocumentFormat.PDF -> {
                val pageIdx = highlight.pageIndex ?: return null
                if (pageIdx < 0) return null
                if (highlight.rects.none { it.isValid() }) return null
                HighlightNavigationTarget(
                    documentId = doc.id,
                    highlightId = highlight.id,
                    format = DocumentFormat.PDF,
                    pageIndex = pageIdx,
                    locatorJson = null
                )
            }

            DocumentFormat.EPUB -> {
                val json = highlight.locatorJson?.trim() ?: return null
                if (!json.startsWith("{") || !json.endsWith("}") || !json.contains("\"href\"")) {
                    return null
                }
                HighlightNavigationTarget(
                    documentId = doc.id,
                    highlightId = highlight.id,
                    format = DocumentFormat.EPUB,
                    pageIndex = null,
                    locatorJson = json
                )
            }

            else -> null
        }
    }
}
