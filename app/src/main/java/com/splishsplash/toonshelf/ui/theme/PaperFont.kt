package com.splishsplash.toonshelf.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.splishsplash.toonshelf.R

/**
 * Paper & Ink's font: Bricolage Grotesque (SIL OFL 1.1, license in docs/BricolageGrotesque-OFL.txt),
 * bundled as one variable font; weights 400–800 come from its wght axis. Pastel themes stay on
 * the system default.
 */
object PaperFont {
    private fun weight(w: Int) = Font(
        R.font.bricolage_grotesque,
        weight = FontWeight(w),
        variationSettings = FontVariation.Settings(FontVariation.weight(w)),
    )

    val family: FontFamily = FontFamily(weight(400), weight(500), weight(600), weight(700), weight(800))
}

/**
 * Retro Arcade's fonts (SIL OFL 1.1, licenses in docs/): Pixelify Sans for titles (a variable font,
 * weights 400–700) and Silkscreen for labels. Body text stays on the system font so lists stay readable.
 */
object RetroFonts {
    private fun pixel(w: Int) = Font(
        R.font.pixelify_sans,
        weight = FontWeight(w),
        variationSettings = FontVariation.Settings(FontVariation.weight(w)),
    )

    val titles: FontFamily = FontFamily(pixel(400), pixel(500), pixel(600), pixel(700))
    val labels: FontFamily = FontFamily(Font(R.font.silkscreen, FontWeight.Normal))
}

/** Green Screen: VT323 (an old terminal's type) for titles, Share Tech Mono for everything else. SIL OFL 1.1. */
object TerminalFonts {
    val titles: FontFamily = FontFamily(Font(R.font.vt323, FontWeight.Normal))
    val text: FontFamily = FontFamily(Font(R.font.share_tech_mono, FontWeight.Normal))
}

/** Screentone: Dela Gothic One for titles (cut down to Latin letters to keep the app small). SIL OFL 1.1. */
object ScreentoneFonts {
    val titles: FontFamily = FontFamily(Font(R.font.dela_gothic_one, FontWeight.Normal))
}

/** Field Scanner: Rubik, a rounded sans (variable, cut down to Latin). SIL OFL 1.1. */
object ScannerFonts {
    private fun w(n: Int) = Font(R.font.rubik, weight = FontWeight(n), variationSettings = FontVariation.Settings(FontVariation.weight(n)))
    val family: FontFamily = FontFamily(w(400), w(500), w(600), w(700))
}
