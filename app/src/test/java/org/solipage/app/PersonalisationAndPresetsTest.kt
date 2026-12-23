package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.data.prefs.UserPreferences
import org.solipage.app.domain.AccentColor
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.InterfaceDensity
import org.solipage.app.domain.InterfaceFont
import org.solipage.app.domain.ReaderOrientation
import org.solipage.app.domain.ReadingPreset
import org.solipage.app.domain.ReadingPresets
import org.solipage.app.domain.ThemeMode

class PersonalisationAndPresetsTest {

    @Test
    fun allThemeAccentFontDensityMotionAndOrientationEnumsExistWithSafeFallbacks() {
        assertEquals(4, ThemeMode.entries.size)
        assertTrue(ThemeMode.entries.contains(ThemeMode.AMOLED))
        assertEquals(8, AccentColor.entries.size)
        assertEquals(8, AccentColor.entries.map { it.lightPrimaryHex }.toSet().size)
        assertEquals(3, InterfaceFont.entries.size)
        assertEquals(3, AnimationPreference.entries.size)
        assertEquals(2, InterfaceDensity.entries.size)
        assertEquals(3, ReaderOrientation.entries.size)
        assertEquals(4, ReadingPreset.entries.size)

        assertEquals(ThemeMode.AMOLED, AppPreferences.enumOrDefault("AMOLED", ThemeMode.SYSTEM))
        assertEquals(AccentColor.SAGE, AppPreferences.enumOrDefault("BOGUS", AccentColor.SAGE))
        assertEquals(InterfaceFont.SERIF, AppPreferences.enumOrDefault("SERIF", InterfaceFont.SYSTEM))
        assertEquals(AnimationPreference.SUBTLE, AppPreferences.enumOrDefault("SUBTLE", AnimationPreference.FULL))
        assertEquals(InterfaceDensity.COMPACT, AppPreferences.enumOrDefault("COMPACT", InterfaceDensity.COMFORTABLE))
        assertEquals(ReaderOrientation.LANDSCAPE, AppPreferences.enumOrDefault("LANDSCAPE", ReaderOrientation.AUTO))
    }

    @Test
    fun pdfPresetsNeverModifyEpubTypographyOrUnrelatedAppPreferences() {
        val customEpub = EpubTypographySettings(publisherStyles = false, fontSizeScale = 1.45, lineHeight = 1.8)
        val initial = UserPreferences(
            themeMode = ThemeMode.AMOLED,
            accentColor = AccentColor.TERRACOTTA,
            interfaceFont = InterfaceFont.SERIF,
            hapticsEnabled = false,
            readerOrientation = ReaderOrientation.PORTRAIT,
            volumeKeyNavigation = true,
            epubTypography = customEpub
        )

        for (preset in ReadingPreset.entries) {
            val applied = ReadingPresets.apply(initial, preset, isPdf = true)
            assertEquals(preset, ReadingPresets.matchingPreset(applied, isPdf = true))
            assertEquals(customEpub, applied.epubTypography)
            assertEquals(ThemeMode.AMOLED, applied.themeMode)
            assertEquals(AccentColor.TERRACOTTA, applied.accentColor)
            assertEquals(InterfaceFont.SERIF, applied.interfaceFont)
            assertFalse(applied.hapticsEnabled)
            assertEquals(ReaderOrientation.PORTRAIT, applied.readerOrientation)
            assertTrue(applied.volumeKeyNavigation)
        }
    }

    @Test
    fun epubPresetsNeverModifyPdfAppearanceOrUnrelatedAppPreferences() {
        val initial = UserPreferences(
            themeMode = ThemeMode.DARK,
            accentColor = AccentColor.INK_BLUE,
            pdfAppearanceTheme = PdfAppearanceTheme.DARK_READING,
            showReaderClock = false,
            showReaderBattery = true
        )

        for (preset in ReadingPreset.entries) {
            val applied = ReadingPresets.apply(initial, preset, isPdf = false)
            assertEquals(preset, ReadingPresets.matchingPreset(applied, isPdf = false))
            assertEquals(PdfAppearanceTheme.DARK_READING, applied.pdfAppearanceTheme)
            assertEquals(ThemeMode.DARK, applied.themeMode)
            assertEquals(AccentColor.INK_BLUE, applied.accentColor)
            assertFalse(applied.showReaderClock)
            assertTrue(applied.showReaderBattery)
        }

        // Adjusting any single setting after a preset stays editable and clears exact preset match
        val classic = ReadingPresets.apply(initial, ReadingPreset.CLASSIC, isPdf = false)
        val tweaked = classic.copy(epubTypography = classic.epubTypography.copy(fontSizeScale = 1.55))
        assertNotEquals(classic.epubTypography.fontSizeScale, tweaked.epubTypography.fontSizeScale, 0.001)
        assertNull(ReadingPresets.matchingPreset(tweaked, isPdf = false))
    }

    @Test
    fun statusIndicatorDerivedPropertyReflectsIndependentClockAndBatteryToggles() {
        assertTrue(UserPreferences(showReaderClock = true, showReaderBattery = false).showReaderStatusIndicators)
        assertTrue(UserPreferences(showReaderClock = false, showReaderBattery = true).showReaderStatusIndicators)
        assertFalse(UserPreferences(showReaderClock = false, showReaderBattery = false).showReaderStatusIndicators)
    }
}
