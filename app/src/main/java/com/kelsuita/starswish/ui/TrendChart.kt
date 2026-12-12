package com.kelsuita.starswish.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.CNY
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.StatsBalancePoint
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * Shared segmented period switcher for statistics and wish trends.
 *
 * Page-level headers use [GlassSegmentedTabRow] when blur is active (sampling a sibling backdrop
 * so the row never creates a RenderNode cycle), and [TabRowWithContour] with full-width equal
 * tabs inside cards or when blur is off.
 */
@Composable
internal fun SegmentedPeriodRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    insideCard: Boolean = false,
) {
    val modalBackdrop = LocalModalBackdrop.current
    if (!insideCard && modalBackdrop != null) {
        Box(modifier.fillMaxWidth()) {
            val rowBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
            Box(Modifier.matchParentSize().layerBackdrop(rowBackdrop))
            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = rowBackdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        val dark = isDarkScheme()
        val colors = when {
            insideCard && dark -> TabRowDefaults.tabRowColors(
                backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                selectedBackgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                selectedContentColor = MiuixTheme.colorScheme.onSurface,
            )
            insideCard -> TabRowDefaults.tabRowColors(
                backgroundColor = if (LocalStockPalette.current) MiuixTheme.colorScheme.surfaceContainerHigh
                else MiuixTheme.colorScheme.surfaceContainerHighest,
                selectedBackgroundColor = if (LocalStockPalette.current) MiuixTheme.colorScheme.surfaceContainer
                else MiuixTheme.colorScheme.background,
                selectedContentColor = MiuixTheme.colorScheme.onSurface,
            )
            dark -> TabRowDefaults.tabRowColors(
                backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                selectedBackgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                selectedContentColor = MiuixTheme.colorScheme.onSurface,
            )
            else -> TabRowDefaults.tabRowColors(
                backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                selectedBackgroundColor = if (LocalStockPalette.current) MiuixTheme.colorScheme.surfaceContainer
                else MiuixTheme.colorScheme.background,
                selectedContentColor = MiuixTheme.colorScheme.onSurface,
            )
        }
        TabRowWithContour(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onSelect,
            modifier = modifier.fillMaxWidth(),
            colors = colors,
            maxWidth = Dp.Infinity,
        )
    }
}

/**
 * Shared daily balance chart used by the statistics page and the wish detail page.
 *
 * Plots a monotone cubic Hermite curve inside safe padding so endpoint halos are never clipped,
 * uses subtle dashed reference lines, softens the gradient wash when values are flat, and places
 * min/max currency labels cleanly along the right edge.
 */
@Composable
fun TrendChart(
    points: List<StatsBalancePoint>,
    description: String,
    modifier: Modifier = Modifier,
    currency: String = CNY,
    height: Dp = 156.dp,
) {
    val accent = progressAccent()
    val grid = MiuixTheme.colorScheme.dividerLine
    val minTotal = points.minOfOrNull { it.total } ?: 0L
    val maxTotal = points.maxOfOrNull { it.total } ?: 0L
    val isFlat = points.isNotEmpty() && minTotal == maxTotal

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            val padX = 6.dp.toPx()
            val padY = 8.dp.toPx()
            val plotWidth = (size.width - padX * 2f).coerceAtLeast(1f)
            val plotHeight = (size.height - padY * 2f).coerceAtLeast(1f)
            val topY = padY
            val midY = size.height / 2f
            val bottomY = size.height - padY

            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            val gridColor = grid.copy(alpha = 0.65f)
            val gridStroke = 1.dp.toPx()
            drawLine(gridColor, Offset(0f, topY), Offset(size.width, topY), strokeWidth = gridStroke, pathEffect = dash)
            drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = gridStroke, pathEffect = dash)
            drawLine(gridColor, Offset(0f, bottomY), Offset(size.width, bottomY), strokeWidth = gridStroke, pathEffect = dash)

            if (points.isEmpty()) return@Canvas

            val range = (maxTotal - minTotal).toDouble()
            val xs = FloatArray(points.size) { index ->
                if (points.size == 1) size.width / 2f
                else padX + plotWidth * index / (points.size - 1).toFloat()
            }
            val ys = FloatArray(points.size) { index ->
                if (isFlat || range <= 0.0) midY
                else (topY + plotHeight * (1.0 - (points[index].total.toDouble() - minTotal.toDouble()) / range)).toFloat()
            }

            val path = buildMonotonePath(xs, ys)
            val lastIndex = points.lastIndex
            val end = Offset(xs[lastIndex], ys[lastIndex])

            if (points.size > 1) {
                val fill = Path().apply {
                    addPath(path)
                    lineTo(xs[lastIndex], bottomY)
                    lineTo(xs[0], bottomY)
                    close()
                }
                val topAlpha = if (isFlat) 0.05f else 0.20f
                drawPath(
                    fill,
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = topAlpha), Color.Transparent),
                        startY = topY,
                        endY = bottomY,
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
            drawCircle(accent.copy(alpha = 0.22f), radius = 6.5.dp.toPx(), center = end)
            drawCircle(accent, radius = 3.5.dp.toPx(), center = end)
        }
        if (points.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 8.dp),
                verticalArrangement = if (isFlat) Arrangement.Center else Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                if (isFlat) {
                    Text(
                        text = Money.display(maxTotal, currency),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = Money.display(maxTotal, currency),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                    Text(
                        text = Money.display(minTotal, currency),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Fritsch-Carlson monotone cubic Hermite spline so smoothed curves stay inside [min, max]. */
private fun buildMonotonePath(xs: FloatArray, ys: FloatArray): Path {
    val path = Path()
    val n = xs.size
    if (n == 0) return path
    path.moveTo(xs[0], ys[0])
    if (n == 1) return path
    if (n == 2) {
        path.lineTo(xs[1], ys[1])
        return path
    }

    val dx = FloatArray(n - 1) { i -> (xs[i + 1] - xs[i]).coerceAtLeast(1e-4f) }
    val slope = FloatArray(n - 1) { i -> (ys[i + 1] - ys[i]) / dx[i] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]

    for (i in 1 until n - 1) {
        val s0 = slope[i - 1]
        val s1 = slope[i]
        if (s0 == 0f || s1 == 0f || (s0 > 0f) != (s1 > 0f)) {
            tangent[i] = 0f
        } else {
            val w1 = 2f * dx[i] + dx[i - 1]
            val w2 = dx[i] + 2f * dx[i - 1]
            tangent[i] = (w1 + w2) / (w1 / s0 + w2 / s1)
        }
    }

    for (i in 0 until n - 1) {
        if (abs(slope[i]) < 1e-6f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val alpha = tangent[i] / slope[i]
            val beta = tangent[i + 1] / slope[i]
            val mag = alpha * alpha + beta * beta
            if (mag > 9f) {
                val tau = 3f / kotlin.math.sqrt(mag)
                tangent[i] = tau * alpha * slope[i]
                tangent[i + 1] = tau * beta * slope[i]
            }
        }
    }

    for (i in 0 until n - 1) {
        val step = dx[i] / 3f
        path.cubicTo(
            xs[i] + step,
            ys[i] + tangent[i] * step,
            xs[i + 1] - step,
            ys[i + 1] - tangent[i + 1] * step,
            xs[i + 1],
            ys[i + 1],
        )
    }
    return path
}
