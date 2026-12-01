package com.splishsplash.toonshelf.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.RetroPalette
import com.splishsplash.toonshelf.ui.theme.ScannerPalette
import com.splishsplash.toonshelf.ui.theme.ScreentonePalette
import com.splishsplash.toonshelf.ui.theme.TabularNums
import com.splishsplash.toonshelf.ui.theme.ToonTheme

/*
 * The info pages' building blocks, each drawn in its theme's era:
 * Green Screen as a terminal program, Retro Arcade as an arcade game, Screentone as a manga page,
 * Field Scanner as a research gadget, and the rest as clean cards. Screens call these and never
 * check the theme themselves; colours come from ui/theme/Palette.kt.
 */

private val RetroYellow = RetroPalette.Yellow
private val RetroMagenta = RetroPalette.Magenta
private val RetroCyan = RetroPalette.Cyan
private val Ink = ScreentonePalette.Ink

@Composable
private fun theme() = LocalToonStyle.current.theme

/** A blinking cursor ("_" or "█"), for Green Screen. */
@Composable
fun BlinkingCursor(char: String = "_") {
    val t = rememberInfiniteTransition(label = "cursor")
    val a by t.animateFloat(1f, 0f, infiniteRepeatable(tween(1100, easing = StepBasedEasing), RepeatMode.Restart), label = "blink")
    Text(char, Modifier.alpha(if (a > 0.5f) 1f else 0f))
}

private val StepBasedEasing = androidx.compose.animation.core.Easing { if (it < 0.5f) 0f else 1f }

/** A panel: a terminal frame, an arcade window, a manga panel (slightly tilted), or a card. */
@Composable
fun ThemedPanel(modifier: Modifier = Modifier, tilt: Float = 0f, content: @Composable ColumnScope.() -> Unit) {
    // Full width always, however little is in it (side-by-side panels get their share from weight()).
    @Suppress("NAME_SHADOWING") val modifier = modifier.fillMaxWidth()
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val inner = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
    when (s.theme) {
        ToonTheme.GREEN_SCREEN -> Column(modifier.border(1.dp, cs.onSurface.copy(alpha = 0.55f)).then(inner), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        ToonTheme.RETRO -> Column(
            modifier.hardShadow(RoundedCornerShape(4.dp), 4.dp, RetroMagenta).clip(RoundedCornerShape(4.dp))
                .background(RetroPalette.Panel).border(2.dp, RetroCyan.copy(alpha = 0.5f), RoundedCornerShape(4.dp)).then(inner),
            verticalArrangement = Arrangement.spacedBy(6.dp), content = content,
        )
        ToonTheme.SCREENTONE -> Column(
            modifier.rotate(tilt).hardShadow(RoundedCornerShape(2.dp), 3.dp, Ink).background(Color.White).border(2.5.dp, Ink, RoundedCornerShape(2.dp)).then(inner),
            verticalArrangement = Arrangement.spacedBy(6.dp), content = content,
        )
        else -> ToonCard(modifier) { Column(inner, verticalArrangement = Arrangement.spacedBy(6.dp), content = content) }
    }
}

/** A panel heading: "> TITLE" on a terminal, yellow capitals in the arcade, a speech bubble on a manga page. */
@Composable
fun ThemedHeading(title: String, note: String? = null) {
    val cs = MaterialTheme.colorScheme
    when (theme()) {
        ToonTheme.GREEN_SCREEN -> Row(
            Modifier.fillMaxWidth().drawBehind {
                drawLine(cs.onSurface.copy(alpha = 0.45f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }.padding(bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("> ${title.uppercase()}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            note?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) }
        }
        ToonTheme.RETRO -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = RetroYellow)
            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
        }
        ToonTheme.SCREENTONE -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, Modifier.background(Color.White, RoundedCornerShape(14.dp)).border(2.dp, Ink, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = LocalToonStyle.current.headingFont),
            )
            Spacer(Modifier.weight(1f))
            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
        }
        else -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
        }
    }
}

/**
 * A labelled bar. Terminal: typed out as [######....]. Arcade: ten power-up segments. Manga: a
 * halftone-dot fill in an ink frame. Otherwise a rounded track.
 */
@Composable
fun ThemedBar(label: String, fraction: Float, color: Color, value: String) {
    val f = fraction.coerceIn(0f, 1f)
    val n = Math.round(f * 10)
    val cs = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelSmall
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (theme() == ToonTheme.GREEN_SCREEN || theme() == ToonTheme.RETRO) label.uppercase() else label, Modifier.width(62.dp), style = labelStyle, color = cs.onSurfaceVariant, maxLines = 1)
        Box(Modifier.weight(1f)) {
            when (theme()) {
                ToonTheme.GREEN_SCREEN -> Text("[" + "#".repeat(n) + ".".repeat(10 - n) + "]", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                ToonTheme.RETRO -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(10) { i -> Box(Modifier.weight(1f).height(9.dp).background(if (i < n) color else RetroCyan.copy(alpha = 0.14f))) }
                }
                ToonTheme.SCREENTONE -> Box(Modifier.fillMaxWidth().height(10.dp).border(1.5.dp, Ink).background(Color.White)) {
                    Canvas(Modifier.fillMaxWidth(f).fillMaxHeight()) {
                        val step = 4.dp.toPx()
                        var y = step / 2
                        while (y < size.height) { var x = step / 2; while (x < size.width) { drawCircle(Ink, 1.1.dp.toPx(), Offset(x, y)); x += step }; y += step }
                        drawLine(Ink, Offset(size.width, 0f), Offset(size.width, size.height), 2.dp.toPx())
                    }
                }
                else -> ProgressTrack(f, color, height = 7.dp)
            }
        }
        Text(value, style = MaterialTheme.typography.labelMedium.merge(TabularNums), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** A tag. Terminal: [TEXT]. Arcade: a square badge with a magenta shadow. Otherwise a pill. */
@Composable
fun ThemedPill(text: String, color: Color, onColor: Color = Color.White, onClick: (() -> Unit)? = null) {
    val m = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    when (theme()) {
        ToonTheme.GREEN_SCREEN -> Text("[${text.uppercase()}]", m, style = MaterialTheme.typography.labelLarge)
        ToonTheme.RETRO -> Text(
            text.uppercase(), m.hardShadow(RoundedCornerShape(2.dp), 2.dp, RetroMagenta).background(color, RoundedCornerShape(2.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, color = onColor,
        )
        ToonTheme.SCREENTONE -> Text(
            text, m.background(color, RoundedCornerShape(2.dp)).border(1.5.dp, Ink, RoundedCornerShape(2.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, color = onColor, fontWeight = FontWeight.Bold,
        )
        else -> Text(text, m.background(color, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = onColor, fontWeight = FontWeight.SemiBold)
    }
}

/** A small labelled value box (Chapter / Score / Owned / Market). The arcade calls them LV, HI-SCORE, 1UP and COINS. */
@Composable
fun ThemedBox(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val t = theme()
    val shown = when (t) {
        ToonTheme.RETRO -> mapOf("Chapter" to "LV", "Episode" to "LV", "Score" to "HI-SCORE", "Owned" to "1UP", "Market" to "COINS")[label] ?: label.uppercase()
        ToonTheme.GREEN_SCREEN -> label.uppercase()
        else -> label
    }
    ThemedPanel(modifier) {
        Text(shown, style = MaterialTheme.typography.labelSmall, color = if (t == ToonTheme.RETRO) RetroMagenta else cs.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.merge(TabularNums), fontWeight = FontWeight.Bold, color = if (t == ToonTheme.RETRO) RetroYellow else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Running text (a review, a value summary). Terminal: "LABEL:" and a blinking block. Arcade: an RPG
 * dialogue box with a blinking ▼. Manga: a speech bubble with a tail.
 */
@Composable
fun ThemedText(label: String, text: String, muted: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val color = if (muted) cs.onSurfaceVariant else cs.onSurface
    when (theme()) {
        ToonTheme.GREEN_SCREEN -> Row(Modifier.fillMaxWidth().border(1.dp, cs.onSurface.copy(alpha = 0.55f)).padding(10.dp)) {
            Text("${label.uppercase()}: $text", Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = color)
            BlinkingCursor("█")
        }
        ToonTheme.RETRO -> Box(
            Modifier.fillMaxWidth().background(RetroPalette.Night, RoundedCornerShape(4.dp)).border(2.dp, RetroCyan, RoundedCornerShape(4.dp))
                .padding(3.dp).border(1.dp, RetroCyan.copy(alpha = 0.6f), RoundedCornerShape(2.dp)).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 14.dp),
        ) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
            Box(Modifier.align(Alignment.BottomEnd).padding(top = 2.dp)) { BlinkingCursor("▼") }
        }
        ToonTheme.SCREENTONE -> Column {
            Box(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp)).border(2.5.dp, Ink, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
            }
            Canvas(Modifier.padding(start = 28.dp).width(22.dp).height(14.dp)) {
                val p = Path().apply { moveTo(0f, -3f); lineTo(size.width * 0.25f, size.height); lineTo(size.width, -3f); close() }
                drawPath(p, Color.White)
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * 0.25f, size.height); lineTo(size.width, 0f) }, Ink, style = Stroke(2.5.dp.toPx()))
            }
        }
        else -> ThemedPanel {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
        }
    }
}

/** An action button. Terminal: "F6 +1 CHAPTER". Arcade: "▶ +1 CHAPTER" in yellow for the main one. */
@Composable
fun ThemedAction(label: String, main: Boolean, key: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    when (theme()) {
        ToonTheme.GREEN_SCREEN -> Text(
            "F$key ${label.uppercase()}",
            modifier.clickable(enabled = enabled, onClick = onClick).background(if (main) cs.onSurface else Color.Transparent)
                .border(1.dp, cs.onSurface.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge, color = if (main) cs.background else cs.onSurface, maxLines = 1,
        )
        ToonTheme.RETRO -> Surface(
            onClick = onClick, enabled = enabled, shape = RoundedCornerShape(4.dp),
            color = if (main) RetroYellow else RetroPalette.Panel, contentColor = if (main) RetroPalette.Deep else RetroPalette.Text,
            modifier = modifier.hardShadow(RoundedCornerShape(4.dp), 3.dp, RetroMagenta).border(2.dp, if (main) RetroYellow else RetroCyan.copy(alpha = 0.5f), RoundedCornerShape(4.dp)),
        ) { Text((if (main) "▶ " else "") + label.uppercase(), Modifier.padding(horizontal = 8.dp, vertical = 10.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        else -> ToonButton(onClick = onClick, enabled = enabled, kind = if (main) ButtonKind.PRIMARY else ButtonKind.OUTLINED, small = true, modifier = modifier) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Screentone's red stamp on a cover's corner (a score, or how many you own); nothing in other themes. */
@Composable
fun ThemedStamp(text: String, modifier: Modifier = Modifier) {
    if (theme() != ToonTheme.SCREENTONE) return
    Box(
        modifier.rotate(12f).hardShadow(CircleShape, 2.dp, Ink).clip(CircleShape).background(ScreentonePalette.Red).border(2.5.dp, Ink, CircleShape).padding(horizontal = 9.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontFamily = LocalToonStyle.current.headingFont, fontSize = 13.sp)) }
}

/** A page's big title. Terminal: typed after a "> " prompt, with a blinking cursor. */
@Composable
fun ThemedTitle(text: String, overflow: TextOverflow = TextOverflow.Clip) {
    val terminal = theme() == ToonTheme.GREEN_SCREEN
    Row(verticalAlignment = Alignment.Bottom) {
        Text((if (terminal) "> " else "") + text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.headlineSmall, maxLines = 4, overflow = overflow)
        if (terminal) BlinkingCursor()
    }
}

/** One "label  value" line in a key-info panel. Terminal: the label in capitals. */
@Composable
fun ThemedKeyLine(label: String, value: String, labelWidth: Dp = 82.dp, modifier: Modifier = Modifier) {
    Row(modifier) {
        Text(if (theme() == ToonTheme.GREEN_SCREEN) label.uppercase() else label, Modifier.width(labelWidth), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

/** The "+" in the top bar: a filled circle so it reads as the main action. Field Scanner: a glowing teal lens with a cream ring. */
@Composable
fun ThemedAddButton(onClick: () -> Unit, label: String) {
    val st = LocalToonStyle.current
    if (st.theme == ToonTheme.SCANNER) {
        Surface(
            onClick = onClick, shape = CircleShape, color = Color.Transparent, contentColor = ScannerPalette.TealInk,
            modifier = Modifier.padding(horizontal = 4.dp).size(42.dp)
                .shadow(10.dp, CircleShape, ambientColor = ScannerPalette.Teal, spotColor = ScannerPalette.Teal)
                .border(3.dp, ScannerPalette.Cream, CircleShape),
        ) {
            Box(Modifier.fillMaxSize().padding(3.dp).clip(CircleShape).background(ScannerPalette.Lens), contentAlignment = Alignment.Center) {
                Icon(ShelfIcons.Plus, contentDescription = label)
            }
        }
        return
    }
    val outlined = st.outline != null
    Surface(
        onClick = onClick, shape = CircleShape,
        color = if (outlined) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (outlined) st.onAccentColor else MaterialTheme.colorScheme.onPrimaryContainer,
        border = st.outline,
        modifier = Modifier.padding(horizontal = 4.dp).size(40.dp).hardShadow(CircleShape, st.smallShadow, st.shadowColor),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(ShelfIcons.Plus, contentDescription = label) }
    }
}

/** The entry number ("No. 012"), shown by themes whose style has numbersEntries (Field Scanner, Green Screen). */
fun entryNumber(n: Int): String = "No. " + n.toString().padStart(3, '0')
