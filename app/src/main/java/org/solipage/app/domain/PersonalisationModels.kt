package org.solipage.app.domain

import org.solipage.app.data.epub.EpubFontOption
import org.solipage.app.data.epub.EpubTextAlignOption
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.prefs.UserPreferences

/**
 * Eight restrained literary accent palettes for light, dark, and AMOLED surfaces.
 */
enum class AccentColor(
    val label: String,
    val lightPrimaryHex: Long,
    val lightContainerHex: Long,
    val darkPrimaryHex: Long,
    val darkContainerHex: Long
) {
    SAGE("Sage", 0xFF2F5D50, 0xFFDCE7E3, 0xFF80B6A6, 0xFF1F352F),
    INK_BLUE("Ink Blue", 0xFF2D4D6E, 0xFFDCE5EE, 0xFF87B0D8, 0xFF1D2E40),
    INDIGO("Indigo", 0xFF474973, 0xFFE2E2EF, 0xFF9EA1D4, 0xFF25263D),
    TERRACOTTA("Terracotta", 0xFF8C4A3A, 0xFFF0DFDA, 0xFFD99584, 0xFF3A241E),
    OCHRE("Ochre", 0xFF7D5D2E, 0xFFEDE4D4, 0xFFD4B47A, 0xFF352A18),
    PLUM("Plum", 0xFF66425A, 0xFFEBDFE7, 0xFFC89EB9, 0xFF32222D),
    FOREST("Forest", 0xFF3A5A40, 0xFFDFE8E0, 0xFF8FB896, 0xFF213124),
    GRAPHITE("Graphite", 0xFF4A4D52, 0xFFE5E6E8, 0xFFB0B4BC, 0xFF2A2C30)
}

enum class InterfaceFont(val label: String) {
    SYSTEM("System"),
    SANS_SERIF("Sans-serif"),
    SERIF("Serif")
}

enum class AnimationPreference(val label: String, val description: String) {
    FULL("Full", "Standard transitions and page-turn effects"),
    SUBTLE("Subtle", "Gentle short fades with reduced motion"),
    OFF("Off", "Instant transitions with no animations")
}

enum class InterfaceDensity(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact")
}

enum class ReaderOrientation(val label: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class ReadingPreset(
    val label: String,
    val description: String
) {
    COMFORT("Comfort", "Warm paper, relaxed paging"),
    STUDY("Study", "Crisp contrast, scroll friendly"),
    NIGHT("Night", "Dark low-glare reading"),
    CLASSIC("Classic", "Traditional book feel")
}

/**
 * Applies built-in presets strictly within the active format's scope:
 * - PDF presets never touch `epubTypography`.
 * - EPUB presets never touch `pdfAppearanceTheme`.
 * - Unrelated app appearance, behaviour, and privacy preferences remain unchanged.
 */
object ReadingPresets {
    fun apply(
        current: UserPreferences,
        preset: ReadingPreset,
        isPdf: Boolean
    ): UserPreferences {
        return if (isPdf) {
            when (preset) {
                ReadingPreset.COMFORT -> current.copy(
                    pdfAppearanceTheme = PdfAppearanceTheme.WARM_PAPER,
                    readerSurfaceTone = ReaderSurfaceTone.SEPIA,
                    readerScrollMode = ReaderScrollMode.HORIZONTAL,
                    pageTransitionStyle = PageTransitionStyle.SLIDE
                )
                ReadingPreset.STUDY -> current.copy(
                    pdfAppearanceTheme = PdfAppearanceTheme.ORIGINAL,
                    readerSurfaceTone = ReaderSurfaceTone.PAPER,
                    readerScrollMode = ReaderScrollMode.VERTICAL,
                    pageTransitionStyle = PageTransitionStyle.INSTANT
                )
                ReadingPreset.NIGHT -> current.copy(
                    pdfAppearanceTheme = PdfAppearanceTheme.DARK_READING,
                    readerSurfaceTone = ReaderSurfaceTone.SLATE,
                    readerScrollMode = ReaderScrollMode.HORIZONTAL,
                    pageTransitionStyle = PageTransitionStyle.SLIDE
                )
                ReadingPreset.CLASSIC -> current.copy(
                    pdfAppearanceTheme = PdfAppearanceTheme.WARM_PAPER,
                    readerSurfaceTone = ReaderSurfaceTone.SEPIA,
                    readerScrollMode = ReaderScrollMode.HORIZONTAL,
                    pageTransitionStyle = PageTransitionStyle.PAGE_CURL
                )
            }
        } else {
            when (preset) {
                ReadingPreset.COMFORT -> current.copy(
                    readerSurfaceTone = ReaderSurfaceTone.SEPIA,
                    readerScrollMode = ReaderScrollMode.HORIZONTAL,
                    pageTransitionStyle = PageTransitionStyle.SLIDE,
                    epubTypography = EpubTypographySettings(
                        publisherStyles = false,
                        fontOption = EpubFontOption.SERIF,
                        fontSizeScale = 1.15,
                        lineHeight = 1.65,
                        paragraphSpacing = 0.8,
                        pageMargins = 1.5,
                        textAlign = EpubTextAlignOption.START
                    )
                )
                ReadingPreset.STUDY -> current.copy(
                    readerSurfaceTone = ReaderSurfaceTone.PAPER,
                    readerScrollMode = ReaderScrollMode.VERTICAL,
                    pageTransitionStyle = PageTransitionStyle.INSTANT,
                    epubTypography = EpubTypographySettings(
                        publisherStyles = false,
                        fontOption = EpubFontOption.SANS_SERIF,
                        fontSizeScale = 1.0,
                        lineHeight = 1.45,
                        paragraphSpacing = 0.6,
                        pageMargins = 1.1,
                        textAlign = EpubTextAlignOption.START
                    )
                )
                ReadingPreset.NIGHT -> current.copy(
                    readerSurfaceTone = ReaderSurfaceTone.SLATE,
                    readerScrollMode = ReaderScrollMode.HORIZONTAL,
                    pageTransitionStyle = PageTransitionStyle.SLIDE,
                    epubTypography = EpubTypographySettings(
                        publisherStyles = false,
                        fontOption = EpubFontOption.SERIF,
                        fontSizeScale = 1.1,
                        lineHeight = 1.6,
                        paragraphSpacing = 0.7,
                        pageMargins = 1.4,
                        textAlign = EpubTextAlignOption.START
                    )
                )
                ReadingPreset.CLASSIC -> current.copy(
                    readerSurfaceTone = ReaderSurfaceTone.SEPIA,
                    readerScrollMode = ReaderScrollMode.HORIZONTAL,
                    pageTransitionStyle = PageTransitionStyle.PAGE_CURL,
                    epubTypography = EpubTypographySettings(
                        publisherStyles = false,
                        fontOption = EpubFontOption.SERIF,
                        fontSizeScale = 1.05,
                        lineHeight = 1.5,
                        paragraphSpacing = 0.5,
                        pageMargins = 1.2,
                        textAlign = EpubTextAlignOption.JUSTIFY
                    )
                )
            }
        }
    }

    fun matchingPreset(prefs: UserPreferences, isPdf: Boolean): ReadingPreset? {
        return ReadingPreset.entries.find { preset ->
            val candidate = apply(prefs, preset, isPdf)
            if (isPdf) {
                prefs.pdfAppearanceTheme == candidate.pdfAppearanceTheme &&
                    prefs.readerSurfaceTone == candidate.readerSurfaceTone &&
                    prefs.readerScrollMode == candidate.readerScrollMode &&
                    prefs.pageTransitionStyle == candidate.pageTransitionStyle
            } else {
                prefs.readerSurfaceTone == candidate.readerSurfaceTone &&
                    prefs.readerScrollMode == candidate.readerScrollMode &&
                    prefs.pageTransitionStyle == candidate.pageTransitionStyle &&
                    prefs.epubTypography.sanitized() == candidate.epubTypography.sanitized()
            }
        }
    }
}
