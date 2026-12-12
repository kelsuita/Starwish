package com.kelsuita.starswish

import com.kelsuita.starswish.data.StatsBalancePoint
import com.kelsuita.starswish.ui.TREND_SAMPLE_COUNT
import com.kelsuita.starswish.ui.resampleNormalizedTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendChartTest {
    private fun pointsOf(vararg totals: Long): List<StatsBalancePoint> =
        totals.mapIndexed { index, total -> StatsBalancePoint(at = index.toLong(), total = total) }

    @Test
    fun `single point and flat series map cleanly to vertical midline`() {
        val single = resampleNormalizedTrend(pointsOf(500_00L))
        assertEquals(TREND_SAMPLE_COUNT, single.size)
        single.forEach { assertEquals(0.5f, it, 1e-6f) }

        val flat = resampleNormalizedTrend(pointsOf(123_45L, 123_45L, 123_45L, 123_45L, 123_45L, 123_45L, 123_45L))
        assertEquals(TREND_SAMPLE_COUNT, flat.size)
        flat.forEach { assertEquals(0.5f, it, 1e-6f) }
    }

    @Test
    fun `two points interpolate linearly across normalized bounds`() {
        val samples = resampleNormalizedTrend(pointsOf(100_00L, 300_00L))
        assertEquals(TREND_SAMPLE_COUNT, samples.size)
        assertEquals(0f, samples.first(), 1e-6f)
        assertEquals(0.5f, samples[TREND_SAMPLE_COUNT / 2], 1e-5f)
        assertEquals(1f, samples.last(), 1e-6f)
    }

    @Test
    fun `monotone increasing 7 and 365 point series preserve monotonicity without overshoot`() {
        val week = resampleNormalizedTrend(pointsOf(0L, 100L, 250L, 300L, 700L, 800L, 1000L))
        assertEquals(0f, week.first(), 1e-6f)
        assertEquals(1f, week.last(), 1e-6f)
        for (i in 0 until week.lastIndex) {
            assertTrue("Expected sample[$i]=${week[i]} <= sample[${i + 1}]=${week[i + 1]}", week[i] <= week[i + 1] + 1e-6f)
            assertTrue(week[i] in 0f..1f)
        }

        val yearPoints = LongArray(365) { day -> day.toLong() * day.toLong() }
        val year = resampleNormalizedTrend(pointsOf(*yearPoints))
        assertEquals(0f, year.first(), 1e-6f)
        assertEquals(1f, year.last(), 1e-6f)
        for (i in 0 until year.lastIndex) {
            assertTrue("Expected year sample[$i]=${year[i]} <= sample[${i + 1}]=${year[i + 1]}", year[i] <= year[i + 1] + 1e-6f)
            assertTrue(year[i] in 0f..1f)
        }
    }

    @Test
    fun `non monotone 30 and 90 point series with sharp spikes stay inside unit bounds`() {
        val monthTotals = LongArray(30) { day ->
            when {
                day < 10 -> 1000L
                day == 12 -> 9000L
                day in 15..20 -> 200L
                else -> 4000L + day * 50L
            }
        }
        val month = resampleNormalizedTrend(pointsOf(*monthTotals))
        assertEquals(TREND_SAMPLE_COUNT, month.size)
        val monthMin = monthTotals.min()
        val monthMax = monthTotals.max()
        val expectedMonthFirst = (monthTotals.first() - monthMin).toFloat() / (monthMax - monthMin).toFloat()
        val expectedMonthLast = (monthTotals.last() - monthMin).toFloat() / (monthMax - monthMin).toFloat()
        assertEquals(expectedMonthFirst, month.first(), 1e-5f)
        assertEquals(expectedMonthLast, month.last(), 1e-5f)
        month.forEach { sample ->
            assertTrue("Sample $sample escaped [0, 1]", sample in 0f..1f)
        }

        val quarterTotals = LongArray(90) { day ->
            when {
                day % 15 == 0 -> 10_000L
                day % 7 == 0 -> 0L
                else -> 5_000L
            }
        }
        val quarter = resampleNormalizedTrend(pointsOf(*quarterTotals))
        assertEquals(1f, quarter.first(), 1e-5f)
        assertEquals(0.5f, quarter.last(), 1e-5f)
        quarter.forEach { sample ->
            assertTrue("Quarter sample $sample escaped [0, 1]", sample in 0f..1f)
        }
    }
}
