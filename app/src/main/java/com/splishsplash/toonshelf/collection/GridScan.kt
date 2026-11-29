package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardGame

/**
 * Grid scanning: one photo of cards laid out in rows and columns (or a binder page). Each line of
 * text read off the photo is placed in the cell its middle falls in, and each cell is read like a
 * single scanned card. Pure; positions are 0..1 across the guide frame.
 */
object GridScan {
    /** A line of text read off the photo, its box given as fractions of the guide frame. */
    data class Line(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val cx get() = (left + right) / 2
        val cy get() = (top + bottom) / 2
    }

    /** Layouts offered: rows by columns. */
    val LAYOUTS = listOf(2 to 2, 3 to 3, 4 to 3)

    /** The lines in each cell, row by row (cell index = row * cols + col). Lines outside the frame are dropped. */
    fun cells(lines: List<Line>, rows: Int, cols: Int): List<List<Line>> {
        val out = List(rows * cols) { ArrayList<Line>() }
        for (l in lines) {
            if (l.cx !in 0f..1f || l.cy !in 0f..1f) continue
            val r = (l.cy * rows).toInt().coerceIn(0, rows - 1)
            val c = (l.cx * cols).toInt().coerceIn(0, cols - 1)
            out[r * cols + c] += l
        }
        return out
    }

    /** A cell's lines as the single-card reader wants them: positions relative to the cell's text. */
    fun scanLines(cell: List<Line>): List<ScanLine> {
        if (cell.isEmpty()) return emptyList()
        val top = cell.minOf { it.top }
        val span = (cell.maxOf { it.bottom } - top).coerceAtLeast(1e-4f)
        return cell.sortedBy { it.top }.map { ScanLine(it.text, (it.top - top) / span, (it.bottom - it.top) / span) }
    }

    /** What each cell looks like it holds (null = nothing readable there). */
    fun guesses(lines: List<Line>, rows: Int, cols: Int, hint: CardGame?): List<ScanGuess?> =
        cells(lines, rows, cols).map { cell -> if (cell.isEmpty()) null else ScanReader.read(scanLines(cell), hint) }
}
