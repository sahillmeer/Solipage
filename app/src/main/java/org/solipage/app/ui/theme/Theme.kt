package org.solipage.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.solipage.app.domain.AccentColor
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.InterfaceDensity
import org.solipage.app.domain.InterfaceFont
import org.solipage.app.domain.ThemeMode

@Immutable
data class SolipageExtendedColors(
    val isDark: Boolean,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val hairline: Color,
    val hairlineSubtle: Color,
    val bookmark: Color,
    val bookmarkContainer: Color,
    val glassSurface: Color,
    val glassSheenTop: Color,
    val glassSheenBottom: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassPill: Color,
    val dockShadow: Color
)

private val LightExtendedColors = SolipageExtendedColors(
    isDark = false,
    inkPrimary = PaperInkPrimary,
    inkSecondary = PaperInkSecondary,
    inkTertiary = PaperInkTertiary,
    hairline = PaperOutline,
    hairlineSubtle = PaperOutlineSubtle,
    bookmark = PaperBookmark,
    bookmarkContainer = PaperBookmarkContainer,
    glassSurface = Color(0xD6FAF8F3),
    glassSheenTop = Color(0x66FFFFFF),
    glassSheenBottom = Color(0x0DFFFFFF),
    glassBorderTop = Color(0xB8FFFFFF),
    glassBorderBottom = Color(0x1F1B1916),
    glassPill = Color(0xFFE3EAE7),
    dockShadow = Color(0x1C1B1916)
)

private val DarkExtendedColors = SolipageExtendedColors(
    isDark = true,
    inkPrimary = FolioInkPrimary,
    inkSecondary = FolioInkSecondary,
    inkTertiary = FolioInkTertiary,
    hairline = FolioOutline,
    hairlineSubtle = FolioOutlineSubtle,
    bookmark = FolioBookmark,
    bookmarkContainer = FolioBookmarkContainer,
    glassSurface = Color(0xDC211F1C),
    glassSheenTop = Color(0x1AFFFFFF),
    glassSheenBottom = Color(0x05FFFFFF),
    glassBorderTop = Color(0x2EFFFFFF),
    glassBorderBottom = Color(0x14000000),
    glassPill = Color(0xFF2B3D38),
    dockShadow = Color(0x52000000)
)

private val LightColorScheme = lightColorScheme(
    primary = PaperAccent,
    onPrimary = PaperOnAccent,
    primaryContainer = PaperAccentContainer,
    onPrimaryContainer = PaperAccent,
    secondary = PaperInkSecondary,
    onSecondary = PaperSurface,
    secondaryContainer = PaperSurfaceVariant,
    onSecondaryContainer = PaperInkPrimary,
    tertiary = PaperBookmark,
    onTertiary = PaperOnAccent,
    tertiaryContainer = PaperBookmarkContainer,
    onTertiaryContainer = PaperBookmark,
    background = PaperCanvas,
    onBackground = PaperInkPrimary,
    surface = PaperSurface,
    onSurface = PaperInkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = PaperInkSecondary,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle
)

private val DarkColorScheme = darkColorScheme(
    primary = FolioAccent,
    onPrimary = FolioOnAccent,
    primaryContainer = FolioAccentContainer,
    onPrimaryContainer = FolioAccent,
    secondary = FolioInkSecondary,
    onSecondary = FolioCanvas,
    secondaryContainer = FolioSurfaceVariant,
    onSecondaryContainer = FolioInkPrimary,
    tertiary = FolioBookmark,
    onTertiary = FolioCanvas,
    tertiaryContainer = FolioBookmarkContainer,
    onTertiaryContainer = FolioBookmark,
    background = FolioCanvas,
    onBackground = FolioInkPrimary,
    surface = FolioSurface,
    onSurface = FolioInkPrimary,
    surfaceVariant = FolioSurfaceVariant,
    onSurfaceVariant = FolioInkSecondary,
    outline = FolioOutline,
    outlineVariant = FolioOutlineSubtle
)

private val AmoledExtendedColors = DarkExtendedColors.copy(
    glassSurface = Color(0xE60B0B0B),
    glassPill = Color(0xFF1A1F1D),
    hairline = Color(0xFF2E2E2E),
    hairlineSubtle = Color(0xFF1C1C1C),
    dockShadow = Color(0x88000000)
)

private val AmoledColorScheme = DarkColorScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFF141414),
    outline = Color(0xFF2E2E2E),
    outlineVariant = Color(0xFF1C1C1C)
)

@Immutable
data class SolipageSpacing(
    val screenHorizontal: Dp,
    val topPadding: Dp,
    val sectionGap: Dp,
    val listGap: Dp,
    val itemGap: Dp,
    val gridColumnGap: Dp,
    val gridRowGap: Dp
)

private val ComfortableSpacing = SolipageSpacing(
    screenHorizontal = 20.dp,
    topPadding = 18.dp,
    sectionGap = 24.dp,
    listGap = 12.dp,
    itemGap = 10.dp,
    gridColumnGap = 14.dp,
    gridRowGap = 20.dp
)

private val CompactSpacing = SolipageSpacing(
    screenHorizontal = 14.dp,
    topPadding = 12.dp,
    sectionGap = 16.dp,
    listGap = 8.dp,
    itemGap = 7.dp,
    gridColumnGap = 10.dp,
    gridRowGap = 13.dp
)

private object NoOpHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

val LocalSolipageColors = staticCompositionLocalOf { LightExtendedColors }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalAnimationPreference = staticCompositionLocalOf { AnimationPreference.FULL }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalInterfaceDensity = staticCompositionLocalOf { InterfaceDensity.COMFORTABLE }
val LocalSolipageSpacing = staticCompositionLocalOf { ComfortableSpacing }

object SolipageTheme {
    val colors: SolipageExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSolipageColors.current

    val isReducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current

    val animationPreference: AnimationPreference
        @Composable
        @ReadOnlyComposable
        get() = LocalAnimationPreference.current

    val hapticsEnabled: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHapticsEnabled.current

    val density: InterfaceDensity
        @Composable
        @ReadOnlyComposable
        get() = LocalInterfaceDensity.current

    val spacing: SolipageSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSolipageSpacing.current
}

@Composable
fun SolipageTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: AccentColor = AccentColor.SAGE,
    interfaceFont: InterfaceFont = InterfaceFont.SYSTEM,
    animationPreference: AnimationPreference = AnimationPreference.FULL,
    hapticsEnabled: Boolean = true,
    interfaceDensity: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isAmoled = themeMode == ThemeMode.AMOLED
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val effectiveAnimPref = if (reducedMotion) AnimationPreference.OFF else animationPreference
    val effectiveReducedMotion = effectiveAnimPref == AnimationPreference.OFF

    val baseScheme = when {
        isAmoled -> AmoledColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val accentPrimary = Color(if (darkTheme) accentColor.darkPrimaryHex else accentColor.lightPrimaryHex)
    val accentContainer = Color(if (darkTheme) accentColor.darkContainerHex else accentColor.lightContainerHex)
    val onAccent = if (darkTheme) Color(0xFF0E1412) else Color(0xFFFBF9F5)

    val targetScheme = baseScheme.copy(
        primary = accentPrimary,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = accentPrimary
    )
    val targetExtended = when {
        isAmoled -> AmoledExtendedColors
        darkTheme -> DarkExtendedColors
        else -> LightExtendedColors
    }.copy(glassPill = accentContainer)

    val animDuration = when (effectiveAnimPref) {
        AnimationPreference.OFF -> 0
        AnimationPreference.SUBTLE -> 120
        AnimationPreference.FULL -> 260
    }
    val animatedScheme = targetScheme.animateScheme(animDuration)
    val typography = remember(interfaceFont, interfaceDensity) {
        buildSolipageTypography(interfaceFont, interfaceDensity)
    }

    val extended = if (effectiveReducedMotion) {
        targetExtended
    } else {
        targetExtended.copy(
            inkPrimary = animateColorAsState(targetExtended.inkPrimary, tween(animDuration), label = "inkP").value,
            inkSecondary = animateColorAsState(targetExtended.inkSecondary, tween(animDuration), label = "inkS").value,
            inkTertiary = animateColorAsState(targetExtended.inkTertiary, tween(animDuration), label = "inkT").value,
            hairline = animateColorAsState(targetExtended.hairline, tween(animDuration), label = "hair").value,
            hairlineSubtle = animateColorAsState(targetExtended.hairlineSubtle, tween(animDuration), label = "hairS").value,
            glassSurface = animateColorAsState(targetExtended.glassSurface, tween(animDuration), label = "glassS").value,
            glassPill = animateColorAsState(targetExtended.glassPill, tween(animDuration), label = "glassP").value
        )
    }

    val spacing = when (interfaceDensity) {
        InterfaceDensity.COMFORTABLE -> ComfortableSpacing
        InterfaceDensity.COMPACT -> CompactSpacing
    }
    val platformHaptics = LocalHapticFeedback.current
    val effectiveHaptics = if (hapticsEnabled) platformHaptics else NoOpHapticFeedback

    CompositionLocalProvider(
        LocalSolipageColors provides extended,
        LocalReducedMotion provides effectiveReducedMotion,
        LocalAnimationPreference provides effectiveAnimPref,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalInterfaceDensity provides interfaceDensity,
        LocalSolipageSpacing provides spacing,
        LocalHapticFeedback provides effectiveHaptics
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = typography,
            shapes = SolipageShapes,
            content = content
        )
    }
}

@Composable
private fun ColorScheme.animateScheme(durationMs: Int): ColorScheme {
    if (durationMs == 0) return this
    val spec = tween<Color>(durationMs)
    return copy(
        primary = animateColorAsState(primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(primaryContainer, spec, label = "primaryC").value,
        onPrimaryContainer = animateColorAsState(onPrimaryContainer, spec, label = "onPrimaryC").value,
        background = animateColorAsState(background, spec, label = "bg").value,
        onBackground = animateColorAsState(onBackground, spec, label = "onBg").value,
        surface = animateColorAsState(surface, spec, label = "surface").value,
        onSurface = animateColorAsState(onSurface, spec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(surfaceVariant, spec, label = "surfaceV").value,
        onSurfaceVariant = animateColorAsState(onSurfaceVariant, spec, label = "onSurfaceV").value,
        outline = animateColorAsState(outline, spec, label = "outline").value,
        outlineVariant = animateColorAsState(outlineVariant, spec, label = "outlineV").value
    )
}
