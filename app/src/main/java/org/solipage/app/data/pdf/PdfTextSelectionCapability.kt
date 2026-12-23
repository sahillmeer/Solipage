package org.solipage.app.data.pdf

import android.os.Build
import android.os.ext.SdkExtensions

/**
 * Runtime PDF highlighting capability determined without adding external PDF dependencies.
 *
 * Verified against Android SDK 36 `data/api-versions.xml`:
 * - API 35+: `android.graphics.pdf.PdfRenderer.Page` exposes `selectContent` and `getTextContents`.
 * - API 31–34 with S SDK Extension >= 13: `android.graphics.pdf.PdfRendererPreV.Page` exposes
 *   the backported `selectContent` and `getTextContents` APIs via the `framework-pdf` Mainline module.
 * - API 26–30 (or API 31–34 with S extension < 13): manual region/box highlighting only.
 */
enum class PdfHighlightCapability {
    NATIVE_PDF_RENDERER,
    NATIVE_PDF_RENDERER_PRE_V,
    REGION_ONLY;

    val supportsNativeTextSelection: Boolean
        get() = this != REGION_ONLY
}

object PdfSelectionCapabilities {
    const val API_VANILLA_ICE_CREAM = 35
    const val API_S = 31
    const val REQUIRED_S_EXTENSION_VERSION = 13

    /**
     * Pure testable resolver independent of static `Build.VERSION`.
     */
    fun resolveMode(sdkInt: Int, sExtensionVersion: Int): PdfHighlightCapability {
        return when {
            sdkInt >= API_VANILLA_ICE_CREAM -> PdfHighlightCapability.NATIVE_PDF_RENDERER
            sdkInt >= API_S && sExtensionVersion >= REQUIRED_S_EXTENSION_VERSION ->
                PdfHighlightCapability.NATIVE_PDF_RENDERER_PRE_V
            else -> PdfHighlightCapability.REGION_ONLY
        }
    }

    /**
     * Safe runtime capability detection on Android devices.
     */
    fun detect(): PdfHighlightCapability {
        val sdkInt = Build.VERSION.SDK_INT
        val extVersion = if (sdkInt >= Build.VERSION_CODES.S && sdkInt < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            runCatching { SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) }.getOrDefault(0)
        } else {
            0
        }
        return resolveMode(sdkInt = sdkInt, sExtensionVersion = extVersion)
    }
}
