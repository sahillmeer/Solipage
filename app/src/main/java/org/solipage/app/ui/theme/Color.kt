package org.solipage.app.ui.theme

import androidx.compose.ui.graphics.Color

// Day Paper (Light)
val PaperCanvas = Color(0xFFF6F3EC)
val PaperSurface = Color(0xFFFCFBF8)
val PaperSurfaceVariant = Color(0xFFECE7DC)
val PaperInkPrimary = Color(0xFF1B1916)
val PaperInkSecondary = Color(0xFF5C564D)
val PaperInkTertiary = Color(0xFF8A8276)
val PaperAccent = Color(0xFF2F4A44)
val PaperAccentContainer = Color(0xFFDCE5E1)
val PaperOnAccent = Color(0xFFF8F6F1)
val PaperOutline = Color(0xFFDED8CC)
val PaperOutlineSubtle = Color(0xFFE8E2D7)
val PaperBookmark = Color(0xFFA8543B)
val PaperBookmarkContainer = Color(0xFFF4E2DC)

// Evening Folio (Dark)
val FolioCanvas = Color(0xFF141311)
val FolioSurface = Color(0xFF1D1B18)
val FolioSurfaceVariant = Color(0xFF272420)
val FolioInkPrimary = Color(0xFFECE7DD)
val FolioInkSecondary = Color(0xFFA69E91)
val FolioInkTertiary = Color(0xFF756E64)
val FolioAccent = Color(0xFF8CB4A9)
val FolioAccentContainer = Color(0xFF23332F)
val FolioOnAccent = Color(0xFF111816)
val FolioOutline = Color(0xFF312D27)
val FolioOutlineSubtle = Color(0xFF26231E)
val FolioBookmark = Color(0xFFD88A72)
val FolioBookmarkContainer = Color(0xFF3A2620)

// Clothbound literary cover tones (spine + cloth + ink)
data class BookClothPalette(
    val cloth: Color,
    val spine: Color,
    val ink: Color,
    val foil: Color
)

val LiteraryClothPalettes: List<BookClothPalette> = listOf(
    BookClothPalette(Color(0xFF2F4A44), Color(0xFF223632), Color(0xFFF2ECE1), Color(0xFFCBBBA0)), // Botanical slate
    BookClothPalette(Color(0xFF6B3E35), Color(0xFF4F2D26), Color(0xFFF5ECE6), Color(0xFFD7BEAA)), // Terracotta cloth
    BookClothPalette(Color(0xFF384556), Color(0xFF27313E), Color(0xFFEFF1F3), Color(0xFFC2C9D2)), // Prussian linen
    BookClothPalette(Color(0xFF5D5742), Color(0xFF454030), Color(0xFFF4F1E8), Color(0xFFD4CCA9)), // Olive buckram
    BookClothPalette(Color(0xFF4B3D4E), Color(0xFF372C3A), Color(0xFFF2EDF3), Color(0xFFCCBECB)), // Plum vellum
    BookClothPalette(Color(0xFF7D674C), Color(0xFF5E4C36), Color(0xFFF8F3EA), Color(0xFFE2D3B8))  // Raw ochre
)
