package com.splishsplash.toonshelf.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.data.ReadStatus
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

private val Ink = PaperPalette.Ink

private val PastelLightScheme = lightColorScheme(
    background = Color(0xFFFFF8F4),
    onBackground = PastelPalette.InkLight,
    surface = Color(0xFFFFFFFF),
    onSurface = PastelPalette.InkLight,
    surfaceVariant = Color(0xFFF3ECF3),
    onSurfaceVariant = Color(0xFF6B6273),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFF3ECF3),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFF3ECF3),
    primary = Color(0xFF7E6BC4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8E0FB),
    onPrimaryContainer = Color(0xFF2E2266),
    secondary = Color(0xFFE38D84),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFDE2DD),
    onSecondaryContainer = Color(0xFF6A2C25),
    tertiary = Color(0xFF4FA593),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD7F2EA),
    onTertiaryContainer = Color(0xFF16473D),
    outline = Color(0xFFE8DFEA),
    outlineVariant = Color(0xFFE8DFEA),
    error = Color(0xFFD0607A),
    errorContainer = Color(0xFFFCE1E7),
    onErrorContainer = Color(0xFF6B1D30),
    inverseSurface = PastelPalette.InkLight,
    inverseOnSurface = Color(0xFFFFF8F4),
    scrim = Color(0x662B2530),
)

private val PastelDarkScheme = darkColorScheme(
    background = Color(0xFF1C1820),
    onBackground = PastelPalette.InkDark,
    surface = PastelPalette.SurfaceDark,
    onSurface = PastelPalette.InkDark,
    surfaceVariant = Color(0xFF352F3B),
    onSurfaceVariant = Color(0xFFB3A9BA),
    surfaceContainerLowest = PastelPalette.SurfaceDark,
    surfaceContainerLow = PastelPalette.SurfaceDark,
    surfaceContainer = PastelPalette.SurfaceDark,
    surfaceContainerHigh = Color(0xFF2D2833),
    surfaceContainerHighest = Color(0xFF352F3B),
    surfaceBright = Color(0xFF352F3B),
    surfaceDim = Color(0xFF1C1820),
    primary = Color(0xFFC9BBF5),
    onPrimary = Color(0xFF2E2266),
    primaryContainer = Color(0xFF45387A),
    onPrimaryContainer = Color(0xFFE8E0FB),
    secondary = Color(0xFFF5B8B0),
    onSecondary = Color(0xFF4A1F1A),
    secondaryContainer = Color(0xFF5A2E28),
    onSecondaryContainer = Color(0xFFFDE2DD),
    tertiary = Color(0xFF8FD8C6),
    onTertiary = Color(0xFF0E3A31),
    tertiaryContainer = Color(0xFF1F4A40),
    onTertiaryContainer = Color(0xFFD7F2EA),
    outline = Color(0xFF4A4350),
    outlineVariant = Color(0xFF4A4350),
    error = Color(0xFFF0A0B2),
    errorContainer = Color(0xFF5C2333),
    onErrorContainer = Color(0xFFFCE1E7),
    inverseSurface = PastelPalette.InkDark,
    inverseOnSurface = Color(0xFF1C1820),
    scrim = Color(0x99000000),
)

/** Paper & Ink: same token names, so every component reads one color scheme. All text is ink. */
private val PaperScheme = lightColorScheme(
    background = PaperPalette.Paper,
    onBackground = Ink,
    surface = PaperPalette.Sheet,
    onSurface = Ink,
    surfaceVariant = PaperPalette.Kraft,
    onSurfaceVariant = Color(0xFF5C4A33),
    surfaceContainerLowest = PaperPalette.Sheet,
    surfaceContainerLow = PaperPalette.Sheet,
    surfaceContainer = PaperPalette.Sheet,
    surfaceContainerHigh = PaperPalette.Sheet,
    surfaceContainerHighest = PaperPalette.Kraft,
    surfaceBright = PaperPalette.Sheet,
    surfaceDim = PaperPalette.Kraft,
    primary = PaperPalette.Orange,
    onPrimary = Ink,
    primaryContainer = PaperPalette.Peach,
    onPrimaryContainer = Ink,
    secondary = PaperPalette.Blue,
    onSecondary = Ink,
    secondaryContainer = PaperPalette.Sky,
    onSecondaryContainer = Ink,
    // Completed is blue in this theme, so the "completed" tokens point at blue too.
    tertiary = PaperPalette.Blue,
    onTertiary = Ink,
    tertiaryContainer = PaperPalette.Sky,
    onTertiaryContainer = Ink,
    outline = Ink,
    outlineVariant = Ink,
    error = Color(0xFFD9412B),
    onError = Ink,
    errorContainer = Color(0xFFFFC9BD),
    onErrorContainer = Ink,
    inverseSurface = Ink,
    inverseOnSurface = PaperPalette.Paper,
    scrim = Color(0x661A1A1A),
)

@Immutable
data class StatusColors(val reading: Color, val completed: Color, val onHold: Color, val dropped: Color, val planToRead: Color) {
    fun of(s: ReadStatus) = when (s) {
        ReadStatus.READING -> reading
        ReadStatus.COMPLETED -> completed
        ReadStatus.ON_HOLD -> onHold
        ReadStatus.DROPPED -> dropped
        ReadStatus.PLAN_TO_READ -> planToRead
    }
}

private val PastelStatus = StatusColors(
    reading = Color(0xFF7E6BC4), completed = Color(0xFF4FA593), onHold = Color(0xFFE8B04B),
    dropped = Color(0xFFE07A8C), planToRead = Color(0xFF6FA8DC),
)

private val PaperStatus = StatusColors(
    reading = PaperPalette.Orange, completed = PaperPalette.Blue, onHold = PaperPalette.Kraft,
    dropped = Ink, planToRead = PaperPalette.Sky,
)

private val GreenStatus = StatusColors(
    reading = GreenPalette.Phosphor, completed = GreenPalette.Pale, onHold = Color(0xFFFFC23D),
    dropped = Color(0xFFFF6E5A), planToRead = GreenPalette.Dim,
)

private val ScreentoneStatus = StatusColors(
    reading = ScreentonePalette.Red, completed = ScreentonePalette.Ink, onHold = Color(0xFF9A968A),
    dropped = Color(0xFF5A5A5A), planToRead = Color(0xFFC9C5B8),
)

/** Green Screen: black glass and phosphor green, like an old terminal. */
private val GreenScheme = darkColorScheme(
    background = GreenPalette.Glass, onBackground = GreenPalette.Phosphor,
    surface = Color(0xFF06140A), onSurface = GreenPalette.Phosphor,
    surfaceVariant = GreenPalette.Panel, onSurfaceVariant = GreenPalette.Dim,
    surfaceContainerLowest = GreenPalette.Glass, surfaceContainerLow = Color(0xFF04100A), surfaceContainer = Color(0xFF06140A),
    surfaceContainerHigh = Color(0xFF09190E), surfaceContainerHighest = GreenPalette.Panel, surfaceBright = GreenPalette.Panel, surfaceDim = GreenPalette.Glass,
    primary = GreenPalette.Phosphor, onPrimary = GreenPalette.Black,
    primaryContainer = GreenPalette.Phosphor, onPrimaryContainer = GreenPalette.Black,
    secondary = GreenPalette.Pale, onSecondary = GreenPalette.Black,
    secondaryContainer = Color(0xFF0F3A1C), onSecondaryContainer = GreenPalette.Pale,
    tertiary = GreenPalette.Pale, onTertiary = GreenPalette.Black,
    tertiaryContainer = Color(0xFF0F3A1C), onTertiaryContainer = GreenPalette.Pale,
    outline = Color(0xFF1F7A3A), outlineVariant = Color(0xFF134D24),
    error = Color(0xFFFF6E5A), onError = GreenPalette.Black, errorContainer = Color(0xFF3A1410), onErrorContainer = Color(0xFFFFD2CB),
    inverseSurface = GreenPalette.Phosphor, inverseOnSurface = GreenPalette.Black, scrim = Color(0xCC000000),
)

/** Screentone: a manga page. Off-white paper, black ink, one red. */
private val ScreentoneScheme = lightColorScheme(
    background = Color(0xFFFAF8F2), onBackground = ScreentonePalette.Ink,
    surface = Color(0xFFFFFFFF), onSurface = ScreentonePalette.Ink,
    surfaceVariant = ScreentonePalette.Tone, onSurfaceVariant = Color(0xFF4A4A4A),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = ScreentonePalette.Tone, surfaceBright = Color(0xFFFFFFFF), surfaceDim = ScreentonePalette.Tone,
    primary = ScreentonePalette.Red, onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD7DA), onPrimaryContainer = ScreentonePalette.Ink,
    secondary = ScreentonePalette.Ink, onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E3D8), onSecondaryContainer = ScreentonePalette.Ink,
    tertiary = ScreentonePalette.Ink, onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE6E3D8), onTertiaryContainer = ScreentonePalette.Ink,
    outline = ScreentonePalette.Ink, outlineVariant = ScreentonePalette.Ink,
    error = Color(0xFFC1121F), onError = Color(0xFFFFFFFF), errorContainer = Color(0xFFFFD7DA), onErrorContainer = ScreentonePalette.Ink,
    inverseSurface = ScreentonePalette.Ink, inverseOnSurface = Color(0xFFFAF8F2), scrim = Color(0x66111111),
)

private val ScannerStatus = StatusColors(
    reading = ScannerPalette.Teal, completed = Color(0xFF34C759), onHold = ScannerPalette.Amber,
    dropped = ScannerPalette.Red, planToRead = ScannerPalette.Violet,
)

/**
 * Field Scanner: a glossy red research gadget with cream trim, white panels and a teal scan light.
 * This is its screen (the light panel in the bezel); the red casing around it is [ScannerCasing].
 */
private val ScannerScheme = lightColorScheme(
    background = ScannerPalette.Screen, onBackground = ScannerPalette.Bezel,
    surface = Color(0xFFFFFFFF), onSurface = ScannerPalette.Bezel,
    surfaceVariant = ScannerPalette.Screen, onSurfaceVariant = ScannerPalette.Slate,
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF4F6F8), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF4F6F8), surfaceContainerHighest = ScannerPalette.Screen, surfaceBright = Color(0xFFFFFFFF), surfaceDim = ScannerPalette.Screen,
    primary = ScannerPalette.Red, onPrimary = Color(0xFFFFFFFF),
    primaryContainer = ScannerPalette.Teal, onPrimaryContainer = ScannerPalette.TealInk,
    secondary = ScannerPalette.Violet, onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = ScannerPalette.Cream, onSecondaryContainer = ScannerPalette.Bezel,
    tertiary = ScannerPalette.Teal, onTertiary = ScannerPalette.TealInk,
    tertiaryContainer = Color(0xFFD9F7F5), onTertiaryContainer = ScannerPalette.TealInk,
    outline = ScannerPalette.Line, outlineVariant = Color(0xFFDDE3E9),
    error = Color(0xFFB00020), onError = Color(0xFFFFFFFF), errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    inverseSurface = ScannerPalette.Bezel, inverseOnSurface = Color(0xFFF4F6F8), scrim = Color(0x991C2431),
)

/** Field Scanner's casing: the top and bottom bars sit on the red, with light text; menus are dark. */
private val ScannerCasing = ScannerScheme.copy(
    background = Color.Transparent, onBackground = Color.White,
    surface = Color.Transparent, onSurface = Color.White, onSurfaceVariant = ScannerPalette.Blush,
    surfaceVariant = Color(0xFF8E0F1D),
    surfaceContainer = ScannerPalette.Bezel, surfaceContainerLow = ScannerPalette.Bezel, surfaceContainerHigh = Color(0xFF263042),
    surfaceContainerHighest = Color(0xFF263042), surfaceContainerLowest = ScannerPalette.Bezel,
    primary = ScannerPalette.Cream, onPrimary = ScannerPalette.Bezel,
    outline = ScannerPalette.Cream,
)

/** What's drawn over the whole screen in a theme. */
enum class ScreenOverlay { NONE, SCANLINES, CRT, HALFTONE, GLOSS }

private val RetroStatus = StatusColors(
    reading = RetroPalette.Cyan, completed = Color(0xFF7CFF8A), onHold = RetroPalette.Yellow,
    dropped = RetroPalette.Magenta, planToRead = Color(0xFFB79CFF),
)

/** Retro Arcade: deep purple, cyan accents, magenta hard shadows, arcade yellow. */
private val RetroScheme = darkColorScheme(
    background = RetroPalette.Deep,
    onBackground = RetroPalette.Text,
    surface = RetroPalette.Surface,
    onSurface = RetroPalette.Text,
    surfaceVariant = RetroPalette.Raised,
    onSurfaceVariant = Color(0xFFC3B6E6),
    surfaceContainerLowest = RetroPalette.Panel,
    surfaceContainerLow = RetroPalette.Panel,
    surfaceContainer = RetroPalette.Surface,
    surfaceContainerHigh = Color(0xFF2A1C49),
    surfaceContainerHighest = RetroPalette.Raised,
    surfaceBright = RetroPalette.Raised,
    surfaceDim = RetroPalette.Deep,
    primary = RetroPalette.Cyan,
    onPrimary = RetroPalette.Night,
    primaryContainer = RetroPalette.Cyan,
    onPrimaryContainer = RetroPalette.Night,
    secondary = RetroPalette.Magenta,
    onSecondary = RetroPalette.Deep,
    secondaryContainer = Color(0xFF4A1A4A),
    onSecondaryContainer = Color(0xFFFFD6EC),
    tertiary = RetroPalette.Yellow,
    onTertiary = RetroPalette.Deep,
    tertiaryContainer = Color(0xFF4A4120),
    onTertiaryContainer = Color(0xFFFFF3B0),
    outline = Color(0xFF5B4E8C),
    outlineVariant = Color(0xFF3A2E63),
    error = Color(0xFFFF6B8B),
    onError = RetroPalette.Deep,
    errorContainer = Color(0xFF5C1A33),
    onErrorContainer = Color(0xFFFFD6DF),
    inverseSurface = RetroPalette.Text,
    inverseOnSurface = RetroPalette.Deep,
    scrim = Color(0xB30A0618),
)

/** A row card's fill and the metadata color that stays readable on it. */
@Immutable
data class RowFill(val container: Color, val secondaryText: Color)

/**
 * Everything that differs between themes besides colors. Shared components read this, so screens
 * contain no theme ifs. Colours come from Palette.kt; pieces drawn differently per theme live in
 * ui/components/Themed.kt.
 */
@Immutable
data class ToonStyle(
    val theme: ToonTheme,
    val isDark: Boolean,
    /** null for pastel; 2.5 dp ink for Paper. */
    val outline: BorderStroke?,
    /** Thinner outline for dots and tracks. */
    val fineOutline: BorderStroke?,
    val coverOutline: BorderStroke?,
    /** Flat ink block offset straight down under cards and main buttons (0 = none). */
    val hardShadow: Dp,
    val smallShadow: Dp,
    val coverShadow: Dp,
    val cardElevation: Dp,
    val fontFamily: FontFamily?,
    val coverGlow: Boolean,
    val speechBubbles: Boolean,
    val rowFillByStatus: Boolean,
    val cardRadius: Dp,
    val thumbRadius: Dp,
    val ink: Color,
    val status: StatusColors,
    val scorePillContainer: Color,
    val scorePillText: Color,
    /** The star in the Detail page's big score. */
    val scoreStar: Color,
    /** Text color on a status badge whose fill is the status color. */
    val onStatus: (ReadStatus) -> Color,
    val rowFills: Map<ReadStatus, RowFill>,
    /** A missing cover's tile and initials colours, from the title's pastel and its hash. */
    val coverTile: (pastel: Color, hash: Int) -> Pair<Color, Color>,
    /** Hard shadow colour; null = [ink] (Paper's ink blocks, Retro's magenta). */
    val shadow: Color? = null,
    /** Text and icons on an accent fill (selected tab, +1, main button); null = [ink]. */
    val onAccent: Color? = null,
    val buttonRadius: Dp = Radii.button,
    /** Retro: titles in a pixel font with a drop shadow, labels in a second pixel font, scanlines over the screen. */
    val headingFont: FontFamily? = null,
    val labelFont: FontFamily? = null,
    val headingShadow: Shadow? = null,
    /** Body text font (Green Screen's terminal mono); null = the theme default. */
    val bodyFont: FontFamily? = null,
    /** Some display fonts run small (VT323): headings are scaled by this. */
    val headingScale: Float = 1f,
    val overlay: ScreenOverlay = ScreenOverlay.NONE,
    /** Applied to covers and card pictures (Green Screen shows them in green). */
    val imageFilter: ColorFilter? = null,
    /** Lists and pages number their entries like a log ("No. 012"). */
    val numbersEntries: Boolean = false,
    /** Library rows are one line of a directory listing instead of cards. */
    val terminalRows: Boolean = false,
    /** Degrees each Library row leans, alternating left and right (manga panels). */
    val rowTilt: Float = 0f,
) {
    val shadowColor: Color get() = shadow ?: ink
    val onAccentColor: Color get() = onAccent ?: ink

    fun rowFill(status: ReadStatus, surface: Color, secondaryText: Color): RowFill =
        if (rowFillByStatus) rowFills[status] ?: RowFill(surface, secondaryText) else RowFill(surface, secondaryText)
}

object Radii {
    val button = 16.dp
    val card = 22.dp
    val thumb = 14.dp
    val sheet = 28.dp
}

object ToonThemes {
    fun scheme(t: ToonTheme): ColorScheme = when (t) {
        ToonTheme.PASTEL_LIGHT -> PastelLightScheme
        ToonTheme.PASTEL_DARK -> PastelDarkScheme
        ToonTheme.PAPER -> PaperScheme
        ToonTheme.RETRO -> RetroScheme
        ToonTheme.GREEN_SCREEN -> GreenScheme
        ToonTheme.SCREENTONE -> ScreentoneScheme
        ToonTheme.SCANNER -> ScannerScheme
    }

    /** Field Scanner's casing colours, for the bars around the screen. */
    val scannerCasing get() = ScannerCasing

    /** Built once per theme, so the same style object is handed out on every recomposition. */
    private val styles by lazy { ToonTheme.entries.associateWith(::build) }

    fun style(t: ToonTheme): ToonStyle = styles.getValue(t)

    private fun build(t: ToonTheme): ToonStyle = when (t) {
        ToonTheme.PASTEL_LIGHT, ToonTheme.PASTEL_DARK -> {
            val dark = t == ToonTheme.PASTEL_DARK
            ToonStyle(
                theme = t, isDark = dark,
                outline = null, fineOutline = null, coverOutline = null,
                hardShadow = 0.dp, smallShadow = 0.dp, coverShadow = 0.dp, cardElevation = 1.dp,
                fontFamily = null,
                coverGlow = true, speechBubbles = false, rowFillByStatus = false,
                cardRadius = Radii.card, thumbRadius = Radii.thumb,
                ink = if (dark) PastelPalette.InkDark else PastelPalette.InkLight,
                status = PastelStatus,
                scorePillContainer = if (dark) Color(0xFF5A2E28) else Color(0xFFFDE2DD),
                // secondary on its container is too faint in Pastel Light, so the pill text is darker.
                scorePillText = if (dark) Color(0xFFF5B8B0) else Color(0xFF9C4A42),
                scoreStar = if (dark) Color(0xFFF5B8B0) else Color(0xFFE38D84),
                onStatus = { if (dark) PastelPalette.InkDark else PastelPalette.InkLight },
                rowFills = emptyMap(),
                coverTile = if (dark) { p, _ -> lerp(p, PastelPalette.SurfaceDark, 0.55f) to lerp(p, Color.White, 0.4f) }
                else { p, _ -> p to lerp(p, PastelPalette.InkLight, 0.6f) },
            )
        }
        ToonTheme.PAPER -> ToonStyle(
            theme = t, isDark = false,
            outline = BorderStroke(2.5.dp, Ink),
            fineOutline = BorderStroke(1.5.dp, Ink),
            coverOutline = BorderStroke(3.dp, Ink),
            hardShadow = 4.dp, smallShadow = 3.dp, coverShadow = 6.dp, cardElevation = 0.dp,
            fontFamily = PaperFont.family,
            coverGlow = false, speechBubbles = true, rowFillByStatus = true,
            cardRadius = 18.dp, thumbRadius = 10.dp,
            ink = Ink,
            status = PaperStatus,
            scorePillContainer = PaperPalette.Sheet,
            scorePillText = Ink,
            scoreStar = PaperPalette.Orange,
            onStatus = { if (it == ReadStatus.DROPPED) PaperPalette.Paper else Ink },
            rowFills = mapOf(
                ReadStatus.READING to RowFill(PaperPalette.Peach, Color(0xFF7A3E14)),
                ReadStatus.COMPLETED to RowFill(PaperPalette.Sky, Color(0xFF244A80)),
                ReadStatus.ON_HOLD to RowFill(PaperPalette.Kraft, Color(0xFF6B4F22)),
            ),
            coverTile = { _, hash -> PaperPalette.Tiles[hash % PaperPalette.Tiles.size] to Ink },
        )
        ToonTheme.RETRO -> ToonStyle(
            theme = t, isDark = true,
            outline = BorderStroke(1.5.dp, Color(0x993EF0FF)),
            fineOutline = BorderStroke(1.dp, Color(0x663EF0FF)),
            coverOutline = BorderStroke(2.dp, RetroPalette.Cyan),
            hardShadow = 4.dp, smallShadow = 3.dp, coverShadow = 6.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = false, rowFillByStatus = false,
            cardRadius = 6.dp, thumbRadius = 4.dp,
            ink = RetroPalette.Text,
            status = RetroStatus,
            scorePillContainer = RetroPalette.Raised,
            scorePillText = RetroPalette.Yellow,
            scoreStar = RetroPalette.Yellow,
            onStatus = { RetroPalette.Night },
            rowFills = emptyMap(),
            coverTile = { p, _ -> lerp(p, RetroPalette.Surface, 0.65f) to RetroPalette.Cyan },
            shadow = RetroPalette.Magenta,
            onAccent = RetroPalette.Night,
            buttonRadius = 4.dp,
            headingFont = RetroFonts.titles,
            labelFont = RetroFonts.labels,
            headingShadow = Shadow(RetroPalette.Magenta, Offset(4f, 4f), 0f),
            overlay = ScreenOverlay.SCANLINES,
        )
        ToonTheme.GREEN_SCREEN -> ToonStyle(
            theme = t, isDark = true,
            outline = BorderStroke(1.dp, Color(0x993DFF7A)),
            fineOutline = BorderStroke(1.dp, Color(0x663DFF7A)),
            coverOutline = BorderStroke(1.dp, GreenPalette.Phosphor),
            hardShadow = 0.dp, smallShadow = 0.dp, coverShadow = 0.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = false, rowFillByStatus = false,
            cardRadius = 2.dp, thumbRadius = 2.dp,
            ink = GreenPalette.Phosphor,
            status = GreenStatus,
            scorePillContainer = GreenPalette.Panel,
            scorePillText = GreenPalette.Pale,
            scoreStar = GreenPalette.Pale,
            onStatus = { GreenPalette.Black },
            rowFills = emptyMap(),
            coverTile = { _, _ -> GreenPalette.Panel to GreenPalette.Phosphor },
            shadow = GreenPalette.Phosphor,
            onAccent = GreenPalette.Black,
            buttonRadius = 2.dp,
            headingFont = TerminalFonts.titles,
            labelFont = TerminalFonts.text,
            bodyFont = TerminalFonts.text,
            headingScale = 1.3f,
            headingShadow = Shadow(Color(0xCC3DFF7A), Offset.Zero, 14f),
            overlay = ScreenOverlay.CRT,
            imageFilter = PhosphorFilter,
            numbersEntries = true,
            terminalRows = true,
        )
        ToonTheme.SCREENTONE -> ToonStyle(
            theme = t, isDark = false,
            outline = BorderStroke(2.dp, ScreentonePalette.Ink),
            fineOutline = BorderStroke(1.5.dp, ScreentonePalette.Ink),
            coverOutline = BorderStroke(2.5.dp, ScreentonePalette.Ink),
            hardShadow = 3.dp, smallShadow = 2.dp, coverShadow = 5.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = true, rowFillByStatus = false,
            cardRadius = 2.dp, thumbRadius = 2.dp,
            ink = ScreentonePalette.Ink,
            status = ScreentoneStatus,
            scorePillContainer = Color(0xFFFFFFFF),
            scorePillText = ScreentonePalette.Ink,
            scoreStar = ScreentonePalette.Red,
            onStatus = { if (it == ReadStatus.READING || it == ReadStatus.COMPLETED || it == ReadStatus.DROPPED) Color.White else ScreentonePalette.Ink },
            rowFills = emptyMap(),
            coverTile = { _, _ -> ScreentonePalette.Tone to ScreentonePalette.Ink },
            shadow = ScreentonePalette.Ink,
            onAccent = Color.White,
            buttonRadius = 2.dp,
            headingFont = ScreentoneFonts.titles,
            labelFont = null,
            overlay = ScreenOverlay.HALFTONE,
            rowTilt = 0.5f,
        )
        ToonTheme.SCANNER -> ToonStyle(
            theme = t, isDark = false,
            outline = BorderStroke(1.dp, ScannerPalette.Line),
            fineOutline = BorderStroke(1.dp, ScannerPalette.Line),
            coverOutline = BorderStroke(3.dp, Color(0xFFFFFFFF)),
            hardShadow = 2.dp, smallShadow = 2.dp, coverShadow = 3.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = false, rowFillByStatus = false,
            cardRadius = 12.dp, thumbRadius = 8.dp,
            ink = ScannerPalette.Bezel,
            status = ScannerStatus,
            scorePillContainer = ScannerPalette.Amber,
            scorePillText = Color(0xFF2A1E00),
            scoreStar = ScannerPalette.Amber,
            onStatus = { ScannerPalette.Bezel },
            rowFills = emptyMap(),
            coverTile = { p, _ -> lerp(p, Color.White, 0.3f) to ScannerPalette.Bezel },
            shadow = Color(0x33000000),
            onAccent = Color.White,
            buttonRadius = 14.dp,
            headingFont = ScannerFonts.family,
            labelFont = ScannerFonts.family,
            headingShadow = Shadow(Color(0x40000000), Offset(0f, 2f), 0f),
            overlay = ScreenOverlay.GLOSS,
            numbersEntries = true,
        )
    }
}

val LocalToonStyle = staticCompositionLocalOf { ToonThemes.style(ToonTheme.PASTEL_LIGHT) }

/** Status colors for the current theme. */
val LocalStatusColors = staticCompositionLocalOf { PastelStatus }

private fun shapesFor(style: ToonStyle) = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(style.thumbRadius),
    medium = RoundedCornerShape(style.buttonRadius),
    large = RoundedCornerShape(style.cardRadius),
    extraLarge = RoundedCornerShape(Radii.sheet),
)

private fun typographyFor(style: ToonStyle): Typography {
    val base = Typography()
    val family = style.fontFamily
    fun TextStyle.f(weight: FontWeight? = null): TextStyle {
        var s = if (family != null) copy(fontFamily = family) else this
        if (weight != null) s = s.copy(fontWeight = weight)
        return s
    }
    val heading = if (family != null) FontWeight.ExtraBold else FontWeight.SemiBold
    val title = if (family != null) FontWeight.Bold else FontWeight.SemiBold
    val tab = TextStyle(fontFeatureSettings = "tnum")
    // Retro: pixel titles with a magenta drop shadow, pixel labels, system body text.
    style.headingFont?.let { hf ->
        val drop = style.headingShadow
        val k = style.headingScale
        val body = style.bodyFont
        fun TextStyle.h(w: FontWeight) = copy(fontFamily = hf, fontWeight = w, shadow = drop, letterSpacing = 0.5.sp, fontSize = fontSize * k, lineHeight = lineHeight * k)
        fun TextStyle.b() = if (body != null) copy(fontFamily = body) else this
        fun TextStyle.l() = copy(fontFamily = style.labelFont ?: body ?: fontFamily, letterSpacing = 0.3.sp).merge(tab)
        return Typography(
            displayLarge = base.displayLarge.h(FontWeight.Bold), displayMedium = base.displayMedium.h(FontWeight.Bold),
            displaySmall = base.displaySmall.h(FontWeight.Bold), headlineLarge = base.headlineLarge.h(FontWeight.Bold),
            headlineMedium = base.headlineMedium.h(FontWeight.Bold), headlineSmall = base.headlineSmall.h(FontWeight.Bold),
            titleLarge = base.titleLarge.h(FontWeight.Bold),
            titleMedium = base.titleMedium.copy(fontFamily = hf, fontWeight = FontWeight.SemiBold, fontSize = base.titleMedium.fontSize * k, lineHeight = base.titleMedium.lineHeight * k),
            titleSmall = base.titleSmall.b().copy(fontWeight = FontWeight.SemiBold),
            bodyLarge = base.bodyLarge.b(), bodyMedium = base.bodyMedium.b(), bodySmall = base.bodySmall.b().merge(tab),
            labelLarge = base.labelLarge.l(), labelMedium = base.labelMedium.l(), labelSmall = base.labelSmall.l(),
        )
    }
    return Typography(
        displayLarge = base.displayLarge.f(heading),
        displayMedium = base.displayMedium.f(heading),
        displaySmall = base.displaySmall.f(heading),
        headlineLarge = base.headlineLarge.f(heading),
        headlineMedium = base.headlineMedium.f(heading),
        headlineSmall = base.headlineSmall.f(heading),
        titleLarge = base.titleLarge.f(heading),
        titleMedium = base.titleMedium.f(title),
        titleSmall = base.titleSmall.f(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.f(),
        bodyMedium = base.bodyMedium.f(),
        bodySmall = base.bodySmall.f().merge(tab),
        labelLarge = base.labelLarge.f(if (family != null) FontWeight.Bold else null).merge(tab),
        labelMedium = base.labelMedium.f(if (family != null) FontWeight.SemiBold else null).merge(tab),
        labelSmall = base.labelSmall.f(if (family != null) FontWeight.SemiBold else null).merge(tab),
    )
}

/** Faint horizontal lines every 6 px, like an old screen: a tiny tile repeated over the whole window. */
private val Scanlines: Brush by lazy {
    val tile = ImageBitmap(1, 6).also { bmp ->
        val c = androidx.compose.ui.graphics.Canvas(bmp)
        c.drawRect(0f, 4f, 1f, 6f, Paint().apply { color = Color(0x24000000) })
    }
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

/** How much of the phosphor green goes over Green Screen's covers: 25%, so their real colours still show. */
const val PHOSPHOR_STRENGTH = 0.25f

/** Green Screen's covers: the original picture blended with a phosphor-green version of it. */
private val PhosphorFilter: ColorFilter by lazy { ColorFilter.colorMatrix(ColorMatrix(phosphorMatrix(PHOSPHOR_STRENGTH))) }

/** The 4×5 colour matrix: (1 − s) × the original + s × (brightness turned to green). */
fun phosphorMatrix(s: Float): FloatArray {
    val lum = floatArrayOf(0.299f, 0.587f, 0.114f)
    val green = floatArrayOf(0.12f, 1.05f, 0.4f)
    val m = FloatArray(20)
    for (r in 0..2) {
        for (c in 0..2) m[r * 5 + c] = (if (r == c) 1 - s else 0f) + s * green[r] * lum[c]
    }
    m[18] = 1f
    return m
}

/** Green Screen: darker, tighter scanlines than Retro's. */
private val CrtLines: Brush by lazy {
    val tile = ImageBitmap(1, 4).also { bmp ->
        androidx.compose.ui.graphics.Canvas(bmp).drawRect(0f, 2f, 1f, 4f, Paint().apply { color = Color(0x40000000) })
    }
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

/** Screentone: a faint grid of ink dots, like the tone sheets on a manga page. */
private val Halftone: Brush by lazy {
    val tile = ImageBitmap(18, 18).also { bmp ->
        androidx.compose.ui.graphics.Canvas(bmp).drawCircle(Offset(9f, 9f), 2.2f, Paint().apply { color = Color(0x16000000) })
    }
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

/** Numbers everywhere use tabular figures. */
val TabularNums = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun ToonShelfTheme(theme: ToonTheme, content: @Composable () -> Unit) {
    val style = ToonThemes.style(theme)
    CompositionLocalProvider(LocalToonStyle provides style, LocalStatusColors provides style.status) {
        MaterialTheme(
            colorScheme = ToonThemes.scheme(theme),
            shapes = shapesFor(style),
            typography = typographyFor(style),
        ) {
            if (style.overlay == ScreenOverlay.NONE) content()
            else androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    when (style.overlay) {
                        ScreenOverlay.SCANLINES -> drawRect(Scanlines)
                        ScreenOverlay.HALFTONE -> drawRect(Halftone)
                        ScreenOverlay.CRT -> {
                            drawRect(CrtLines)
                            // Darker corners, like a curved tube.
                            drawRect(Brush.radialGradient(
                                0.6f to Color.Transparent, 1f to Color(0x99000000),
                                center = Offset(size.width / 2, size.height / 2), radius = maxOf(size.width, size.height) * 0.72f,
                            ))
                        }
                        // A glossy highlight along the top of the red casing.
                        ScreenOverlay.GLOSS -> drawRect(
                            Brush.verticalGradient(0f to Color(0x2EFFFFFF), 0.06f to Color(0x0AFFFFFF), 0.12f to Color.Transparent),
                        )
                        ScreenOverlay.NONE -> Unit
                    }
                }
            ) { content() }
        }
    }
}
