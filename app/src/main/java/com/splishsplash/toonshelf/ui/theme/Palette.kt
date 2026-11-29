package com.splishsplash.toonshelf.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/*
 * Each theme's named colours, defined once. The colour schemes and styles in Theme.kt and the
 * theme-specific drawing in ui/components all read these, so a colour is never typed out twice.
 */

/** Pastel Light / Dark. */
object PastelPalette {
    val InkLight = Color(0xFF2B2530)
    val InkDark = Color(0xFFEDE6F0)
    val SurfaceDark = Color(0xFF27222C)
}

/** Paper & Ink. */
object PaperPalette {
    val Ink = Color(0xFF1A1A1A)
    val Paper = Color(0xFFF7E7C8)
    val Sheet = Color(0xFFFFFDF7)
    val Kraft = Color(0xFFEDD3A6)
    val Orange = Color(0xFFFF7A2F)
    val Peach = Color(0xFFFFD3B5)
    val Blue = Color(0xFF3D8BFF)
    val Sky = Color(0xFFCDE2FF)
    /** Tiles behind a missing cover's initials. */
    val Tiles = listOf(Peach, Sky, Kraft, Sheet)
}

/** Retro Arcade. */
object RetroPalette {
    val Cyan = Color(0xFF3EF0FF)
    val Magenta = Color(0xFFFF3EA5)
    val Yellow = Color(0xFFFFE14D)
    val Night = Color(0xFF0A0618)
    val Deep = Color(0xFF140B26)
    val Panel = Color(0xFF1B1033)
    val Surface = Color(0xFF22163D)
    val Raised = Color(0xFF2E1F52)
    val Text = Color(0xFFF4EEFF)
}

/** Green Screen. */
object GreenPalette {
    val Phosphor = Color(0xFF3DFF7A)
    val Pale = Color(0xFFB8FFCB)
    val Dim = Color(0xFF27C25A)
    val Black = Color(0xFF021006)
    val Glass = Color(0xFF030A05)
    val Panel = Color(0xFF0B2212)
}

/** Screentone. */
object ScreentonePalette {
    val Ink = Color(0xFF111111)
    val Red = Color(0xFFE63946)
    val Tone = Color(0xFFF0EEE6)
}

/** Field Scanner: the red casing, its cream trim and dark bezel, and the teal scan light. */
object ScannerPalette {
    val Red = Color(0xFFE2283A)
    val Cream = Color(0xFFF1E6D6)
    val CreamShade = Color(0xFFCDBFA9)
    val Bezel = Color(0xFF1C2431)
    val Slate = Color(0xFF4E5A6B)
    val Screen = Color(0xFFE9EDF1)
    val Line = Color(0xFFC7D0D9)
    val Teal = Color(0xFF17C8C2)
    val TealInk = Color(0xFF05302F)
    val Amber = Color(0xFFF4B400)
    val Violet = Color(0xFF7C6CF0)
    val Led = Color(0xFF5BFF6E)
    /** Text on the red casing that isn't pure white. */
    val Blush = Color(0xFFFFE3E5)
    /** The glossy red casing. */
    val Casing = Brush.verticalGradient(listOf(Color(0xFFE0303E), Color(0xFFC41E2D), Color(0xFFA3141F)))
    /** The glowing teal lens (the casing's lens, and the "+" button). */
    val Lens = Brush.radialGradient(listOf(Color(0xFF9BFFF9), Teal, Color(0xFF0B6E6A)))
}
