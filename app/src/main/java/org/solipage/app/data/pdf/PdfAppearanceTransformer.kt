package org.solipage.app.data.pdf

import android.graphics.Bitmap
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Selectable PDF reading appearance modes.
 *
 * Default is [ORIGINAL]. Non-original modes apply a luminance/chroma-aware
 * pixel transformation rather than naive full-image colour inversion.
 */
enum class PdfAppearanceTheme(
    val label: String,
    val description: String,
    val pageBackgroundHex: Long
) {
    ORIGINAL(
        label = "Original",
        description = "Exact PDF colours with no transformation",
        pageBackgroundHex = 0xFFFFFFFF
    ),
    WARM_PAPER(
        label = "Warm paper",
        description = "Soft cream paper with warm dark ink; preserves saturated colours",
        pageBackgroundHex = 0xFFF4ECDA
    ),
    DARK_READING(
        label = "Dark reading",
        description = "Charcoal sheet with soft cream text; preserves saturated colours",
        pageBackgroundHex = 0xFF1C1A17
    )
}

/**
 * Pure-Kotlin luminance/chroma-aware colour transformation engine.
 *
 * Design goals:
 * - Targets neutral light backgrounds and neutral dark ink smoothly (preserving anti-aliasing).
 * - Preserves saturated colours (diagrams, highlights, links, photographs) via a smoothstep
 *   neutrality weight derived from pixel chroma (`max(R,G,B) - min(R,G,B)`).
 * - Never performs blind full-image RGB inversion.
 * - Uses integer/row-buffer processing so peak temporary memory is only `width * 4` bytes.
 */
object PdfColorTransformer {

    // Warm paper endpoints (neutral ramp: ink -> archival cream)
    private const val WARM_INK_R = 36f
    private const val WARM_INK_G = 31f
    private const val WARM_INK_B = 25f
    private const val WARM_BG_R = 244f
    private const val WARM_BG_G = 236f
    private const val WARM_BG_B = 218f

    // Dark reading endpoints (neutral ramp: soft cream text -> warm charcoal background)
    private const val DARK_INK_R = 233f
    private const val DARK_INK_G = 225f
    private const val DARK_INK_B = 210f
    private const val DARK_BG_R = 28f
    private const val DARK_BG_G = 26f
    private const val DARK_BG_B = 23f

    // Chroma smoothstep thresholds in [0..1]:
    // Below 0.08 -> fully neutral (anti-aliased text, greyscale rules, white paper)
    // Above 0.28 -> saturated colour preserved
    private const val CHROMA_NEUTRAL_END = 0.08f
    private const val CHROMA_COLOR_START = 0.28f
    private const val CHROMA_SPAN = CHROMA_COLOR_START - CHROMA_NEUTRAL_END

    fun transformPixel(argb: Int, theme: PdfAppearanceTheme): Int {
        if (theme == PdfAppearanceTheme.ORIGINAL) return argb

        val a = (argb ushr 24) and 0xFF
        if (a == 0) return argb

        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF

        val rf = r.toFloat()
        val gf = g.toFloat()
        val bf = b.toFloat()

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val chroma = (maxC - minC) / 255f

        val t = ((chroma - CHROMA_NEUTRAL_END) / CHROMA_SPAN).coerceIn(0f, 1f)
        // Smoothstep: 1.0 for neutral greys/paper/ink, 0.0 for saturated colours
        val neutralWeight = 1f - (t * t * (3f - 2f * t))

        val lum = ((0.299f * rf) + (0.587f * gf) + (0.114f * bf)) / 255f

        val outR: Float
        val outG: Float
        val outB: Float

        when (theme) {
            PdfAppearanceTheme.ORIGINAL -> {
                return argb
            }
            PdfAppearanceTheme.WARM_PAPER -> {
                // Neutral pixels map smoothly from espresso ink -> warm cream sheet
                val nR = WARM_INK_R + (WARM_BG_R - WARM_INK_R) * lum
                val nG = WARM_INK_G + (WARM_BG_G - WARM_INK_G) * lum
                val nB = WARM_INK_B + (WARM_BG_B - WARM_INK_B) * lum

                // Coloured pixels retain hue/saturation with only gentle paper harmony tint
                val cR = rf * 0.99f
                val cG = gf * 0.97f
                val cB = bf * 0.93f

                outR = cR + (nR - cR) * neutralWeight
                outG = cG + (nG - cG) * neutralWeight
                outB = cB + (nB - cB) * neutralWeight
            }
            PdfAppearanceTheme.DARK_READING -> {
                // Slight gamma curve keeps mid-grey borders & scanned backgrounds legible
                val curved = lum * (0.85f + 0.15f * lum)
                val nR = DARK_INK_R + (DARK_BG_R - DARK_INK_R) * curved
                val nG = DARK_INK_G + (DARK_BG_G - DARK_INK_G) * curved
                val nB = DARK_INK_B + (DARK_BG_B - DARK_INK_B) * curved

                // Preserve hue/saturation on coloured diagrams & photos while gently softening glare
                val dimFactor = 0.88f
                val cR = rf * dimFactor
                val cG = gf * dimFactor
                val cB = bf * dimFactor

                outR = cR + (nR - cR) * neutralWeight
                outG = cG + (nG - cG) * neutralWeight
                outB = cB + (nB - cB) * neutralWeight
            }
        }

        val ir = outR.roundToInt().coerceIn(0, 255)
        val ig = outG.roundToInt().coerceIn(0, 255)
        val ib = outB.roundToInt().coerceIn(0, 255)
        return (a shl 24) or (ir shl 16) or (ig shl 8) or ib
    }

    /**
     * Transforms an array of ARGB pixels in place (JVM-testable).
     */
    fun transformPixelsInPlace(pixels: IntArray, theme: PdfAppearanceTheme) {
        if (theme == PdfAppearanceTheme.ORIGINAL) return
        for (i in pixels.indices) {
            pixels[i] = transformPixel(pixels[i], theme)
        }
    }

    /**
     * Transforms an Android [Bitmap] into a new [Bitmap] for [theme] using a compact
     * single-row scanline buffer (avoids allocating a full-frame `IntArray`).
     * Supports cooperative coroutine cancellation every 32 rows.
     */
    suspend fun transformBitmap(
        source: Bitmap,
        theme: PdfAppearanceTheme
    ): Bitmap {
        if (theme == PdfAppearanceTheme.ORIGINAL) return source

        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val rowBuffer = IntArray(width)

        for (y in 0 until height) {
            if ((y and 31) == 0) {
                coroutineContext.ensureActive()
            }
            source.getPixels(rowBuffer, 0, width, 0, y, width, 1)
            transformPixelsInPlace(rowBuffer, theme)
            output.setPixels(rowBuffer, 0, width, 0, y, width, 1)
        }
        return output
    }
}
