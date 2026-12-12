package com.kelsuita.starswish.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.StatsBalancePoint
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Shared daily balance line used by the stats page and the wish detail page. */
@Composable
fun TrendChart(
    points: List<StatsBalancePoint>,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
) {
    val accent = progressAccent()
    val grid = MiuixTheme.colorScheme.dividerLine
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description },
    ) {
        if (points.isEmpty()) return@Canvas
        val values = points.map { it.total.toDouble() }
        var low = values.min()
        var high = values.max()
        if (high - low < 1.0) {
            low -= 1.0
            high += 1.0
        }
        val pad = (high - low) * 0.08
        low -= pad
        high += pad

        fun x(index: Int): Float =
            if (points.size == 1) size.width / 2f else size.width * index / (points.size - 1).toFloat()

        fun y(value: Double): Float =
            (size.height * (1.0 - (value - low) / (high - low))).toFloat()

        repeat(3) { line ->
            val y = size.height * (line + 1) / 4f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }

        val path = Path()
        points.forEachIndexed { index, point ->
            val px = x(index)
            val py = y(point.total.toDouble())
            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        val lastX = x(points.lastIndex)
        val lastY = y(points.last().total.toDouble())
        if (points.size > 1) {
            val fill = Path().apply {
                addPath(path)
                lineTo(lastX, size.height)
                lineTo(x(0), size.height)
                close()
            }
            drawPath(
                fill,
                Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    startY = 0f,
                    endY = size.height,
                ),
            )
        }
        drawPath(
            path,
            accent,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawCircle(accent, radius = 3.5.dp.toPx(), center = Offset(lastX, lastY))
    }
}