package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.PdfCacheKey
import org.solipage.app.data.pdf.PdfColorTransformer
import org.solipage.app.data.prefs.AppPreferences

class PdfAppearanceThemeTest {

    private fun argb(a: Int = 255, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun red(c: Int): Int = (c ushr 16) and 0xFF
    private fun green(c: Int): Int = (c ushr 8) and 0xFF
    private fun blue(c: Int): Int = c and 0xFF
    private fun alpha(c: Int): Int = (c ushr 24) and 0xFF

    @Test
    fun originalModeLeavesAllPixelsIdentical() {
        val samples = intArrayOf(
            argb(r = 255, g = 255, b = 255),
            argb(r = 0, g = 0, b = 0),
            argb(r = 220, g = 40, b = 35),
            argb(r = 35, g = 90, b = 220)
        )
        val expected = samples.copyOf()
        PdfColorTransformer.transformPixelsInPlace(samples, PdfAppearanceTheme.ORIGINAL)
        assertTrue(expected.contentEquals(samples))
    }

    @Test
    fun warmPaperTransformsWhiteToCreamAndBlackToWarmInk() {
        val whiteOut = PdfColorTransformer.transformPixel(argb(r = 255, g = 255, b = 255), PdfAppearanceTheme.WARM_PAPER)
        assertEquals(244, red(whiteOut))
        assertEquals(236, green(whiteOut))
        assertEquals(218, blue(whiteOut))
        assertTrue(red(whiteOut) > green(whiteOut) && green(whiteOut) > blue(whiteOut))

        val blackOut = PdfColorTransformer.transformPixel(argb(r = 0, g = 0, b = 0), PdfAppearanceTheme.WARM_PAPER)
        assertEquals(36, red(blackOut))
        assertEquals(31, green(blackOut))
        assertEquals(25, blue(blackOut))
    }

    @Test
    fun darkReadingTransformsWhiteToCharcoalAndBlackToSoftCream() {
        val whiteOut = PdfColorTransformer.transformPixel(argb(r = 255, g = 255, b = 255), PdfAppearanceTheme.DARK_READING)
        assertEquals(28, red(whiteOut))
        assertEquals(26, green(whiteOut))
        assertEquals(23, blue(whiteOut))

        val blackOut = PdfColorTransformer.transformPixel(argb(r = 0, g = 0, b = 0), PdfAppearanceTheme.DARK_READING)
        assertEquals(233, red(blackOut))
        assertEquals(225, green(blackOut))
        assertEquals(210, blue(blackOut))
    }

    @Test
    fun saturatedColoursRemainDominantWithoutInversion() {
        val vividRed = argb(r = 224, g = 32, b = 32)
        val vividBlue = argb(r = 32, g = 96, b = 224)
        val vividGreen = argb(r = 32, g = 176, b = 64)

        for (theme in listOf(PdfAppearanceTheme.WARM_PAPER, PdfAppearanceTheme.DARK_READING)) {
            val outRed = PdfColorTransformer.transformPixel(vividRed, theme)
            assertTrue("Red lost dominance in $theme", red(outRed) > green(outRed) * 2 && red(outRed) > blue(outRed) * 2)

            val outBlue = PdfColorTransformer.transformPixel(vividBlue, theme)
            assertTrue("Blue lost dominance in $theme", blue(outBlue) > red(outBlue) * 2 && blue(outBlue) > green(outBlue))

            val outGreen = PdfColorTransformer.transformPixel(vividGreen, theme)
            assertTrue("Green lost dominance in $theme", green(outGreen) > red(outGreen) * 2 && green(outGreen) > blue(outGreen))
        }
    }

    @Test
    fun greyscaleAntiAliasingRemainsMonotonic() {
        val steps = listOf(0, 64, 128, 192, 255).map { v ->
            red(PdfColorTransformer.transformPixel(argb(r = v, g = v, b = v), PdfAppearanceTheme.DARK_READING))
        }
        // In Dark Reading, darker source ink maps monotonically brighter to lighter background
        for (i in 0 until steps.lastIndex) {
            assertTrue("Expected monotonic descending luminance: $steps", steps[i] > steps[i + 1])
        }
    }

    @Test
    fun preservesAlphaChannel() {
        val transparent = argb(a = 0, r = 255, g = 255, b = 255)
        assertEquals(transparent, PdfColorTransformer.transformPixel(transparent, PdfAppearanceTheme.DARK_READING))

        val semi = argb(a = 128, r = 0, g = 0, b = 0)
        assertEquals(128, alpha(PdfColorTransformer.transformPixel(semi, PdfAppearanceTheme.WARM_PAPER)))
    }

    @Test
    fun cacheKeySeparatesAppearanceThemes() {
        val orig = PdfCacheKey.from(pageIndex = 3, requestedWidthPx = 1080, theme = PdfAppearanceTheme.ORIGINAL)
        val warm = PdfCacheKey.from(pageIndex = 3, requestedWidthPx = 1080, theme = PdfAppearanceTheme.WARM_PAPER)
        val dark = PdfCacheKey.from(pageIndex = 3, requestedWidthPx = 1080, theme = PdfAppearanceTheme.DARK_READING)
        assertNotEquals(orig, warm)
        assertNotEquals(orig, dark)
        assertNotEquals(warm, dark)
    }

    @Test
    fun appearanceThemePreferenceDefaultsToOriginal() {
        assertEquals(
            PdfAppearanceTheme.ORIGINAL,
            AppPreferences.enumOrDefault(null, PdfAppearanceTheme.ORIGINAL)
        )
        assertEquals(
            PdfAppearanceTheme.ORIGINAL,
            AppPreferences.enumOrDefault("UNKNOWN_VALUE", PdfAppearanceTheme.ORIGINAL)
        )
        assertEquals(
            PdfAppearanceTheme.DARK_READING,
            AppPreferences.enumOrDefault("DARK_READING", PdfAppearanceTheme.ORIGINAL)
        )
        assertEquals(
            PdfAppearanceTheme.WARM_PAPER,
            AppPreferences.enumOrDefault("WARM_PAPER", PdfAppearanceTheme.ORIGINAL)
        )
    }
}
