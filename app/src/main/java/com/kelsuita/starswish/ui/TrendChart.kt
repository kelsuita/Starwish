package com.kelsuita.starswish.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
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
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val TREND_SAMPLE_COUNT = 121
private const val TREND_MORPH_DURATION_MS = 380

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

private class ChartMorphState(sampleCount: Int) {
    var initialized: Boolean = false
    var singlePoint: Boolean = false
    val startSamples = FloatArray(sampleCount)
    val targetSamples = FloatArray(sampleCount)
    val drawXs = FloatArray(sampleCount)
    val drawYs = FloatArray(sampleCount)
    var startTopAlpha: Float = 0.20f
    var targetTopAlpha: Float = 0.20f
}

@Immutable
private data class TrendExtrema(
    val isFlat: Boolean,
    val minTotal: Long,
    val maxTotal: Long,
    val currency: String,
)

/**
 * Shared daily balance chart used by the statistics page and the wish detail page.
 *
 * Plots a monotone cubic Hermite curve inside safe padding so endpoint halos are never clipped,
 * morphs smoothly between periods by resampling onto a shared normalized grid, and transitions
 * min/max currency labels along the right edge in sync with the curve.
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
    val nextTopAlpha = if (isFlat) 0.05f else 0.20f
    val nextSamples = remember(points) {
        if (points.isEmpty()) null else resampleNormalizedTrend(points)
    }

    // Press-and-hold readout. Keyed on points so switching period drops a stale selection instead
    // of pointing at an index that no longer exists in the new series.
    var scrubIndex by remember(points) { mutableStateOf<Int?>(null) }
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val scrubBubbleBackground = MiuixTheme.colorScheme.surfaceContainerHighest
    val scrubDateStyle = MiuixTheme.textStyles.footnote2.copy(
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
    val scrubValueStyle = MiuixTheme.textStyles.footnote1.copy(
        color = MiuixTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold,
    )

    val morphState = remember { ChartMorphState(TREND_SAMPLE_COUNT) }
    val morphProgress = remember { Animatable(1f) }

    if (nextSamples == null) {
        morphState.initialized = false
    } else if (!morphState.initialized) {
        nextSamples.copyInto(morphState.startSamples)
        nextSamples.copyInto(morphState.targetSamples)
        morphState.startTopAlpha = nextTopAlpha
        morphState.targetTopAlpha = nextTopAlpha
        morphState.singlePoint = points.size == 1
        morphState.initialized = true
    }

    LaunchedEffect(points) {
        if (nextSamples == null) {
            morphProgress.snapTo(1f)
            return@LaunchedEffect
        }
        morphState.singlePoint = points.size == 1
        val samplesChanged = !nextSamples.contentEquals(morphState.targetSamples)
        val alphaChanged = morphState.targetTopAlpha != nextTopAlpha
        if (morphState.initialized && (samplesChanged || alphaChanged)) {
            val currentProgress = morphProgress.value
            for (i in 0 until TREND_SAMPLE_COUNT) {
                morphState.startSamples[i] = lerp(
                    morphState.startSamples[i],
                    morphState.targetSamples[i],
                    currentProgress,
                )
            }
            morphState.startTopAlpha = lerp(
                morphState.startTopAlpha,
                morphState.targetTopAlpha,
                currentProgress,
            )
            nextSamples.copyInto(morphState.targetSamples)
            morphState.targetTopAlpha = nextTopAlpha
            morphProgress.snapTo(0f)
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = TREND_MORPH_DURATION_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                // The bubble is canvas ink, so mirror the live readout into the description for
                // screen readers. "·" keeps the join language-neutral.
                val point = scrubIndex?.let { points.getOrNull(it) }
                contentDescription = if (point != null) {
                    "$description · ${dateLabel(point.at)} · ${Money.display(point.total, currency)}"
                } else {
                    description
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(points) {
                    val touchPadX = 6.dp.toPx()
                    fun indexAt(x: Float): Int? {
                        if (points.size < 2) return null
                        val plotWidth = (size.width - touchPadX * 2f).coerceAtLeast(1f)
                        val u = ((x - touchPadX) / plotWidth).coerceIn(0f, 1f)
                        return (u * (points.size - 1)).roundToInt()
                    }
                    // Long-press first so a plain vertical swipe still scrolls the page; once the
                    // readout is live the drag is consumed and the page stays put.
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            scrubIndex = indexAt(offset.x)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            scrubIndex = indexAt(change.position.x)
                        },
                        onDragEnd = { scrubIndex = null },
                        onDragCancel = { scrubIndex = null },
                    )
                },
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

            if (!morphState.initialized || points.isEmpty()) return@Canvas

            if (morphState.singlePoint) {
                val center = Offset(size.width / 2f, midY)
                drawCircle(accent.copy(alpha = 0.22f), radius = 6.5.dp.toPx(), center = center)
                drawCircle(accent, radius = 3.5.dp.toPx(), center = center)
                return@Canvas
            }

            val p = morphProgress.value
            val xs = morphState.drawXs
            val ys = morphState.drawYs
            val lastSample = TREND_SAMPLE_COUNT - 1
            for (i in 0 until TREND_SAMPLE_COUNT) {
                xs[i] = padX + plotWidth * i / lastSample.toFloat()
                val u = lerp(morphState.startSamples[i], morphState.targetSamples[i], p).coerceIn(0f, 1f)
                ys[i] = bottomY - u * plotHeight
            }

            val path = buildMonotonePath(xs, ys)
            val end = Offset(xs[lastSample], ys[lastSample])

            val fill = Path().apply {
                addPath(path)
                lineTo(xs[lastSample], bottomY)
                lineTo(xs[0], bottomY)
                close()
            }
            val topAlpha = lerp(morphState.startTopAlpha, morphState.targetTopAlpha, p)
            drawPath(
                fill,
                Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = topAlpha), Color.Transparent),
                    startY = topY,
                    endY = bottomY,
                ),
            )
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

            val scrub = scrubIndex
            if (scrub != null && scrub in points.indices) {
                val point = points[scrub]
                val u = if (isFlat) 0.5f else {
                    ((point.total - minTotal).toFloat() / (maxTotal - minTotal).toFloat()).coerceIn(0f, 1f)
                }
                val sx = padX + plotWidth * scrub / (points.size - 1).toFloat()
                val sy = bottomY - u * plotHeight
                drawLine(
                    accent.copy(alpha = 0.45f),
                    Offset(sx, topY),
                    Offset(sx, bottomY),
                    strokeWidth = 1.dp.toPx(),
                )
                drawCircle(accent.copy(alpha = 0.22f), radius = 7.dp.toPx(), center = Offset(sx, sy))
                drawCircle(accent, radius = 4.dp.toPx(), center = Offset(sx, sy))

                val dateLayout = textMeasurer.measure(AnnotatedString(dateLabel(point.at)), style = scrubDateStyle)
                val valueLayout = textMeasurer.measure(
                    AnnotatedString(Money.display(point.total, currency)),
                    style = scrubValueStyle,
                )
                val bubblePadX = 8.dp.toPx()
                val bubblePadY = 6.dp.toPx()
                val lineGap = 2.dp.toPx()
                val bubbleWidth = maxOf(dateLayout.size.width, valueLayout.size.width) + bubblePadX * 2f
                val bubbleHeight = dateLayout.size.height + valueLayout.size.height + lineGap + bubblePadY * 2f
                // Keep the bubble inside the plot, and flip below the dot when the curve runs high.
                val bubbleLeft = (sx - bubbleWidth / 2f)
                    .coerceIn(0f, (size.width - bubbleWidth).coerceAtLeast(0f))
                val aboveTop = sy - bubbleHeight - 10.dp.toPx()
                val bubbleTop = if (aboveTop >= 0f) aboveTop else {
                    (sy + 10.dp.toPx()).coerceAtMost((size.height - bubbleHeight).coerceAtLeast(0f))
                }
                drawRoundRect(
                    color = scrubBubbleBackground,
                    topLeft = Offset(bubbleLeft, bubbleTop),
                    size = Size(bubbleWidth, bubbleHeight),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
                drawText(dateLayout, topLeft = Offset(bubbleLeft + bubblePadX, bubbleTop + bubblePadY))
                drawText(
                    valueLayout,
                    topLeft = Offset(
                        bubbleLeft + bubblePadX,
                        bubbleTop + bubblePadY + dateLayout.size.height + lineGap,
                    ),
                )
            }
        }
        if (points.isNotEmpty()) {
            AnimatedContent(
                targetState = TrendExtrema(
                    isFlat = isFlat,
                    minTotal = minTotal,
                    maxTotal = maxTotal,
                    currency = currency,
                ),
                transitionSpec = {
                    (fadeIn(tween(260)) togetherWith fadeOut(tween(180)))
                        .using(SizeTransform(clip = false))
                },
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 8.dp),
                label = "trend-extrema",
            ) { extrema ->
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = if (extrema.isFlat) Arrangement.Center else Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = Money.display(extrema.maxTotal, extrema.currency),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                    if (!extrema.isFlat) {
                        Text(
                            text = Money.display(extrema.minTotal, extrema.currency),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The date axis under a [TrendChart]: start, midpoint and end.
 *
 * Shared by all three trend cards so the axis reads identically everywhere, and the midpoint gives
 * the eye an anchor between the two endpoints. Start and midpoint crossfade when the period changes
 * to match the curve morph; the end label stays put as the fixed "now" reference.
 */
@Composable
internal fun TrendDateAxis(
    startAt: Long,
    endAt: Long,
    modifier: Modifier = Modifier,
    labelPrefix: String = "trend",
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Crossfade(
            targetState = dateLabel(startAt),
            animationSpec = tween(260),
            label = "$labelPrefix-start-date",
        ) { startDate ->
            Text(
                text = startDate,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Crossfade(
            targetState = dateLabel((startAt + endAt) / 2),
            animationSpec = tween(260),
            label = "$labelPrefix-mid-date",
        ) { midDate ->
            Text(
                text = midDate,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Text(
            text = dateLabel(endAt),
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/**
 * Resamples [points] onto [sampleCount] evenly spaced horizontal grid samples normalized into
 * `[0f, 1f]` using a Fritsch-Carlson monotone cubic Hermite spline. Flat or single-point series
 * map to the vertical midline (`0.5f`) so transitions never jump vertically.
 */
internal fun resampleNormalizedTrend(
    points: List<StatsBalancePoint>,
    sampleCount: Int = TREND_SAMPLE_COUNT,
): FloatArray {
    require(points.isNotEmpty()) { "points must not be empty" }
    require(sampleCount >= 2) { "sampleCount must be at least 2" }

    val minTotal = points.minOf { it.total }
    val maxTotal = points.maxOf { it.total }
    val range = (maxTotal - minTotal).toDouble()
    if (points.size == 1 || range <= 0.0) {
        return FloatArray(sampleCount) { 0.5f }
    }

    val n = points.size
    val normalized = FloatArray(n) { index ->
        ((points[index].total.toDouble() - minTotal.toDouble()) / range).toFloat().coerceIn(0f, 1f)
    }
    if (n == 2) {
        return FloatArray(sampleCount) { sample ->
            val t = sample.toFloat() / (sampleCount - 1).toFloat()
            lerp(normalized[0], normalized[1], t).coerceIn(0f, 1f)
        }.apply {
            this[0] = normalized[0]
            this[lastIndex] = normalized[1]
        }
    }

    val slope = FloatArray(n - 1) { i -> normalized[i + 1] - normalized[i] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]

    for (i in 1 until n - 1) {
        val s0 = slope[i - 1]
        val s1 = slope[i]
        tangent[i] = if (s0 == 0f || s1 == 0f || (s0 > 0f) != (s1 > 0f)) {
            0f
        } else {
            2f / (1f / s0 + 1f / s1)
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
                val tau = 3f / sqrt(mag)
                tangent[i] = tau * alpha * slope[i]
                tangent[i + 1] = tau * beta * slope[i]
            }
        }
    }

    return FloatArray(sampleCount) { sample ->
        val pos = sample.toFloat() * (n - 1).toFloat() / (sampleCount - 1).toFloat()
        val seg = pos.toInt().coerceIn(0, n - 2)
        val t = (pos - seg).coerceIn(0f, 1f)
        val t2 = t * t
        val t3 = t2 * t
        val h00 = 2f * t3 - 3f * t2 + 1f
        val h10 = t3 - 2f * t2 + t
        val h01 = -2f * t3 + 3f * t2
        val h11 = t3 - t2
        (h00 * normalized[seg] + h10 * tangent[seg] + h01 * normalized[seg + 1] + h11 * tangent[seg + 1])
            .coerceIn(0f, 1f)
    }.apply {
        this[0] = normalized[0]
        this[lastIndex] = normalized[n - 1]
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
                val tau = 3f / sqrt(mag)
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
