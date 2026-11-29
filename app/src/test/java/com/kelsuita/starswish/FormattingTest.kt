package com.kelsuita.starswish

import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.ui.formatBannerPercent
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Guards the cached formatters against drifting from the values the old implementations produced. */
class FormattingTest {
    @Test fun moneyKeepsGroupingAndTwoDecimals() {
        assertEquals("0.00", Money.format(0))
        assertEquals("1,234.56", Money.format(123456))
        assertEquals("-1.01", Money.format(-101))
        assertEquals("999,999,999,999.99", Money.format(Money.MAX_CENTS))
        assertEquals("-999,999,999,999.99", Money.format(-Money.MAX_CENTS))
    }

    @Test fun moneyFormatIsRepeatableAcrossCalls() {
        val first = Money.format(123456)
        repeat(1000) { assertEquals(first, Money.format(123456)) }
    }

    @Test fun bannerPercentMatchesTheFormatStringItReplaced() {
        var tenths = 0
        while (tenths <= 1000) {
            val progress = tenths / 1000f
            for (decimals in 1..5) {
                val percent = (progress * 100f).coerceIn(0f, 100f)
                val expected = String.format(Locale.ROOT, "%.${decimals}f%%", percent)
                assertEquals("tenths=$tenths decimals=$decimals", expected, formatBannerPercent(progress, decimals))
            }
            tenths++
        }
        // Values that are not exactly representable as a float, where rounding could diverge.
        for (progress in listOf(1f / 3f, 1f / 7f, 0.99999994f, 0.000001f, 0.5f, 1f, 0f)) {
            for (decimals in 1..5) {
                val percent = (progress * 100f).coerceIn(0f, 100f)
                val expected = String.format(Locale.ROOT, "%.${decimals}f%%", percent)
                assertEquals("progress=$progress decimals=$decimals", expected, formatBannerPercent(progress, decimals))
            }
        }
    }

    @Test fun bannerPercentTruncatesWithoutDecimals() {
        assertEquals("0%", formatBannerPercent(0f, 0))
        assertEquals("50%", formatBannerPercent(0.5f, 0))
        assertEquals("99%", formatBannerPercent(0.9999f, 0))
        assertEquals("100%", formatBannerPercent(1f, 0))
    }
}
