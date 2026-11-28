package com.splishsplash.toonshelf.ui.collection

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.splishsplash.toonshelf.data.formatMoney
import com.splishsplash.toonshelf.ui.theme.TabularNums
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("MMM d", Locale.US)

/**
 * A price over time: one 2 dp line with a soft fill, the latest point marked, high and low on the
 * left and the first and last dates underneath. [points] are (day since 1970, price), oldest first.
 */
@Composable
fun PriceChart(points: List<Pair<Long, Double>>, modifier: Modifier = Modifier, height: Dp = 120.dp, emptyText: String = "The price history fills in day by day as prices update.") {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (points.size < 2) {
        Text(emptyText, modifier, style = MaterialTheme.typography.bodySmall, color = muted)
        return
    }
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val hi = points.maxOf { it.second }
    val lo = points.minOf { it.second }
    val span = (hi - lo).takeIf { it > 0 } ?: (hi.coerceAtLeast(1.0) * 0.1)
    val first = points.first().first
    val days = (points.last().first - first).coerceAtLeast(1)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("High ${formatMoney(hi)}", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = muted)
            Text("Low ${formatMoney(lo)}", style = MaterialTheme.typography.labelSmall.merge(TabularNums), color = muted)
        }
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val pad = 6.dp.toPx()
            fun x(day: Long) = pad + (size.width - 2 * pad) * ((day - first).toFloat() / days)
            fun y(v: Double) = pad + (size.height - 2 * pad) * (1f - ((v - lo) / span).toFloat())
            // Faint guides at the high and the low.
            listOf(hi, lo).forEach { v -> drawLine(grid, Offset(0f, y(v)), Offset(size.width, y(v)), strokeWidth = 1.dp.toPx()) }
            val path = Path().apply {
                points.forEachIndexed { i, (d, v) -> if (i == 0) moveTo(x(d), y(v)) else lineTo(x(d), y(v)) }
            }
            val area = Path().apply {
                addPath(path)
                lineTo(x(points.last().first), size.height)
                lineTo(x(first), size.height)
                close()
            }
            drawPath(area, line.copy(alpha = 0.14f))
            drawPath(path, line, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val (ld, lv) = points.last()
            drawCircle(line, radius = 4.dp.toPx(), center = Offset(x(ld), y(lv)))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(LocalDate.ofEpochDay(first).format(dayFormat), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = muted)
            Text(LocalDate.ofEpochDay(points.last().first).format(dayFormat), style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
}
