package com.kelsuita.starswish

import com.kelsuita.starswish.data.*
import java.math.BigDecimal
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

    @Test fun currencyMinorUnitsFollowIso4217() {
        assertEquals(123L, Money.parse("123", "JPY"))
        assertEquals("123", Money.format(123, "JPY"))
        assertEquals(1234L, Money.parse("1.234", "KWD"))
        assertEquals("1.234", Money.format(1234, "KWD"))
        assertEquals(null, Money.parse("1.2", "JPY"))
    }

    @Test fun exchangeRatesConvertNativeMinorUnitsAndRoundHalfUp() {
        val rates = ExchangeRates(mapOf("USD" to BigDecimal.ONE, "CNY" to BigDecimal("7.25"),
            "JPY" to BigDecimal("150"), "KWD" to BigDecimal("0.2335")))
        assertEquals(7250L, rates.convert(1000, "USD", "CNY")?.roundMinorUnits())
        assertEquals(48333L, rates.convert(10000, "JPY", "CNY")?.roundMinorUnits())
        assertEquals(-276L, rates.convert(-2000, "CNY", "USD")?.roundMinorUnits())
        assertEquals(234L, rates.convert(100, "USD", "KWD")?.roundMinorUnits())
        assertEquals(null, ExchangeRates().convert(1, "EUR", "CNY"))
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
