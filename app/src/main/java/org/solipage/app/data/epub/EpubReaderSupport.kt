package org.solipage.app.data.epub

import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.domain.ReaderSurfaceTone
import kotlin.math.roundToInt

/**
 * Pure-Kotlin helper preventing excessive SQLite writes while reading EPUBs
 * and rejecting malformed/invalid locator updates without fabricating values.
 */
class EpubProgressTracker(
    private val minIntervalMillis: Long = 800L
) {
    private var lastSavedLocatorJson: String? = null
    private var lastSavedProgression: Float? = null
    private var lastSavedAtMillis: Long = 0L

    fun seed(initialLocatorJson: String?, initialProgression: Float?) {
        lastSavedLocatorJson = initialLocatorJson
        lastSavedProgression = initialProgression
    }

    fun shouldPersist(
        locatorJson: String?,
        progression: Float?,
        nowMillis: Long,
        force: Boolean = false
    ): Boolean {
        if (!EpubProgressValidator.hasValidLocatorStructure(locatorJson)) return false
        if (progression != null && !EpubProgressValidator.isValidProgression(progression)) return false

        val normalized = locatorJson!!.trim()
        val changed = normalized != lastSavedLocatorJson || progression != lastSavedProgression
        if (!changed) return false

        if (!force && lastSavedAtMillis > 0L && (nowMillis - lastSavedAtMillis) < minIntervalMillis) {
            return false
        }
        return true
    }

    fun markPersisted(locatorJson: String, progression: Float?, nowMillis: Long) {
        lastSavedLocatorJson = locatorJson.trim()
        lastSavedProgression = progression
        lastSavedAtMillis = nowMillis
    }
}

/**
 * Deterministic fragment tag helper ensuring one navigator fragment per document
 * and avoiding duplicate creation across recompositions.
 */
object EpubFragmentLifecyclePolicy {
    fun tagForDocument(documentId: Long): String = "solipage_epub_navigator_$documentId"
}

/**
 * Simple value holder mapping Solipage reader settings to EPUB styling values.
 * Pure Kotlin so it can be unit-tested without Android framework stubs.
 */
data class EpubThemeSpec(
    val isDark: Boolean,
    val backgroundColorInt: Int,
    val textColorInt: Int,
    val scroll: Boolean
)

object EpubPreferenceMapper {
    fun mapToSpec(
        surfaceTone: ReaderSurfaceTone,
        scrollMode: ReaderScrollMode
    ): EpubThemeSpec {
        return EpubThemeSpec(
            isDark = surfaceTone == ReaderSurfaceTone.SLATE,
            backgroundColorInt = surfaceTone.backgroundHex.toInt(),
            textColorInt = surfaceTone.inkHex.toInt(),
            scroll = scrollMode == ReaderScrollMode.VERTICAL
        )
    }

    fun formatProgressPercent(progression: Float?): String? {
        val valid = EpubProgressValidator.sanitizeProgression(progression) ?: return null
        return "${(valid * 100f).roundToInt()}%"
    }
}
