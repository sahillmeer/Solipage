package org.solipage.app.data.epub

import kotlin.math.abs
import kotlin.math.round

enum class EpubFontOption(
    val label: String,
    val licenseNote: String
) {
    PUBLISHER("Publisher", "Uses the book's embedded or default typeface"),
    SERIF("Serif", "Android system serif"),
    SANS_SERIF("Sans", "Android system sans-serif"),
    DUOSPACE("Duospace", "iA Writer Duospace · bundled via Readium (SIL OFL 1.1)"),
    ACCESSIBLE_DFA("Accessible", "Accessible DfA by Orange · bundled via Readium (SIL OFL 1.1)"),
    OPEN_DYSLEXIC("OpenDyslexic", "OpenDyslexic · bundled via Readium")
}

enum class EpubTextAlignOption(val label: String) {
    DEFAULT("Default"),
    START("Left"),
    JUSTIFY("Justify")
}

enum class EpubTypographyPreset(
    val label: String,
    val description: String
) {
    PUBLISHER("Publisher", "Book defaults"),
    CLASSIC("Classic", "Serif, balanced"),
    COMFORT("Comfort", "Airy spacing"),
    COMPACT("Compact", "Dense layout")
}

/**
 * Persisted EPUB typography settings kept strictly independent of PDF preferences.
 * Pure Kotlin so sanitization, presets, and equality checks are JVM unit-testable.
 */
data class EpubTypographySettings(
    val publisherStyles: Boolean = true,
    val fontOption: EpubFontOption = EpubFontOption.PUBLISHER,
    val fontSizeScale: Double = 1.0,
    val lineHeight: Double = 1.4,
    val paragraphSpacing: Double = 0.5,
    val pageMargins: Double = 1.2,
    val textAlign: EpubTextAlignOption = EpubTextAlignOption.DEFAULT
) {
    fun sanitized(): EpubTypographySettings = copy(
        fontSizeScale = roundStep(fontSizeScale.safeClamp(MIN_FONT_SIZE, MAX_FONT_SIZE, 1.0), 0.05),
        lineHeight = roundStep(lineHeight.safeClamp(MIN_LINE_HEIGHT, MAX_LINE_HEIGHT, 1.4), 0.1),
        paragraphSpacing = roundStep(paragraphSpacing.safeClamp(MIN_PARAGRAPH_SPACING, MAX_PARAGRAPH_SPACING, 0.5), 0.1),
        pageMargins = roundStep(pageMargins.safeClamp(MIN_PAGE_MARGINS, MAX_PAGE_MARGINS, 1.2), 0.1),
        fontOption = if (publisherStyles) fontOption else fontOption
    )

    fun applyPreset(preset: EpubTypographyPreset): EpubTypographySettings = when (preset) {
        EpubTypographyPreset.PUBLISHER -> EpubTypographySettings(
            publisherStyles = true,
            fontOption = EpubFontOption.PUBLISHER,
            fontSizeScale = 1.0,
            lineHeight = 1.4,
            paragraphSpacing = 0.5,
            pageMargins = 1.2,
            textAlign = EpubTextAlignOption.DEFAULT
        )
        EpubTypographyPreset.CLASSIC -> EpubTypographySettings(
            publisherStyles = false,
            fontOption = EpubFontOption.SERIF,
            fontSizeScale = 1.05,
            lineHeight = 1.5,
            paragraphSpacing = 0.6,
            pageMargins = 1.2,
            textAlign = EpubTextAlignOption.JUSTIFY
        )
        EpubTypographyPreset.COMFORT -> EpubTypographySettings(
            publisherStyles = false,
            fontOption = EpubFontOption.SERIF,
            fontSizeScale = 1.2,
            lineHeight = 1.7,
            paragraphSpacing = 0.9,
            pageMargins = 1.6,
            textAlign = EpubTextAlignOption.START
        )
        EpubTypographyPreset.COMPACT -> EpubTypographySettings(
            publisherStyles = false,
            fontOption = EpubFontOption.SANS_SERIF,
            fontSizeScale = 0.95,
            lineHeight = 1.3,
            paragraphSpacing = 0.3,
            pageMargins = 0.8,
            textAlign = EpubTextAlignOption.START
        )
    }

    fun matchingPreset(): EpubTypographyPreset? {
        val current = sanitized()
        return EpubTypographyPreset.entries.find { preset ->
            val target = applyPreset(preset)
            if (preset == EpubTypographyPreset.PUBLISHER) {
                current.publisherStyles &&
                    approxEq(current.fontSizeScale, target.fontSizeScale) &&
                    approxEq(current.pageMargins, target.pageMargins)
            } else {
                !current.publisherStyles &&
                    current.fontOption == target.fontOption &&
                    approxEq(current.fontSizeScale, target.fontSizeScale) &&
                    approxEq(current.lineHeight, target.lineHeight) &&
                    approxEq(current.paragraphSpacing, target.paragraphSpacing) &&
                    approxEq(current.pageMargins, target.pageMargins) &&
                    current.textAlign == target.textAlign
            }
        }
    }

    companion object {
        const val MIN_FONT_SIZE = 0.75
        const val MAX_FONT_SIZE = 2.0
        const val MIN_LINE_HEIGHT = 1.0
        const val MAX_LINE_HEIGHT = 2.2
        const val MIN_PARAGRAPH_SPACING = 0.0
        const val MAX_PARAGRAPH_SPACING = 2.0
        const val MIN_PAGE_MARGINS = 0.5
        const val MAX_PAGE_MARGINS = 2.5

        private fun Double.safeClamp(min: Double, max: Double, fallback: Double): Double {
            if (!isFinite()) return fallback
            return coerceIn(min, max)
        }

        private fun roundStep(value: Double, step: Double): Double {
            return round(value / step) * step
        }

        private fun approxEq(a: Double, b: Double): Boolean = abs(a - b) < 0.001
    }
}

/**
 * Pure-Kotlin flattened entry from an EPUB table of contents (or reading-order fallback).
 */
data class EpubTocItem(
    val index: Int,
    val title: String,
    val href: String,
    val depth: Int
)

data class EpubTocSourceNode(
    val title: String?,
    val href: String,
    val children: List<EpubTocSourceNode> = emptyList()
)

object EpubTocNavigator {
    private const val MAX_DEPTH = 4

    fun flatten(
        tocNodes: List<EpubTocSourceNode>,
        readingOrderFallback: List<EpubTocSourceNode> = emptyList()
    ): List<EpubTocItem> {
        val source = if (tocNodes.isNotEmpty()) tocNodes else readingOrderFallback
        val out = ArrayList<EpubTocItem>()
        fun visit(nodes: List<EpubTocSourceNode>, depth: Int) {
            for (node in nodes) {
                val cleanHref = node.href.trim()
                if (cleanHref.isEmpty()) continue
                val cleanTitle = node.title?.trim().orEmpty()
                    .ifEmpty { "Section ${out.size + 1}" }
                out.add(
                    EpubTocItem(
                        index = out.size,
                        title = cleanTitle,
                        href = cleanHref,
                        depth = depth.coerceAtMost(MAX_DEPTH)
                    )
                )
                if (node.children.isNotEmpty()) {
                    visit(node.children, depth + 1)
                }
            }
        }
        visit(source, 0)
        return out
    }

    fun normalizeHref(href: String?): String {
        if (href.isNullOrBlank()) return ""
        return href
            .trim()
            .substringBefore('#')
            .substringBefore('?')
            .trimStart('/')
            .lowercase()
    }

    fun findCurrentChapterIndex(items: List<EpubTocItem>, currentHref: String?): Int? {
        if (items.isEmpty()) return null
        val normalized = normalizeHref(currentHref)
        if (normalized.isEmpty()) return null

        val exact = items.indexOfFirst { normalizeHref(it.href) == normalized }
        if (exact >= 0) return exact

        val suffixMatch = items.indexOfFirst {
            val candidate = normalizeHref(it.href)
            candidate.isNotEmpty() && (normalized.endsWith(candidate) || candidate.endsWith(normalized))
        }
        return suffixMatch.takeIf { it >= 0 }
    }

    fun currentChapterTitle(items: List<EpubTocItem>, currentHref: String?): String? {
        val idx = findCurrentChapterIndex(items, currentHref) ?: return null
        return items[idx].title
    }

    fun previousChapter(items: List<EpubTocItem>, currentHref: String?): EpubTocItem? {
        if (items.isEmpty()) return null
        val idx = findCurrentChapterIndex(items, currentHref) ?: return null
        return if (idx > 0) items[idx - 1] else null
    }

    fun nextChapter(items: List<EpubTocItem>, currentHref: String?): EpubTocItem? {
        if (items.isEmpty()) return null
        val idx = findCurrentChapterIndex(items, currentHref) ?: return items.firstOrNull()
        return if (idx < items.lastIndex) items[idx + 1] else null
    }
}
