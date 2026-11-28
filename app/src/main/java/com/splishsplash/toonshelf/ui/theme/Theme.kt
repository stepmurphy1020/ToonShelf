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
) {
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
    }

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
    }
}

val LocalToonStyle = staticCompositionLocalOf { ToonThemes.style(ToonTheme.PASTEL_LIGHT) }

/** Status colors for the current theme. */
val LocalStatusColors = staticCompositionLocalOf { PastelStatus }

private fun shapesFor(style: ToonStyle) = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(style.thumbRadius),
    medium = RoundedCornerShape(Radii.button),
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
            content = content,
        )
    }
}
