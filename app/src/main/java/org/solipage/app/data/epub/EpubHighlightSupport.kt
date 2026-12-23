package org.solipage.app.data.epub

import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem

/**
 * Validated capture of an active EPUB text selection before persistence.
 */
data class EpubHighlightDraft(
    val locatorJson: String,
    val selectedText: String
)

/**
 * Pure-Kotlin representation of a Readium `Decoration` for the `"solipage_highlights"` group,
 * enabling deterministic diffing and JVM unit testing without Android/WebView stubs.
 */
data class EpubDecorationSpec(
    val id: String,
    val highlightId: Long,
    val locatorJson: String,
    val tintColorInt: Int,
    val isActive: Boolean = false
)

/**
 * Shared constants and pure logic for Readium 3.1.2 EPUB highlights and decorations.
 */
object EpubHighlightSupport {
    const val HIGHLIGHT_GROUP = "solipage_highlights"
    private const val DECORATION_ID_PREFIX = "solipage_hl_"

    fun decorationId(highlightId: Long): String = "$DECORATION_ID_PREFIX$highlightId"

    fun parseHighlightId(decorationId: String?): Long? {
        if (decorationId.isNullOrBlank() || !decorationId.startsWith(DECORATION_ID_PREFIX)) {
            return null
        }
        return decorationId.removePrefix(DECORATION_ID_PREFIX).toLongOrNull()?.takeIf { it > 0L }
    }

    fun tintColorInt(color: HighlightColor, isDarkSurface: Boolean): Int {
        return (if (isDarkSurface) color.darkHex else color.lightHex).toInt()
    }

    /**
     * Validates an active EPUB text selection before persisting to Room.
     * Rejects malformed/missing locator JSON or blank selected text.
     */
    fun validateDraft(locatorJson: String?, selectedText: String?): EpubHighlightDraft? {
        if (!EpubProgressValidator.hasValidLocatorStructure(locatorJson)) return null
        val cleanText = selectedText?.trim().orEmpty()
        if (cleanText.isEmpty()) return null
        return EpubHighlightDraft(
            locatorJson = locatorJson!!.trim(),
            selectedText = cleanText
        )
    }

    /**
     * Maps stored highlights for a single EPUB document into deterministic decoration specs.
     * Filters out non-EPUB rows, other documents, unsaved IDs, blank text, and malformed locators.
     */
    fun buildDecorationSpecs(
        documentId: Long,
        highlights: List<HighlightItem>,
        isDarkSurface: Boolean,
        activeHighlightId: Long? = null
    ): List<EpubDecorationSpec> {
        return highlights
            .asSequence()
            .filter { item ->
                item.id > 0L &&
                    item.documentId == documentId &&
                    item.format == DocumentFormat.EPUB &&
                    item.selectedText.isNotBlank() &&
                    EpubProgressValidator.hasValidLocatorStructure(item.locatorJson)
            }
            .sortedBy { it.id }
            .map { item ->
                EpubDecorationSpec(
                    id = decorationId(item.id),
                    highlightId = item.id,
                    locatorJson = item.locatorJson!!.trim(),
                    tintColorInt = tintColorInt(item.color, isDarkSurface),
                    isActive = activeHighlightId != null && item.id == activeHighlightId
                )
            }
            .toList()
    }

    /**
     * Computes a stable signature covering only visual decoration properties
     * (`id`, `tintColorInt`, `isActive`, and exact `locatorJson`) so unrelated reads
     * or annotation-only edits do not trigger unnecessary WebView decoration redraws.
     */
    fun computeSignature(specs: List<EpubDecorationSpec>): String {
        if (specs.isEmpty()) return "empty"
        return specs.joinToString(separator = "|") { spec ->
            "${spec.id}:${spec.tintColorInt}:${spec.isActive}:${spec.locatorJson.hashCode()}:${spec.locatorJson.length}"
        }
    }
}

/**
 * Per-navigator-instance tracker preventing redundant `applyDecorations` calls
 * while guaranteeing full restoration whenever a fragment is newly created or recreated.
 */
class EpubDecorationSyncTracker {
    private var lastAppliedSignature: String? = null

    fun shouldApply(specs: List<EpubDecorationSpec>): Boolean {
        val signature = EpubHighlightSupport.computeSignature(specs)
        return signature != lastAppliedSignature
    }

    fun markApplied(specs: List<EpubDecorationSpec>) {
        lastAppliedSignature = EpubHighlightSupport.computeSignature(specs)
    }

    fun reset() {
        lastAppliedSignature = null
    }
}
