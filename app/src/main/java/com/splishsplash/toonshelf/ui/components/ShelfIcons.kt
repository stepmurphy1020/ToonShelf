package com.splishsplash.toonshelf.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * ToonShelf's own icons, drawn on a 24-unit grid with 2-unit round strokes. Each has an outline
 * version and a "selected" one whose shapes are softly filled. Icon() tints them, so one colour is enough.
 */
object ShelfIcons {
    /** Shapes that get the soft fill when selected, then strokes drawn on top. */
    private fun icon(name: String, filled: Boolean, fills: List<String>, strokes: List<String>, solid: List<String> = emptyList()): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (filled) fills.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.Black), fillAlpha = 0.28f) }
            solid.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.Black)) }
            strokes.forEach {
                addPath(
                    addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    // An open book.
    private val bookPages = listOf(
        "M12 6.5C10 5 7 4.6 3.5 5V18.6C7 18.1 10 18.6 12 20Z",
        "M12 6.5C14 5 17 4.6 20.5 5V18.6C17 18.1 14 18.6 12 20Z",
    )
    private fun book(filled: Boolean) = icon("Read", filled, bookPages, bookPages + "M12 6.5V20")
    val Read = book(false)
    val ReadSelected = book(true)

    // A screen with a play button.
    private const val SCREEN = "M5 6.5H19A2 2 0 0 1 21 8.5V17.5A2 2 0 0 1 19 19.5H5A2 2 0 0 1 3 17.5V8.5A2 2 0 0 1 5 6.5Z"
    private fun screen(filled: Boolean) = icon(
        "Watch", filled, listOf(SCREEN), listOf(SCREEN, "M9 2.8L12 5.8L15 2.8"), solid = listOf("M10.2 10.2L15 13L10.2 15.8Z"),
    )
    val Watch = screen(false)
    val WatchSelected = screen(true)

    // Two cards, one tucked behind the other, with an emblem on the front one.
    private const val FRONT = "M6 7H13A2 2 0 0 1 15 9V19A2 2 0 0 1 13 21H6A2 2 0 0 1 4 19V9A2 2 0 0 1 6 7Z"
    private fun cards(filled: Boolean) = icon(
        "Collection", filled, listOf(FRONT),
        listOf(FRONT, "M8.5 4.2L9 3.7A2 2 0 0 1 10.7 3H17A2 2 0 0 1 19 5V15A2 2 0 0 1 17.8 16.8", "M7.5 14A2 2 0 1 0 11.5 14A2 2 0 1 0 7.5 14Z"),
    )
    val Collection = cards(false)
    val CollectionSelected = cards(true)

    // Two people.
    private val heads = listOf("M6 8A3 3 0 1 0 12 8A3 3 0 1 0 6 8Z", "M14.2 8.6A2.4 2.4 0 1 0 19 8.6A2.4 2.4 0 1 0 14.2 8.6Z")
    private fun people(filled: Boolean) = icon(
        "Friends", filled, heads, heads + listOf("M3 19.5C3 16.3 5.7 14 9 14S15 16.3 15 19.5", "M16.4 14C19 14 21 15.9 21 18.6"),
    )
    val Friends = people(false)
    val FriendsSelected = people(true)

    // One person in a circle.
    private const val RING = "M3 12A9 9 0 1 0 21 12A9 9 0 1 0 3 12Z"
    private fun person(filled: Boolean) = icon(
        "Profile", filled, listOf(RING), listOf(RING, "M9 10A3 3 0 1 0 15 10A3 3 0 1 0 9 10Z", "M6.4 18.4C7.6 16.4 9.6 15.3 12 15.3S16.4 16.4 17.6 18.4"),
    )
    val Profile = person(false)

    // Sparkles: recommendations.
    val Sparkle = icon(
        "Sparkle", false, emptyList(),
        listOf("M11 3L12.8 8.7L18.5 10.5L12.8 12.3L11 18L9.2 12.3L3.5 10.5L9.2 8.7Z", "M18.5 15V21", "M15.5 18H21.5"),
    )

    // An eye: show a hidden key or password; crossed out: hide it again.
    private val eye = listOf("M2.5 12C4.6 7.8 8 5.5 12 5.5S19.4 7.8 21.5 12C19.4 16.2 16 18.5 12 18.5S4.6 16.2 2.5 12Z", "M12 9A3 3 0 1 1 12 15A3 3 0 1 1 12 9Z")
    val Show = icon("Show", false, emptyList(), eye)
    val Hide = icon("Hide", false, emptyList(), eye + "M4 4L20 20")
    val ProfileSelected = person(true)

    // Quick actions.
    val Scan = icon(
        "Scan", false, emptyList(),
        listOf(
            "M4 8.5A2 2 0 0 1 6 6.5H8L9.5 4.5H14.5L16 6.5H18A2 2 0 0 1 20 8.5V17A2 2 0 0 1 18 19H6A2 2 0 0 1 4 17Z",
            "M8.8 12.6A3.2 3.2 0 1 0 15.2 12.6A3.2 3.2 0 1 0 8.8 12.6Z",
        ),
    )
    val Trade = icon("Trade", false, emptyList(), listOf("M4 8H18", "M14.5 4.5L18 8L14.5 11.5", "M20 16H6", "M9.5 12.5L6 16L9.5 19.5"))
    val Trend = icon("Trend", false, emptyList(), listOf("M3.5 17L9 11.5L12.5 15L20 7.5", "M15 7.5H20V12.5"))
    val Import = icon("Import", false, emptyList(), listOf("M12 4V14", "M8 10.5L12 14.5L16 10.5", "M4.5 15.5V18A2 2 0 0 0 6.5 20H17.5A2 2 0 0 0 19.5 18V15.5"))
    val Binder = icon(
        "Binder", false, emptyList(),
        listOf("M6 3.5H18A1.5 1.5 0 0 1 19.5 5V19A1.5 1.5 0 0 1 18 20.5H6A1.5 1.5 0 0 1 4.5 19V5A1.5 1.5 0 0 1 6 3.5Z", "M8.5 3.5V20.5", "M12 8H16.5", "M12 11.5H16.5"),
    )
    val Heart = icon(
        "Wishlist", false, emptyList(),
        listOf("M12 19.5S4 14.8 4 9.3A4 4 0 0 1 12 7.5A4 4 0 0 1 20 9.3C20 14.8 12 19.5 12 19.5Z"),
    )
    val Sets = icon("Sets", false, emptyList(), listOf("M4 6.5H20", "M4 12H20", "M4 17.5H13", "M17 17.5H20"))
    /** A grid of entries, for the Pokédex. */
    val Grid = icon(
        "Grid", false, emptyList(),
        listOf(
            "M5 4H9A1 1 0 0 1 10 5V9A1 1 0 0 1 9 10H5A1 1 0 0 1 4 9V5A1 1 0 0 1 5 4Z", "M15 4H19A1 1 0 0 1 20 5V9A1 1 0 0 1 19 10H15A1 1 0 0 1 14 9V5A1 1 0 0 1 15 4Z",
            "M5 14H9A1 1 0 0 1 10 15V19A1 1 0 0 1 9 20H5A1 1 0 0 1 4 19V15A1 1 0 0 1 5 14Z", "M17 14V20", "M14 17H20",
        ),
    )
    val Star = icon("Star", false, emptyList(), listOf("M12 3.5L14.6 8.9L20.5 9.7L16.2 13.8L17.3 19.6L12 16.8L6.7 19.6L7.8 13.8L3.5 9.7L9.4 8.9Z"))
    val Flame = icon("Flame", false, emptyList(), listOf("M12 21C8.1 21 5.5 18.4 5.5 14.9C5.5 10.6 9.2 8.6 9.6 3.5C12.6 5.6 13.4 8.3 13.1 10.3C14.3 9.6 15 8.4 15.2 7C17.4 8.9 18.5 11.6 18.5 14.6C18.5 18.4 15.9 21 12 21Z"))
    val Bolt = icon("Bolt", false, emptyList(), listOf("M13.5 3L5.5 13.5H11.5L10.5 21L18.5 10.5H12.5Z"))
    val Trophy = icon("Trophy", false, emptyList(), listOf("M7.5 4H16.5V9.5A4.5 4.5 0 0 1 7.5 9.5Z", "M7.5 6H4.5A3 3 0 0 0 7.8 10.5", "M16.5 6H19.5A3 3 0 0 1 16.2 10.5", "M12 14V17.5", "M8.5 20.5H15.5", "M9.5 17.5H14.5V20.5H9.5Z"))
    val Gem = icon("Gem", false, emptyList(), listOf("M7 4.5H17L20.5 9.5L12 20L3.5 9.5Z", "M3.5 9.5H20.5", "M9.5 4.5L8 9.5L12 20L16 9.5L14.5 4.5"))
    val Plus = icon("Add", false, emptyList(), listOf("M12 5V19", "M5 12H19"))
}
