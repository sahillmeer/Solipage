package org.solipage.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.solipage.app.domain.InterfaceDensity
import org.solipage.app.domain.InterfaceFont

val SolipageSerif = FontFamily.Serif
val SolipageSans = FontFamily.SansSerif

fun buildSolipageTypography(
    interfaceFont: InterfaceFont = InterfaceFont.SYSTEM,
    density: InterfaceDensity = InterfaceDensity.COMFORTABLE
): Typography {
    val headingFont = when (interfaceFont) {
        InterfaceFont.SYSTEM -> SolipageSerif
        InterfaceFont.SANS_SERIF -> SolipageSans
        InterfaceFont.SERIF -> SolipageSerif
    }
    val bodyFont = when (interfaceFont) {
        InterfaceFont.SYSTEM -> SolipageSans
        InterfaceFont.SANS_SERIF -> SolipageSans
        InterfaceFont.SERIF -> SolipageSerif
    }
    val scale = when (density) {
        InterfaceDensity.COMFORTABLE -> 1.0f
        InterfaceDensity.COMPACT -> 0.93f
    }
    return Typography(
        displaySmall = TextStyle(fontFamily = headingFont, fontWeight = FontWeight.Normal, fontSize = (30f * scale).sp, lineHeight = (36f * scale).sp, letterSpacing = (-0.5).sp),
        headlineLarge = TextStyle(fontFamily = headingFont, fontWeight = FontWeight.Normal, fontSize = (26f * scale).sp, lineHeight = (32f * scale).sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontFamily = headingFont, fontWeight = FontWeight.Normal, fontSize = (22f * scale).sp, lineHeight = (28f * scale).sp, letterSpacing = (-0.2).sp),
        headlineSmall = TextStyle(fontFamily = headingFont, fontWeight = FontWeight.Medium, fontSize = (18f * scale).sp, lineHeight = (24f * scale).sp, letterSpacing = 0.sp),
        titleLarge = TextStyle(fontFamily = headingFont, fontWeight = FontWeight.Medium, fontSize = (19f * scale).sp, lineHeight = (25f * scale).sp),
        titleMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = (15f * scale).sp, lineHeight = (21f * scale).sp, letterSpacing = 0.1.sp),
        titleSmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = (13f * scale).sp, lineHeight = (18f * scale).sp, letterSpacing = 0.15.sp),
        bodyLarge = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = (15f * scale).sp, lineHeight = (22f * scale).sp, letterSpacing = 0.1.sp),
        bodyMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = (13.5f * scale).sp, lineHeight = (20f * scale).sp, letterSpacing = 0.1.sp),
        bodySmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = (12f * scale).sp, lineHeight = (17f * scale).sp, letterSpacing = 0.15.sp),
        labelLarge = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = (13f * scale).sp, lineHeight = (16f * scale).sp, letterSpacing = 0.25.sp),
        labelMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = (11.5f * scale).sp, lineHeight = (14f * scale).sp, letterSpacing = 0.4.sp),
        labelSmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = (10f * scale).sp, lineHeight = (13f * scale).sp, letterSpacing = 0.6.sp)
    )
}

val SolipageTypography = buildSolipageTypography()
