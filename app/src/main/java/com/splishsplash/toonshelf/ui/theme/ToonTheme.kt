package com.splishsplash.toonshelf.ui.theme

// No Android imports: theme resolution is unit-tested on the JVM.

enum class ToonTheme(val label: String) {
    PASTEL_LIGHT("Pastel Light"),
    PASTEL_DARK("Pastel Dark"),
    PAPER("Paper & Ink"),
    RETRO("Retro Arcade"),
    GREEN_SCREEN("Green Screen"),
    SCREENTONE("Screentone"),
    SCANNER("Field Scanner");

    companion object {
        fun fromName(name: String?): ToonTheme = entries.firstOrNull { it.name == name } ?: PASTEL_LIGHT
    }
}

/** What you picked in Settings. Default on first launch: Pastel, matching the phone. */
data class ThemeChoice(val picked: ToonTheme = ToonTheme.PASTEL_LIGHT, val matchSystem: Boolean = true) {
    /** PAPER if picked; else PASTEL_DARK when (matchSystem and the phone is dark) or it was picked; else PASTEL_LIGHT. */
    fun effective(systemDark: Boolean): ToonTheme = when {
        picked != ToonTheme.PASTEL_LIGHT && picked != ToonTheme.PASTEL_DARK -> picked
        matchSystem -> if (systemDark) ToonTheme.PASTEL_DARK else ToonTheme.PASTEL_LIGHT
        picked == ToonTheme.PASTEL_DARK -> ToonTheme.PASTEL_DARK
        else -> ToonTheme.PASTEL_LIGHT
    }

    /** The Match switch is greyed out while Paper & Ink is picked, because Paper has one look. */
    val matchSwitchEnabled get() = picked == ToonTheme.PASTEL_LIGHT || picked == ToonTheme.PASTEL_DARK
}
