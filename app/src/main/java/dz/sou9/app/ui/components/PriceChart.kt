package dz.sou9.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dz.sou9.app.data.model.PricePoint
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.util.formatDzd
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH).withZone(ZoneOffset.UTC)

/**
 * Best-price-per-day line. Touch or drag to read a day's value; the dashed line marks the
 * lowest price over the period.
 */
@Composable
fun PriceChart(points: List<PricePoint>, modifier: Modifier = Modifier) {
    if (points.size < 2) {
        Text("Pas encore assez d'historique.", style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft, modifier = modifier)
        return
    }
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val lo = points.minOf { it.minPrice }
    val hi = points.maxOf { it.minPrice }
    val shown = points[selected ?: points.lastIndex]

    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(formatDzd(shown.minPrice), style = MaterialTheme.typography.headlineMedium)
                Text(dayFmt.format(Instant.ofEpochMilli(shown.dayEpochMillis)), style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft)
            }
            Column {
                Text("min ${formatDzd(lo)}", style = MaterialTheme.typography.labelMedium, color = Sou9Colors.Drop)
                Text("max ${formatDzd(hi)}", style = MaterialTheme.typography.labelMedium, color = Sou9Colors.Rise)
            }
        }
        Box(Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp)) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(138.dp)
                    .pointerInput(points) {
                        fun pick(x: Float) { selected = ((x / size.width) * points.lastIndex).toInt().coerceIn(0, points.lastIndex) }
                        detectTapGestures { pick(it.x) }
                    }
                    .pointerInput(points) {
                        detectDragGestures(onDragEnd = { selected = null }) { change, _ ->
                            selected = ((change.position.x / size.width) * points.lastIndex).toInt().coerceIn(0, points.lastIndex)
                        }
                    }
            ) {
                val span = (hi - lo).coerceAtLeast(1).toFloat()
                val padY = 10f
                fun x(i: Int) = i * size.width / points.lastIndex
                fun y(v: Long) = padY + (1 - (v - lo) / span) * (size.height - 2 * padY)

                val line = Path().apply {
                    points.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(p.minPrice)) else lineTo(x(i), y(p.minPrice)) }
                }
                val fill = Path().apply {
                    addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(Sou9Colors.Tomato.copy(alpha = 0.28f), Sou9Colors.Tomato.copy(alpha = 0f))))
                drawLine(Sou9Colors.Drop, Offset(0f, y(lo)), Offset(size.width, y(lo)), strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                drawPath(line, Sou9Colors.Ink, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

                val si = selected ?: points.lastIndex
                val c = Offset(x(si), y(points[si].minPrice))
                if (selected != null) drawLine(Sou9Colors.Ink.copy(alpha = 0.3f), Offset(c.x, 0f), Offset(c.x, size.height), strokeWidth = 2f)
                drawCircle(Sou9Colors.Tomato, radius = 11f, center = c)
                drawCircle(Sou9Colors.Cream, radius = 5f, center = c)
            }
        }
    }
}
