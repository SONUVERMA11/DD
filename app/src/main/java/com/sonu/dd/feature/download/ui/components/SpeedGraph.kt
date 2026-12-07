package com.sonu.dd.feature.download.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sonu.dd.core.ui.theme.DDThemeColors

/**
 * Lightweight line graph of the last [slots] seconds of total download speed.
 * One Canvas, one smoothed path, a gradient fill underneath: cheap enough to redraw every second.
 */
@Composable
fun SpeedGraph(
    history: List<Long>,
    modifier: Modifier = Modifier,
    color: Color = DDThemeColors.current.accent,
    slots: Int = 60,
) {
    val grid = DDThemeColors.current.separator
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // faint horizontal guide lines
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }
        val data = history.takeLast(slots)
        if (data.size < 2) {
            drawLine(color.copy(alpha = 0.5f), Offset(0f, h - 2f), Offset(w, h - 2f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            return@Canvas
        }
        val max = (data.max()).coerceAtLeast(1L).toFloat()
        val stepX = w / (slots - 1).coerceAtLeast(1)
        val startIndex = slots - data.size
        val pts = data.mapIndexed { i, v ->
            Offset((startIndex + i) * stepX, h - (v / max) * (h * 0.86f) - 3f)
        }

        val line = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]
                val p1 = pts[i]
                val mx = (p0.x + p1.x) / 2f
                cubicTo(mx, p0.y, mx, p1.y, p1.x, p1.y)
            }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(pts.last().x, h)
            lineTo(pts.first().x, h)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.02f)), startY = 0f, endY = h))
        drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        val last = pts.last()
        drawCircle(color.copy(alpha = 0.25f), 7.dp.toPx(), last)
        drawCircle(color, 3.5.dp.toPx(), last)
    }
}
