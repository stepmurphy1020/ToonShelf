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
