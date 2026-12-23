package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.epub.EpubFontOption
import org.solipage.app.data.epub.EpubTextAlignOption
import org.solipage.app.data.epub.EpubTocNavigator
import org.solipage.app.data.epub.EpubTocSourceNode
import org.solipage.app.data.epub.EpubTypographyPreset
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.data.prefs.UserPreferences

class EpubTypographyAndTocTest {

    @Test
    fun typographySanitizationClampsOutOfRangeAndNonFiniteValues() {
        val dirty = EpubTypographySettings(
            publisherStyles = false,
            fontOption = EpubFontOption.DUOSPACE,
            fontSizeScale = 9.0,
            lineHeight = Double.NaN,
            paragraphSpacing = -3.0,
            pageMargins = Double.POSITIVE_INFINITY,
            textAlign = EpubTextAlignOption.JUSTIFY
        )
        val clean = dirty.sanitized()
        assertEquals(EpubTypographySettings.MAX_FONT_SIZE, clean.fontSizeScale, 0.001)
        assertEquals(1.4, clean.lineHeight, 0.001)
        assertEquals(EpubTypographySettings.MIN_PARAGRAPH_SPACING, clean.paragraphSpacing, 0.001)
        assertEquals(1.2, clean.pageMargins, 0.001)
        assertEquals(EpubFontOption.DUOSPACE, clean.fontOption)
        assertEquals(EpubTextAlignOption.JUSTIFY, clean.textAlign)
    }

    @Test
    fun presetsRoundTripCleanlyAndCustomValuesClearActivePreset() {
        val base = EpubTypographySettings()
        for (preset in EpubTypographyPreset.entries) {
            val applied = base.applyPreset(preset)
            assertEquals(preset, applied.matchingPreset())
        }

        val comfort = base.applyPreset(EpubTypographyPreset.COMFORT)
        assertFalse(comfort.publisherStyles)
        assertTrue(comfort.lineHeight >= 1.6)
        assertNull(comfort.copy(fontSizeScale = 1.65).matchingPreset())

        val publisher = base.applyPreset(EpubTypographyPreset.PUBLISHER)
        assertTrue(publisher.publisherStyles)
    }

    @Test
    fun fontOptionsExposeLicenseMetadataAndEnumFallbackWorks() {
        assertEquals(6, EpubFontOption.entries.size)
        for (option in EpubFontOption.entries) {
            assertTrue(option.label.isNotBlank())
            assertTrue(option.licenseNote.isNotBlank())
        }
        assertEquals(
            EpubFontOption.PUBLISHER,
            AppPreferences.enumOrDefault("UNKNOWN_FONT", EpubFontOption.PUBLISHER)
        )
        assertEquals(
            EpubFontOption.OPEN_DYSLEXIC,
            AppPreferences.enumOrDefault("OPEN_DYSLEXIC", EpubFontOption.PUBLISHER)
        )
        assertEquals(
            EpubTextAlignOption.DEFAULT,
            AppPreferences.enumOrDefault(null, EpubTextAlignOption.DEFAULT)
        )
    }

    @Test
    fun epubTypographyPreferencesStayIndependentOfPdfPreferences() {
        val initial = UserPreferences()
        val updated = initial.copy(
            epubTypography = initial.epubTypography.applyPreset(EpubTypographyPreset.COMFORT)
        )
        assertEquals(PdfAppearanceTheme.ORIGINAL, updated.pdfAppearanceTheme)
        assertEquals(initial.pageTransitionStyle, updated.pageTransitionStyle)
        assertEquals(initial.readerScrollMode, updated.readerScrollMode)
        assertEquals(EpubTypographyPreset.COMFORT, updated.epubTypography.matchingPreset())
    }

    @Test
    fun tocFlattenHandlesNestedTreesFallbackAndBlankEntries() {
        val nested = listOf(
            EpubTocSourceNode(
                title = "Part I",
                href = "/OEBPS/part1.xhtml",
                children = listOf(
                    EpubTocSourceNode(title = "Chapter 1", href = "OEBPS/ch1.xhtml#start"),
                    EpubTocSourceNode(title = null, href = "OEBPS/ch2.xhtml")
                )
            ),
            EpubTocSourceNode(title = "Broken", href = "   "),
            EpubTocSourceNode(title = "Chapter 3", href = "OEBPS/ch3.xhtml")
        )

        val flattened = EpubTocNavigator.flatten(nested)
        assertEquals(4, flattened.size)
        assertEquals(listOf(0, 1, 1, 0), flattened.map { it.depth })
        assertEquals("Part I", flattened[0].title)
        assertEquals("Section 3", flattened[2].title)

        val fallback = EpubTocNavigator.flatten(
            tocNodes = emptyList(),
            readingOrderFallback = listOf(
                EpubTocSourceNode(title = "Opening", href = "text/01.xhtml"),
                EpubTocSourceNode(title = "Ending", href = "text/02.xhtml")
            )
        )
        assertEquals(2, fallback.size)
        assertEquals("Opening", fallback.first().title)
    }

    @Test
    fun tocChapterLookupAndPrevNextNavigationWorkWithFragmentsAndBoundaries() {
        val items = EpubTocNavigator.flatten(
            listOf(
                EpubTocSourceNode("Introduction", "OEBPS/intro.xhtml"),
                EpubTocSourceNode("Chapter One", "OEBPS/ch1.xhtml#top"),
                EpubTocSourceNode("Chapter Two", "OEBPS/ch2.xhtml")
            )
        )

        assertEquals("oebps/ch1.xhtml", EpubTocNavigator.normalizeHref("/OEBPS/ch1.xhtml?foo=bar#sec2"))
        assertEquals(1, EpubTocNavigator.findCurrentChapterIndex(items, "OEBPS/ch1.xhtml#sec3"))
        assertEquals("Chapter One", EpubTocNavigator.currentChapterTitle(items, "OEBPS/ch1.xhtml"))

        // Middle chapter
        assertEquals("Introduction", EpubTocNavigator.previousChapter(items, "OEBPS/ch1.xhtml")?.title)
        assertEquals("Chapter Two", EpubTocNavigator.nextChapter(items, "OEBPS/ch1.xhtml")?.title)

        // First chapter boundary
        assertNull(EpubTocNavigator.previousChapter(items, "OEBPS/intro.xhtml"))
        assertEquals("Chapter One", EpubTocNavigator.nextChapter(items, "OEBPS/intro.xhtml")?.title)

        // Last chapter boundary
        assertEquals("Chapter One", EpubTocNavigator.previousChapter(items, "OEBPS/ch2.xhtml")?.title)
        assertNull(EpubTocNavigator.nextChapter(items, "OEBPS/ch2.xhtml"))

        // Unknown / empty
        assertNull(EpubTocNavigator.findCurrentChapterIndex(items, "OEBPS/unknown.xhtml"))
        assertNotNull(EpubTocNavigator.nextChapter(items, null))
        assertNull(EpubTocNavigator.nextChapter(emptyList(), "OEBPS/ch1.xhtml"))
    }
}
