@file:OptIn(ExperimentalScrollBarApi::class)

package com.kelsuita.starswish.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.abs
import kotlin.math.max
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi

internal data class VisibleGridRow(
    val row: Int,
    val topOffset: Int,
    val height: Int,
    val firstItemIndex: Int,
)

/**
 * Pure row-height cache and offset calculator for heterogeneous [LazyGridState] layouts.
 *
 * Compose Foundation's default `LazyGridState.scrollIndicatorState` derives `contentSize` and
 * `scrollOffset` from the average height of currently visible rows alone. On pages that mix tiny
 * spacers, section titles, banners and tall cards, that average jumps whenever a short or tall row
 * enters or leaves the viewport, making the scrollbar thumb jump backwards and twitch.
 *
 * Caching each measured row's real height and excluding tiny spacer rows from the unmeasured
 * fallback keeps both `contentSize` and `scrollOffset` smooth and monotonic while scrolling.
 */
internal class StableGridScrollMetrics(
    private val minContentRowHeightPx: Int = 32,
) {
    private val rowHeights = HashMap<Int, Int>()
    private val rowFirstItem = HashMap<Int, Int>()
    private var lastTotalItems = -1
    private var lastCrossAxisSize = -1
    private var fallbackRowHeight = 0.0

    data class Snapshot(
        val contentSize: Double,
        val scrollOffset: Double,
        val totalRows: Int,
    )

    fun compute(
        visibleRows: List<VisibleGridRow>,
        totalItems: Int,
        slotsPerLine: Int,
        lastVisibleItemIndex: Int,
        crossAxisSize: Int,
        mainAxisItemSpacing: Int,
        beforeContentPadding: Int,
        afterContentPadding: Int,
        viewportSize: Double,
    ): Snapshot {
        if (totalItems <= 0 || visibleRows.isEmpty() || viewportSize <= 0.0) {
            return Snapshot(contentSize = 0.0, scrollOffset = 0.0, totalRows = 0)
        }
        if (totalItems != lastTotalItems || crossAxisSize != lastCrossAxisSize) {
            rowHeights.clear()
            rowFirstItem.clear()
            lastTotalItems = totalItems
            lastCrossAxisSize = crossAxisSize
        }

        for (row in visibleRows) {
            rowHeights[row.row] = row.height
            rowFirstItem[row.row] = row.firstItemIndex
        }

        val contentHeights = rowHeights.values.filter { it >= minContentRowHeightPx }
        fallbackRowHeight = when {
            contentHeights.isNotEmpty() -> contentHeights.average()
            rowHeights.isNotEmpty() -> rowHeights.values.average()
            else -> fallbackRowHeight
        }

        val safeSlots = slotsPerLine.coerceAtLeast(1)
        val lastRow = visibleRows.last().row
        val remainingItems = (totalItems - 1 - lastVisibleItemIndex).coerceAtLeast(0)
        val remainingRows = if (remainingItems == 0) 0 else (remainingItems + safeSlots - 1) / safeSlots
        val estimatedTotalRows = max(lastRow + 1 + remainingRows, (rowHeights.keys.maxOrNull() ?: 0) + 1)
        val totalRows = if (safeSlots == 1) totalItems else estimatedTotalRows

        var totalHeight = beforeContentPadding.toDouble() + afterContentPadding.toDouble()
        for (r in 0 until totalRows) {
            totalHeight += rowHeight(r)
        }
        if (totalRows > 1) {
            totalHeight += (totalRows - 1).toDouble() * mainAxisItemSpacing
        }

        val first = visibleRows.first()
        var offset = 0.0
        for (r in 0 until first.row) {
            offset += rowHeight(r) + mainAxisItemSpacing
        }
        val scrolledInFirst = (-first.topOffset).toDouble().coerceIn(0.0, rowHeight(first.row))
        offset += scrolledInFirst

        val maxScroll = (totalHeight - viewportSize).coerceAtLeast(0.0)
        return Snapshot(
            contentSize = totalHeight,
            scrollOffset = offset.coerceIn(0.0, maxScroll),
            totalRows = totalRows,
        )
    }

    fun rowHeight(row: Int): Double = rowHeights[row]?.toDouble() ?: fallbackRowHeight

    fun locateRow(targetOffset: Double, totalRows: Int, mainAxisItemSpacing: Int): Pair<Int, Int> {
        if (totalRows <= 0) return 0 to 0
        var cursor = 0.0
        for (r in 0 until totalRows) {
            val h = rowHeight(r)
            val span = h + if (r < totalRows - 1) mainAxisItemSpacing else 0
            if (targetOffset < cursor + span || r == totalRows - 1) {
                val within = (targetOffset - cursor).coerceAtLeast(0.0).toInt()
                return r to within
            }
            cursor += span
        }
        return (totalRows - 1) to 0
    }

    fun itemIndexForRow(row: Int, totalItems: Int, slotsPerLine: Int): Int {
        rowFirstItem[row]?.let { return it.coerceIn(0, (totalItems - 1).coerceAtLeast(0)) }
        val safeSlots = slotsPerLine.coerceAtLeast(1)
        return (row * safeSlots).coerceIn(0, (totalItems - 1).coerceAtLeast(0))
    }
}

private class StableLazyGridScrollBarAdapter(
    private val state: LazyGridState,
    private val columns: Int,
) : ScrollBarAdapter {

    private val metrics = StableGridScrollMetrics()

    private fun currentSnapshot(): StableGridScrollMetrics.Snapshot {
        val info = state.layoutInfo
        val viewport = info.viewportSize.height.toDouble()
        val visible = info.visibleItemsInfo
        if (visible.isEmpty() || info.totalItemsCount <= 0 || viewport <= 0.0) {
            return StableGridScrollMetrics.Snapshot(0.0, 0.0, 0)
        }
        val grouped = LinkedHashMap<Int, VisibleGridRow>()
        var lastVisibleIndex = 0
        for (item in visible) {
            if (item.index > lastVisibleIndex) lastVisibleIndex = item.index
            val row = item.row
            if (row == LazyGridItemInfo.UnknownRow) continue
            val existing = grouped[row]
            if (existing == null) {
                grouped[row] = VisibleGridRow(
                    row = row,
                    topOffset = item.offset.y,
                    height = item.size.height,
                    firstItemIndex = item.index,
                )
            } else {
                grouped[row] = existing.copy(
                    topOffset = minOf(existing.topOffset, item.offset.y),
                    height = maxOf(existing.height, item.size.height),
                    firstItemIndex = minOf(existing.firstItemIndex, item.index),
                )
            }
        }
        val rows = grouped.values.sortedBy { it.row }
        if (rows.isEmpty()) return StableGridScrollMetrics.Snapshot(0.0, 0.0, 0)
        return metrics.compute(
            visibleRows = rows,
            totalItems = info.totalItemsCount,
            slotsPerLine = columns.coerceAtLeast(1),
            lastVisibleItemIndex = lastVisibleIndex,
            crossAxisSize = info.viewportSize.width,
            mainAxisItemSpacing = info.mainAxisItemSpacing,
            beforeContentPadding = info.beforeContentPadding,
            afterContentPadding = info.afterContentPadding,
            viewportSize = viewport,
        )
    }

    override val viewportSize: Double
        get() = state.layoutInfo.viewportSize.height.toDouble().coerceAtLeast(0.0)

    override val contentSize: Double
        get() = currentSnapshot().contentSize

    override val scrollOffset: Double
        get() = currentSnapshot().scrollOffset

    override suspend fun scrollTo(scrollOffset: Double) {
        val snap = currentSnapshot()
        val viewport = viewportSize
        val maxScroll = (snap.contentSize - viewport).coerceAtLeast(0.0)
        if (maxScroll <= 0.0) return
        val clamped = scrollOffset.coerceIn(0.0, maxScroll)
        val delta = clamped - snap.scrollOffset
        if (abs(delta) <= viewport) {
            state.scrollBy(delta.toFloat())
            return
        }
        val info = state.layoutInfo
        val (targetRow, withinOffset) = metrics.locateRow(
            targetOffset = clamped,
            totalRows = snap.totalRows,
            mainAxisItemSpacing = info.mainAxisItemSpacing,
        )
        val itemIndex = metrics.itemIndexForRow(
            row = targetRow,
            totalItems = info.totalItemsCount,
            slotsPerLine = columns.coerceAtLeast(1),
        )
        state.scrollToItem(itemIndex, withinOffset)
    }
}

@Composable
internal fun rememberStableScrollBarAdapter(
    state: LazyGridState,
    columns: Int = 1,
): ScrollBarAdapter = remember(state, columns) { StableLazyGridScrollBarAdapter(state, columns) }
