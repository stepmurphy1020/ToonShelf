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

private val Ink = Color(0xFF1A1A1A)

private val PastelLightScheme = lightColorScheme(
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF2B2530),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2B2530),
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
    inverseSurface = Color(0xFF2B2530),
    inverseOnSurface = Color(0xFFFFF8F4),
    scrim = Color(0x662B2530),
)

private val PastelDarkScheme = darkColorScheme(
    background = Color(0xFF1C1820),
    onBackground = Color(0xFFEDE6F0),
    surface = Color(0xFF27222C),
    onSurface = Color(0xFFEDE6F0),
    surfaceVariant = Color(0xFF352F3B),
    onSurfaceVariant = Color(0xFFB3A9BA),
    surfaceContainerLowest = Color(0xFF27222C),
    surfaceContainerLow = Color(0xFF27222C),
    surfaceContainer = Color(0xFF27222C),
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
    inverseSurface = Color(0xFFEDE6F0),
    inverseOnSurface = Color(0xFF1C1820),
    scrim = Color(0x99000000),
)

/** Paper & Ink: same token names, so every component reads one color scheme. All text is ink. */
private val PaperScheme = lightColorScheme(
    background = Color(0xFFF7E7C8),
    onBackground = Ink,
    surface = Color(0xFFFFFDF7),
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDD3A6),
    onSurfaceVariant = Color(0xFF5C4A33),
    surfaceContainerLowest = Color(0xFFFFFDF7),
    surfaceContainerLow = Color(0xFFFFFDF7),
    surfaceContainer = Color(0xFFFFFDF7),
    surfaceContainerHigh = Color(0xFFFFFDF7),
    surfaceContainerHighest = Color(0xFFEDD3A6),
    surfaceBright = Color(0xFFFFFDF7),
    surfaceDim = Color(0xFFEDD3A6),
    primary = Color(0xFFFF7A2F),
    onPrimary = Ink,
    primaryContainer = Color(0xFFFFD3B5),
    onPrimaryContainer = Ink,
    secondary = Color(0xFF3D8BFF),
    onSecondary = Ink,
    secondaryContainer = Color(0xFFCDE2FF),
    onSecondaryContainer = Ink,
    // Completed is blue in this theme, so the "completed" tokens point at blue too.
    tertiary = Color(0xFF3D8BFF),
    onTertiary = Ink,
    tertiaryContainer = Color(0xFFCDE2FF),
    onTertiaryContainer = Ink,
    outline = Ink,
    outlineVariant = Ink,
    error = Color(0xFFD9412B),
    onError = Ink,
    errorContainer = Color(0xFFFFC9BD),
    onErrorContainer = Ink,
    inverseSurface = Ink,
    inverseOnSurface = Color(0xFFF7E7C8),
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
    reading = Color(0xFFFF7A2F), completed = Color(0xFF3D8BFF), onHold = Color(0xFFEDD3A6),
    dropped = Ink, planToRead = Color(0xFFCDE2FF),
)

private val GreenStatus = StatusColors(
    reading = Color(0xFF3DFF7A), completed = Color(0xFFB8FFCB), onHold = Color(0xFFFFC23D),
    dropped = Color(0xFFFF6E5A), planToRead = Color(0xFF27C25A),
)

private val ScreentoneStatus = StatusColors(
    reading = Color(0xFFE63946), completed = Color(0xFF111111), onHold = Color(0xFF9A968A),
    dropped = Color(0xFF5A5A5A), planToRead = Color(0xFFC9C5B8),
)

/** Green Screen: black glass and phosphor green, like an old terminal. */
private val GreenScheme = darkColorScheme(
    background = Color(0xFF030A05), onBackground = Color(0xFF3DFF7A),
    surface = Color(0xFF06140A), onSurface = Color(0xFF3DFF7A),
    surfaceVariant = Color(0xFF0B2212), onSurfaceVariant = Color(0xFF27C25A),
    surfaceContainerLowest = Color(0xFF030A05), surfaceContainerLow = Color(0xFF04100A), surfaceContainer = Color(0xFF06140A),
    surfaceContainerHigh = Color(0xFF09190E), surfaceContainerHighest = Color(0xFF0B2212), surfaceBright = Color(0xFF0B2212), surfaceDim = Color(0xFF030A05),
    primary = Color(0xFF3DFF7A), onPrimary = Color(0xFF021006),
    primaryContainer = Color(0xFF3DFF7A), onPrimaryContainer = Color(0xFF021006),
    secondary = Color(0xFFB8FFCB), onSecondary = Color(0xFF021006),
    secondaryContainer = Color(0xFF0F3A1C), onSecondaryContainer = Color(0xFFB8FFCB),
    tertiary = Color(0xFFB8FFCB), onTertiary = Color(0xFF021006),
    tertiaryContainer = Color(0xFF0F3A1C), onTertiaryContainer = Color(0xFFB8FFCB),
    outline = Color(0xFF1F7A3A), outlineVariant = Color(0xFF134D24),
    error = Color(0xFFFF6E5A), onError = Color(0xFF021006), errorContainer = Color(0xFF3A1410), onErrorContainer = Color(0xFFFFD2CB),
    inverseSurface = Color(0xFF3DFF7A), inverseOnSurface = Color(0xFF021006), scrim = Color(0xCC000000),
)

/** Screentone: a manga page. Off-white paper, black ink, one red. */
private val ScreentoneScheme = lightColorScheme(
    background = Color(0xFFFAF8F2), onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF0EEE6), onSurfaceVariant = Color(0xFF4A4A4A),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFF0EEE6), surfaceBright = Color(0xFFFFFFFF), surfaceDim = Color(0xFFF0EEE6),
    primary = Color(0xFFE63946), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD7DA), onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF111111), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E3D8), onSecondaryContainer = Color(0xFF111111),
    tertiary = Color(0xFF111111), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE6E3D8), onTertiaryContainer = Color(0xFF111111),
    outline = Color(0xFF111111), outlineVariant = Color(0xFF111111),
    error = Color(0xFFC1121F), onError = Color(0xFFFFFFFF), errorContainer = Color(0xFFFFD7DA), onErrorContainer = Color(0xFF111111),
    inverseSurface = Color(0xFF111111), inverseOnSurface = Color(0xFFFAF8F2), scrim = Color(0x66111111),
)

private val ScannerStatus = StatusColors(
    reading = Color(0xFF17C8C2), completed = Color(0xFF34C759), onHold = Color(0xFFF4B400),
    dropped = Color(0xFFE2283A), planToRead = Color(0xFF7C6CF0),
)

/** Field Scanner: a glossy red research gadget with cream trim, white panels and a teal scan light. */
/** Field Scanner's screen (the light panel in the bezel); the red casing around it is [ScannerCasing]. */
private val ScannerScheme = lightColorScheme(
    background = Color(0xFFE9EDF1), onBackground = Color(0xFF1C2431),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1C2431),
    surfaceVariant = Color(0xFFE9EDF1), onSurfaceVariant = Color(0xFF4E5A6B),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF4F6F8), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF4F6F8), surfaceContainerHighest = Color(0xFFE9EDF1), surfaceBright = Color(0xFFFFFFFF), surfaceDim = Color(0xFFE9EDF1),
    primary = Color(0xFFE2283A), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF17C8C2), onPrimaryContainer = Color(0xFF05302F),
    secondary = Color(0xFF7C6CF0), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1E6D6), onSecondaryContainer = Color(0xFF1C2431),
    tertiary = Color(0xFF17C8C2), onTertiary = Color(0xFF05302F),
    tertiaryContainer = Color(0xFFD9F7F5), onTertiaryContainer = Color(0xFF05302F),
    outline = Color(0xFFC7D0D9), outlineVariant = Color(0xFFDDE3E9),
    error = Color(0xFFB00020), onError = Color(0xFFFFFFFF), errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    inverseSurface = Color(0xFF1C2431), inverseOnSurface = Color(0xFFF4F6F8), scrim = Color(0x991C2431),
)

/** Field Scanner's casing: the top and bottom bars sit on the red, with light text; menus are dark. */
private val ScannerCasing = ScannerScheme.copy(
    background = Color.Transparent, onBackground = Color.White,
    surface = Color.Transparent, onSurface = Color.White, onSurfaceVariant = Color(0xFFFFE3E5),
    surfaceVariant = Color(0xFF8E0F1D),
    surfaceContainer = Color(0xFF1C2431), surfaceContainerLow = Color(0xFF1C2431), surfaceContainerHigh = Color(0xFF263042),
    surfaceContainerHighest = Color(0xFF263042), surfaceContainerLowest = Color(0xFF1C2431),
    primary = Color(0xFFF1E6D6), onPrimary = Color(0xFF1C2431),
    outline = Color(0xFFF1E6D6),
)

/** What's drawn over the whole screen in a theme. */
enum class ScreenOverlay { NONE, SCANLINES, CRT, HALFTONE, GLOSS }

private val RetroStatus = StatusColors(
    reading = Color(0xFF3EF0FF), completed = Color(0xFF7CFF8A), onHold = Color(0xFFFFE14D),
    dropped = Color(0xFFFF3EA5), planToRead = Color(0xFFB79CFF),
)

/** Retro Arcade: deep purple, cyan accents, magenta hard shadows, arcade yellow. */
private val RetroScheme = darkColorScheme(
    background = Color(0xFF140B26),
    onBackground = Color(0xFFF4EEFF),
    surface = Color(0xFF22163D),
    onSurface = Color(0xFFF4EEFF),
    surfaceVariant = Color(0xFF2E1F52),
    onSurfaceVariant = Color(0xFFC3B6E6),
    surfaceContainerLowest = Color(0xFF1B1033),
    surfaceContainerLow = Color(0xFF1B1033),
    surfaceContainer = Color(0xFF22163D),
    surfaceContainerHigh = Color(0xFF2A1C49),
    surfaceContainerHighest = Color(0xFF2E1F52),
    surfaceBright = Color(0xFF2E1F52),
    surfaceDim = Color(0xFF140B26),
    primary = Color(0xFF3EF0FF),
    onPrimary = Color(0xFF0A0618),
    primaryContainer = Color(0xFF3EF0FF),
    onPrimaryContainer = Color(0xFF0A0618),
    secondary = Color(0xFFFF3EA5),
    onSecondary = Color(0xFF140B26),
    secondaryContainer = Color(0xFF4A1A4A),
    onSecondaryContainer = Color(0xFFFFD6EC),
    tertiary = Color(0xFFFFE14D),
    onTertiary = Color(0xFF140B26),
    tertiaryContainer = Color(0xFF4A4120),
    onTertiaryContainer = Color(0xFFFFF3B0),
    outline = Color(0xFF5B4E8C),
    outlineVariant = Color(0xFF3A2E63),
    error = Color(0xFFFF6B8B),
    onError = Color(0xFF140B26),
    errorContainer = Color(0xFF5C1A33),
    onErrorContainer = Color(0xFFFFD6DF),
    inverseSurface = Color(0xFFF4EEFF),
    inverseOnSurface = Color(0xFF140B26),
    scrim = Color(0xB30A0618),
)

/** A row card's fill and the metadata color that stays readable on it. */
@Immutable
data class RowFill(val container: Color, val secondaryText: Color)

enum class MainActionStyle { FAB, BOTTOM_BAR }

/**
 * Everything that differs between themes besides colors. Shared components read this, so screens
 * contain no theme ifs.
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
    val mainAction: MainActionStyle,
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
    /** The Detail progress card fill; null = surface. */
    val progressCard: Color? = null,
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

    fun style(t: ToonTheme): ToonStyle = when (t) {
        ToonTheme.PASTEL_LIGHT, ToonTheme.PASTEL_DARK -> {
            val dark = t == ToonTheme.PASTEL_DARK
            ToonStyle(
                theme = t, isDark = dark,
                outline = null, fineOutline = null, coverOutline = null,
                hardShadow = 0.dp, smallShadow = 0.dp, coverShadow = 0.dp, cardElevation = 1.dp,
                fontFamily = null,
                coverGlow = true, speechBubbles = false, rowFillByStatus = false,
                mainAction = MainActionStyle.FAB,
                cardRadius = Radii.card, thumbRadius = Radii.thumb,
                ink = if (dark) Color(0xFFEDE6F0) else Color(0xFF2B2530),
                status = PastelStatus,
                scorePillContainer = if (dark) Color(0xFF5A2E28) else Color(0xFFFDE2DD),
                // secondary on its container is too faint in Pastel Light, so the pill text is darker.
                scorePillText = if (dark) Color(0xFFF5B8B0) else Color(0xFF9C4A42),
                scoreStar = if (dark) Color(0xFFF5B8B0) else Color(0xFFE38D84),
                onStatus = { if (dark) Color(0xFFEDE6F0) else Color(0xFF2B2530) },
                rowFills = emptyMap(),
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
            mainAction = MainActionStyle.BOTTOM_BAR,
            cardRadius = 18.dp, thumbRadius = 10.dp,
            ink = Ink,
            status = PaperStatus,
            scorePillContainer = Color(0xFFFFFDF7),
            scorePillText = Ink,
            scoreStar = Color(0xFFFF7A2F),
            onStatus = { if (it == ReadStatus.DROPPED) Color(0xFFF7E7C8) else Ink },
            rowFills = mapOf(
                ReadStatus.READING to RowFill(Color(0xFFFFD3B5), Color(0xFF7A3E14)),
                ReadStatus.COMPLETED to RowFill(Color(0xFFCDE2FF), Color(0xFF244A80)),
                ReadStatus.ON_HOLD to RowFill(Color(0xFFEDD3A6), Color(0xFF6B4F22)),
            ),
            progressCard = Color(0xFFFFD3B5),
        )
        ToonTheme.RETRO -> ToonStyle(
            theme = t, isDark = true,
            outline = BorderStroke(1.5.dp, Color(0x993EF0FF)),
            fineOutline = BorderStroke(1.dp, Color(0x663EF0FF)),
            coverOutline = BorderStroke(2.dp, Color(0xFF3EF0FF)),
            hardShadow = 4.dp, smallShadow = 3.dp, coverShadow = 6.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = false, rowFillByStatus = false,
            mainAction = MainActionStyle.BOTTOM_BAR,
            cardRadius = 6.dp, thumbRadius = 4.dp,
            ink = Color(0xFFF4EEFF),
            status = RetroStatus,
            scorePillContainer = Color(0xFF2E1F52),
            scorePillText = Color(0xFFFFE14D),
            scoreStar = Color(0xFFFFE14D),
            onStatus = { Color(0xFF0A0618) },
            rowFills = emptyMap(),
            shadow = Color(0xFFFF3EA5),
            onAccent = Color(0xFF0A0618),
            buttonRadius = 4.dp,
            headingFont = RetroFonts.titles,
            labelFont = RetroFonts.labels,
            headingShadow = Shadow(Color(0xFFFF3EA5), Offset(4f, 4f), 0f),
            overlay = ScreenOverlay.SCANLINES,
        )
        ToonTheme.GREEN_SCREEN -> ToonStyle(
            theme = t, isDark = true,
            outline = BorderStroke(1.dp, Color(0x993DFF7A)),
            fineOutline = BorderStroke(1.dp, Color(0x663DFF7A)),
            coverOutline = BorderStroke(1.dp, Color(0xFF3DFF7A)),
            hardShadow = 0.dp, smallShadow = 0.dp, coverShadow = 0.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = false, rowFillByStatus = false,
            mainAction = MainActionStyle.BOTTOM_BAR,
            cardRadius = 2.dp, thumbRadius = 2.dp,
            ink = Color(0xFF3DFF7A),
            status = GreenStatus,
            scorePillContainer = Color(0xFF0B2212),
            scorePillText = Color(0xFFB8FFCB),
            scoreStar = Color(0xFFB8FFCB),
            onStatus = { Color(0xFF021006) },
            rowFills = emptyMap(),
            shadow = Color(0xFF3DFF7A),
            onAccent = Color(0xFF021006),
            buttonRadius = 2.dp,
            headingFont = TerminalFonts.titles,
            labelFont = TerminalFonts.text,
            bodyFont = TerminalFonts.text,
            headingScale = 1.3f,
            headingShadow = Shadow(Color(0xCC3DFF7A), Offset.Zero, 14f),
            overlay = ScreenOverlay.CRT,
            imageFilter = PhosphorFilter,
        )
        ToonTheme.SCREENTONE -> ToonStyle(
            theme = t, isDark = false,
            outline = BorderStroke(2.dp, Color(0xFF111111)),
            fineOutline = BorderStroke(1.5.dp, Color(0xFF111111)),
            coverOutline = BorderStroke(2.5.dp, Color(0xFF111111)),
            hardShadow = 3.dp, smallShadow = 2.dp, coverShadow = 5.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = true, rowFillByStatus = false,
            mainAction = MainActionStyle.BOTTOM_BAR,
            cardRadius = 2.dp, thumbRadius = 2.dp,
            ink = Color(0xFF111111),
            status = ScreentoneStatus,
            scorePillContainer = Color(0xFFFFFFFF),
            scorePillText = Color(0xFF111111),
            scoreStar = Color(0xFFE63946),
            onStatus = { if (it == ReadStatus.READING || it == ReadStatus.COMPLETED || it == ReadStatus.DROPPED) Color.White else Color(0xFF111111) },
            rowFills = emptyMap(),
            shadow = Color(0xFF111111),
            onAccent = Color.White,
            buttonRadius = 2.dp,
            headingFont = ScreentoneFonts.titles,
            labelFont = null,
            overlay = ScreenOverlay.HALFTONE,
        )
        ToonTheme.SCANNER -> ToonStyle(
            theme = t, isDark = false,
            outline = BorderStroke(1.dp, Color(0xFFC7D0D9)),
            fineOutline = BorderStroke(1.dp, Color(0xFFC7D0D9)),
            coverOutline = BorderStroke(3.dp, Color(0xFFFFFFFF)),
            hardShadow = 2.dp, smallShadow = 2.dp, coverShadow = 3.dp, cardElevation = 0.dp,
            fontFamily = null,
            coverGlow = false, speechBubbles = false, rowFillByStatus = false,
            mainAction = MainActionStyle.BOTTOM_BAR,
            cardRadius = 12.dp, thumbRadius = 8.dp,
            ink = Color(0xFF1C2431),
            status = ScannerStatus,
            scorePillContainer = Color(0xFFF4B400),
            scorePillText = Color(0xFF2A1E00),
            scoreStar = Color(0xFFF4B400),
            onStatus = { Color(0xFF1C2431) },
            rowFills = emptyMap(),
            shadow = Color(0x33000000),
            onAccent = Color.White,
            buttonRadius = 14.dp,
            headingFont = ScannerFonts.family,
            labelFont = ScannerFonts.family,
            headingShadow = Shadow(Color(0x40000000), Offset(0f, 2f), 0f),
            overlay = ScreenOverlay.GLOSS,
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
