package com.kelsuita.starswish

import com.kelsuita.starswish.ui.StableGridScrollMetrics
import com.kelsuita.starswish.ui.VisibleGridRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StableScrollBarAdapterTest {

    @Test
    fun `heterogeneous rows keep scrollOffset monotonic and contentSize stable across scroll`() {
        val metrics = StableGridScrollMetrics(minContentRowHeightPx = 32)
        // Simulate Home page: 2px spacer, 360px banner, 180px quote, 48px header, and 6 x 280px cards.
        val allHeights = listOf(4, 360, 180, 48, 280, 280, 280, 280, 280, 280)
        val spacing = 12
        val beforePadding = 120
        val afterPadding = 100
        val viewport = 800.0

        val rowTops = IntArray(allHeights.size)
        var y = 0
        for (i in allHeights.indices) {
            rowTops[i] = y
            y += allHeights[i] + spacing
        }
        val exactContentSize = beforePadding + afterPadding + allHeights.sum() + (allHeights.size - 1) * spacing
        val maxScroll = (exactContentSize - viewport).toInt()

        var previousOffset = -1.0
        var scrollY = 0
        while (scrollY <= maxScroll) {
            val visible = allHeights.indices.mapNotNull { i ->
                val top = rowTops[i] - scrollY
                val bottom = top + allHeights[i]
                if (bottom > -beforePadding && top < viewport.toInt()) {
                    VisibleGridRow(row = i, topOffset = top, height = allHeights[i], firstItemIndex = i)
                } else {
                    null
                }
            }
            val snap = metrics.compute(
                visibleRows = visible,
                totalItems = allHeights.size,
                slotsPerLine = 1,
                lastVisibleItemIndex = visible.last().firstItemIndex,
                crossAxisSize = 1080,
                mainAxisItemSpacing = spacing,
                beforeContentPadding = beforePadding,
                afterContentPadding = afterPadding,
                viewportSize = viewport,
            )
            assertTrue(
                "scrollOffset went backwards at scrollY=$scrollY: prev=$previousOffset curr=${snap.scrollOffset}",
                snap.scrollOffset >= previousOffset - 0.001,
            )
            previousOffset = snap.scrollOffset
            scrollY += 40
        }

        // After scrolling through the whole list, every row height is known so contentSize is exact.
        val bottomVisible = listOf(
            VisibleGridRow(row = 7, topOffset = -100, height = 280, firstItemIndex = 7),
            VisibleGridRow(row = 8, topOffset = 192, height = 280, firstItemIndex = 8),
            VisibleGridRow(row = 9, topOffset = 484, height = 280, firstItemIndex = 9),
        )
        val finalSnap = metrics.compute(
            visibleRows = bottomVisible,
            totalItems = allHeights.size,
            slotsPerLine = 1,
            lastVisibleItemIndex = 9,
            crossAxisSize = 1080,
            mainAxisItemSpacing = spacing,
            beforeContentPadding = beforePadding,
            afterContentPadding = afterPadding,
            viewportSize = viewport,
        )
        assertEquals(exactContentSize.toDouble(), finalSnap.contentSize, 0.001)
    }

    @Test
    fun `spacer row height does not skew unmeasured row fallback`() {
        val metrics = StableGridScrollMetrics(minContentRowHeightPx = 32)
        val snap = metrics.compute(
            visibleRows = listOf(
                VisibleGridRow(row = 0, topOffset = 0, height = 6, firstItemIndex = 0),
                VisibleGridRow(row = 1, topOffset = 18, height = 300, firstItemIndex = 1),
            ),
            totalItems = 5,
            slotsPerLine = 1,
            lastVisibleItemIndex = 1,
            crossAxisSize = 1080,
            mainAxisItemSpacing = 12,
            beforeContentPadding = 0,
            afterContentPadding = 0,
            viewportSize = 600.0,
        )
        // Unmeasured rows 2, 3, 4 should use 300 (ignoring the 6px spacer), not (6 + 300) / 2 = 153.
        assertEquals(300.0, metrics.rowHeight(2), 0.001)
        assertEquals(6.0 + 300.0 * 4 + 12.0 * 4, snap.contentSize, 0.001)
    }
}
