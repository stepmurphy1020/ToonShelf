package com.splishsplash.toonshelf.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.splishsplash.toonshelf.online.Http
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.Section
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import com.splishsplash.toonshelf.data.formatScore
import com.splishsplash.toonshelf.ui.theme.LocalStatusColors
import com.splishsplash.toonshelf.ui.theme.LocalToonStyle
import com.splishsplash.toonshelf.ui.theme.MainActionStyle
import com.splishsplash.toonshelf.ui.theme.Radii
import com.splishsplash.toonshelf.ui.theme.RowFill
import com.splishsplash.toonshelf.ui.theme.TabularNums
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import java.io.File
import androidx.compose.foundation.combinedClickable

// ---------------------------------------------------------------------------------- depth

/**
 * A flat ink block offset straight down, no blur — Material elevation can't draw this, so it is
 * painted behind the content. 0 dp draws nothing.
 */
fun Modifier.hardShadow(shape: Shape, offset: Dp, color: Color): Modifier =
    if (offset <= 0.dp) this else drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        translate(top = offset.toPx()) { drawOutline(outline, color) }
    }

/** Outline + hard shadow from the current style; nothing for pastel themes. */
@Composable
fun Modifier.toonEdge(shape: Shape, shadow: Dp = LocalToonStyle.current.hardShadow, border: BorderStroke? = LocalToonStyle.current.outline): Modifier {
    val s = LocalToonStyle.current
    var m = hardShadow(shape, shadow, s.shadowColor)
    if (border != null) m = m.clip(shape).border(border, shape)
    return m
}

// ---------------------------------------------------------------------------------- covers

private val pastels = listOf(
    Color(0xFFE8E0FB), Color(0xFFFDE2DD), Color(0xFFD7F2EA), Color(0xFFFFF0CF),
    Color(0xFFDCEBFA), Color(0xFFF8DDEB), Color(0xFFE5F3D6), Color(0xFFEFE3D6),
)
private val paperTiles = listOf(Color(0xFFFFD3B5), Color(0xFFCDE2FF), Color(0xFFEDD3A6), Color(0xFFFFFDF7))

fun pastelFor(title: String): Color = pastels[(title.lowercase().hashCode() and 0x7fffffff) % pastels.size]

fun initialsOf(title: String): String {
    val words = title.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it.lowercase() != "the" }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

/**
 * Cover model for Coil: a local copy is a File; a web image is requested with the app's own
 * User-Agent, as the metadata sites ask.
 */
@Composable
fun coverModel(uri: String?): Any? {
    val context = LocalPlatformContext.current
    return remember(uri) {
        when {
            uri.isNullOrBlank() -> null
            uri.startsWith("/") -> File(uri)
            else -> ImageRequest.Builder(context)
                .data(uri)
                .httpHeaders(NetworkHeaders.Builder().set("User-Agent", Http.USER_AGENT).build())
                .build()
        }
    }
}

/** A 2:3 cover; with no cover (or while loading/failing) shows a tile, colored from the title, with initials. */
@Composable
fun CoverImage(
    title: String,
    coverUri: String?,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    shape: Shape = RoundedCornerShape(LocalToonStyle.current.thumbRadius),
    border: BorderStroke? = LocalToonStyle.current.outline,
    initialsSize: Int = 18,
) {
    val s = LocalToonStyle.current
    val hash = title.lowercase().hashCode() and 0x7fffffff
    val (tile, ink) = when (s.theme) {
        ToonTheme.PAPER -> paperTiles[hash % paperTiles.size] to s.ink
        ToonTheme.PASTEL_DARK -> pastelFor(title).let { lerp(it, Color(0xFF27222C), 0.55f) to lerp(it, Color.White, 0.4f) }
        ToonTheme.PASTEL_LIGHT -> pastelFor(title).let { it to lerp(it, Color(0xFF2B2530), 0.6f) }
        ToonTheme.RETRO -> pastelFor(title).let { lerp(it, Color(0xFF22163D), 0.65f) to Color(0xFF3EF0FF) }
        ToonTheme.GREEN_SCREEN -> Color(0xFF0B2212) to Color(0xFF3DFF7A)
        ToonTheme.SCREENTONE -> Color(0xFFF0EEE6) to Color(0xFF111111)
        ToonTheme.SCANNER -> pastelFor(title).let { lerp(it, Color.White, 0.3f) } to Color(0xFF1C2431)
    }
    Box(
        modifier
            .let { if (width != null) it.width(width) else it }
            .aspectRatio(2f / 3f)
            .clip(shape)
            .background(tile),
        contentAlignment = Alignment.Center,
    ) {
        Text(initialsOf(title), color = ink, fontWeight = FontWeight.Bold, fontSize = initialsSize.sp, textAlign = TextAlign.Center)
        coverModel(coverUri)?.let { model ->
            AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, colorFilter = s.imageFilter, modifier = Modifier.fillMaxSize())
        }
        // Keep the outline on top of the image.
        if (border != null) Box(Modifier.fillMaxSize().border(border, shape))
    }
}

/**
 * The big cover on the Detail page. Pastel: centered over a blurred, faded copy of itself.
 * Paper: a flat paper-dark circle behind it and a rotated type sticker on its corner.
 */
@Composable
fun DetailCover(title: String, coverUri: String?, sticker: String?, modifier: Modifier = Modifier) {
    val s = LocalToonStyle.current
    val shape = RoundedCornerShape(Radii.sheet)
    Box(modifier.fillMaxWidth().height(330.dp), contentAlignment = Alignment.Center) {
        if (s.coverGlow) {
            coverModel(coverUri)?.let {
                AsyncImage(
                    model = it, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(40.dp).alpha(0.45f),
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))))
        } else {
            Box(Modifier.size(270.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        }
        Box {
            Surface(
                shape = shape,
                shadowElevation = if (s.coverGlow) 6.dp else 0.dp,
                modifier = Modifier.hardShadow(shape, s.coverShadow, s.shadowColor),
            ) {
                CoverImage(title, coverUri, width = 200.dp, shape = shape, border = s.coverOutline, initialsSize = 44)
            }
            if (!s.coverGlow && sticker != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = s.onAccentColor,
                    border = s.outline,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp).rotate(10f)
                        .hardShadow(RoundedCornerShape(10.dp), s.smallShadow, s.shadowColor),
                ) {
                    Text(sticker, Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- pills, dots, tags

@Composable
fun ScorePill(score: Double?, modifier: Modifier = Modifier) {
    val s = LocalToonStyle.current
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = s.scorePillContainer,
        border = s.outline,
    ) {
        Text(
            if (score == null) "★ –" else "★ ${formatScore(score)}",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge.merge(TabularNums),
            color = if (score == null) MaterialTheme.colorScheme.onSurfaceVariant else s.scorePillText,
        )
    }
}

@Composable
fun StatusDot(status: ReadStatus, size: Dp = 8.dp) {
    val s = LocalToonStyle.current
    Box(
        Modifier.size(if (s.fineOutline != null) size + 2.dp else size).clip(CircleShape)
            .background(LocalStatusColors.current.of(status))
            .let { m -> s.fineOutline?.let { m.border(it, CircleShape) } ?: m }
    )
}

/** Status badge: pastel = tinted pill with a dot; Paper = the status color filled, outlined in ink. */
@Composable
fun StatusBadge(status: ReadStatus, modifier: Modifier = Modifier, label: String = status.label) {
    val s = LocalToonStyle.current
    val c = LocalStatusColors.current.of(status)
    val fill = if (s.outline != null) c else c.copy(alpha = if (s.isDark) 0.22f else 0.14f)
    Surface(modifier = modifier, shape = CircleShape, color = fill, border = s.outline) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (s.outline == null) { StatusDot(status); Spacer(Modifier.width(6.dp)) }
            Text(
                label, style = MaterialTheme.typography.labelMedium,
                color = if (s.outline != null) s.onStatus(status) else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = color, border = LocalToonStyle.current.fineOutline, modifier = modifier) {
        Text(
            text, Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Thin round progress bar on the surfaceVariant track. */
@Composable
fun ProgressTrack(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp) {
    val s = LocalToonStyle.current
    val h = if (s.fineOutline != null) height + 3.dp else height
    Box(
        modifier
            .fillMaxWidth()
            .height(h)
            .clip(CircleShape)
            .background(if (s.outline != null) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
            .let { m -> s.fineOutline?.let { m.border(it, CircleShape) } ?: m }
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(h).clip(CircleShape).background(color))
    }
}

// ---------------------------------------------------------------------------------- surfaces

/** A card: pastel = white at 1 dp soft elevation; Paper = ink outline + flat 4 dp shadow. */
@Composable
fun ToonCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(LocalToonStyle.current.cardRadius),
    /** With a long-press too (for picking cards), the tap and long-press both go through this. */
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val s = LocalToonStyle.current
    val m = modifier.hardShadow(shape, s.hardShadow, s.shadowColor)
    if (onClick != null && onLongClick != null) Surface(
        modifier = m.clip(shape).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = shape, color = color, border = s.outline, shadowElevation = s.cardElevation,
    ) { Column(content = content) }
    else if (onClick != null) Surface(onClick = onClick, modifier = m, shape = shape, color = color, border = s.outline, shadowElevation = s.cardElevation) {
        Column(content = content)
    } else Surface(modifier = m, shape = shape, color = color, border = s.outline, shadowElevation = s.cardElevation) {
        Column(content = content)
    }
}

/** A Library row card, filled with the status's soft color in Paper & Ink. */
@Composable
fun RowCard(
    status: ReadStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (RowFill) -> Unit,
) {
    val fill = LocalToonStyle.current.rowFill(status, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurfaceVariant)
    ToonCard(modifier, onClick = onClick, color = fill.container) { content(fill) }
}

/** ACCENT is the "Continue reading" button: primary in pastel, blue in Paper & Ink. */
enum class ButtonKind { PRIMARY, ACCENT, TONAL, OUTLINED }

/**
 * The main button. Pastel: Material filled / tonal / outlined at 16 dp radius. Paper: orange or
 * white fill, ink outline, ink text and a flat shadow (4 dp main, 3 dp small).
 */
@Composable
fun ToonButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    enabled: Boolean = true,
    small: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(s.buttonRadius)
    val paper = s.outline != null
    val (container, text) = when (kind) {
        ButtonKind.PRIMARY -> cs.primary to cs.onPrimary
        ButtonKind.ACCENT -> (if (paper) cs.secondary to cs.onSecondary else cs.primary to cs.onPrimary)
        ButtonKind.TONAL -> cs.secondaryContainer to cs.onSecondaryContainer
        ButtonKind.OUTLINED -> (if (paper) cs.surface else Color.Transparent) to (if (paper) s.ink else cs.primary)
    }
    val border = s.outline ?: if (kind == ButtonKind.OUTLINED) BorderStroke(1.dp, cs.outline.let { if (s.isDark) it else lerp(it, cs.primary, 0.35f) }) else null
    val main = kind == ButtonKind.PRIMARY || kind == ButtonKind.ACCENT
    val shadow = if (!enabled) 0.dp else if (small || !main) s.smallShadow else s.hardShadow
    Button(
        onClick = onClick,
        modifier = modifier.hardShadow(shape, shadow, s.shadowColor),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container, contentColor = text,
            disabledContainerColor = if (paper) cs.surfaceVariant else cs.onSurface.copy(alpha = 0.12f),
            disabledContentColor = cs.onSurface.copy(alpha = if (paper) 0.55f else 0.38f),
        ),
        border = border,
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        contentPadding = contentPadding,
        content = content,
    )
}

/** A filter chip; Paper adds the ink outline. */
@Composable
fun ToonChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leading,
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = if (s.outline != null) cs.surface else cs.surfaceVariant,
            selectedContainerColor = cs.primaryContainer,
            labelColor = cs.onSurface,
            selectedLabelColor = cs.onPrimaryContainer,
        ),
        border = s.outline ?: if (selected) null else BorderStroke(0.dp, Color.Transparent),
    )
}

/** Speech-bubble shape: rounded body with a small pointed tail at the bottom left. */
class BubbleShape(private val radius: Dp = 18.dp, private val tail: Dp = 12.dp, private val tailX: Dp = 28.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        val t = with(density) { tail.toPx() }
        val x = with(density) { tailX.toPx() }
        val bodyH = size.height - t
        val path = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, bodyH, CornerRadius(r, r)))
            moveTo(x, bodyH - 1f)
            lineTo(x + t * 0.2f, size.height)
            lineTo(x + t * 1.3f, bodyH - 1f)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * A white speech bubble with an ink outline (Paper & Ink); in pastel themes it falls back to
 * [fallback]. Used for the Library duplicates banner and the Detail score.
 */
@Composable
fun SpeechBubble(
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val s = LocalToonStyle.current
    if (!s.speechBubbles) { fallback(); return }
    val shape = BubbleShape()
    Surface(
        modifier = modifier.hardShadow(shape, s.smallShadow, s.shadowColor),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = s.outline,
    ) {
        Box(Modifier.padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp + 12.dp), content = content)
    }
}

/** A rounded info banner with optional actions, shown above the library list. */
@Composable
fun Banner(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    progress: Float? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    secondLabel: String? = null,
    onSecond: () -> Unit = {},
) {
    val s = LocalToonStyle.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.fillMaxWidth().hardShadow(shape, s.smallShadow, s.shadowColor),
        shape = shape, color = container, contentColor = content, border = s.outline,
    ) {
        BannerBody(text, progress, actionLabel, onAction, secondLabel, onSecond)
    }
}

@Composable
private fun BannerBody(text: String, progress: Float?, actionLabel: String?, onAction: () -> Unit, secondLabel: String?, onSecond: () -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium.merge(TabularNums), modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            secondLabel?.let { TextButton(onClick = onSecond) { Text(it) } }
            actionLabel?.let { TextButton(onClick = onAction) { Text(it, fontWeight = FontWeight.Bold, color = LocalToonStyle.current.let { s -> if (s.outline != null) s.ink else androidx.compose.material3.LocalContentColor.current }) } }
        }
        progress?.let {
            ProgressTrack(it, MaterialTheme.colorScheme.primary, Modifier.padding(end = 10.dp, bottom = 8.dp), height = 4.dp)
        }
    }
}

/** A banner drawn as a speech bubble in Paper & Ink (the Library duplicates banner). */
@Composable
fun BubbleBanner(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    SpeechBubble(
        Modifier.fillMaxWidth(),
        fallback = { Banner(text, container = container, content = content, actionLabel = actionLabel, onAction = onAction) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.merge(TabularNums))
            TextButton(onClick = onAction) { Text(actionLabel, fontWeight = FontWeight.Bold, color = LocalToonStyle.current.ink) }
        }
    }
}

// ---------------------------------------------------------------------------------- fields

/** Pill-shaped search field (outlined in ink in Paper & Ink). */
@Composable
fun SearchPill(query: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val fill = if (s.outline != null) cs.surface else cs.surfaceVariant
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().toonEdge(CircleShape, shadow = s.smallShadow),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Clear, "Clear") } },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

// ---------------------------------------------------------------------------------- main action

/**
 * Library's main action: the same extended "Add" FAB in every theme. Paper & Ink gives it the ink
 * outline and a flat shadow instead of Material elevation.
 */
@Composable
fun AddFab(onClick: () -> Unit, visible: Boolean = true, label: String = "Add") {
    if (!visible) return
    val s = LocalToonStyle.current
    val shape = RoundedCornerShape(s.buttonRadius + 4.dp)
    val paper = s.outline != null
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Default.Add, null) },
        text = { Text(label) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = shape,
        elevation = if (paper) FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp) else FloatingActionButtonDefaults.elevation(),
        modifier = Modifier.hardShadow(shape, s.hardShadow, s.shadowColor).let { m -> s.outline?.let { m.border(it, shape) } ?: m },
    )
}

/** Space the list leaves at the bottom so the last row clears the Add button. */
@Composable
fun mainActionBottomPadding(): Dp = 96.dp

/** Read / Watch, side by side under the top bar, each with its count. */
@Composable
fun SectionTabs(selected: Section, counts: Map<Section, Int>, onSelect: (Section) -> Unit, modifier: Modifier = Modifier) =
    ShelfTabs(
        labels = Section.entries.map { "${it.label}  ${counts[it] ?: 0}" },
        selected = selected.ordinal,
        onSelect = { onSelect(Section.entries[it]) },
        modifier = modifier,
    )

/** Equal-width tabs in one rounded track (Read · Watch · Friends). */
@Composable
fun ShelfTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalToonStyle.current
    val cs = MaterialTheme.colorScheme
    val outer = RoundedCornerShape(s.buttonRadius + 2.dp)
    Row(
        modifier.fillMaxWidth().hardShadow(outer, s.smallShadow, s.shadowColor).clip(outer)
            .background(if (s.outline != null) cs.surface else cs.surfaceVariant)
            .let { m -> s.outline?.let { m.border(it, outer) } ?: m }
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val on = index == selected
            val inner = RoundedCornerShape((s.buttonRadius - 2.dp).coerceAtLeast(0.dp))
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f).height(40.dp),
                shape = inner,
                color = if (on) (if (s.outline != null) cs.primary else cs.surface) else Color.Transparent,
                contentColor = if (on) (if (s.outline != null) s.onAccentColor else cs.primary) else cs.onSurfaceVariant,
                border = if (on) s.fineOutline else null,
                shadowElevation = if (on && s.outline == null) 1.dp else 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        label, maxLines = 1,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/** A "tune" (sliders) icon for the filter button; the core icon set has none. */
val FilterIcon: ImageVector by lazy {
    ImageVector.Builder("Filter", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            // three rails
            moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 8f); lineTo(3f, 8f); close()
            moveTo(3f, 11f); lineTo(21f, 11f); lineTo(21f, 13f); lineTo(3f, 13f); close()
            moveTo(3f, 16f); lineTo(21f, 16f); lineTo(21f, 18f); lineTo(3f, 18f); close()
        }
        path(fill = SolidColor(Color.Black)) {
            // knobs
            moveTo(14f, 4f); lineTo(18f, 4f); lineTo(18f, 10f); lineTo(14f, 10f); close()
            moveTo(6f, 9f); lineTo(10f, 9f); lineTo(10f, 15f); lineTo(6f, 15f); close()
            moveTo(12f, 14f); lineTo(16f, 14f); lineTo(16f, 20f); lineTo(12f, 20f); close()
        }
    }.build()
}
