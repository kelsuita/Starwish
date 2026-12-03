package com.kelsuita.starswish.data

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Currency
import kotlinx.serialization.Serializable

const val CNY = "CNY"

// ISO 4217 currencies available from the rate provider, including zero- and three-digit units.
val SavingsCurrencies = listOf(CNY, "USD", "EUR", "JPY", "HKD", "GBP", "TWD", "AUD", "CAD",
    "CHF", "SGD", "KRW", "NZD", "MYR", "THB", "INR", "IDR", "PHP", "VND", "AED", "KWD",
    "MOP", "BRL", "MXN", "RUB", "ZAR", "SEK", "NOK", "DKK", "PLN", "TRY", "ARS", "CLP", "COP",
    "CZK", "HUF", "ILS", "KES", "NGN", "PKR", "SAR", "UAH", "UYU", "XAF", "XOF", "XPF")

internal fun currencyDigits(code: String): Int = Currency.getInstance(code).defaultFractionDigits

class ExchangeRates(private val perUsd: Map<String, BigDecimal> = emptyMap()) {
    /** Returns target minor units, retaining fractional units until contributions are summed. */
    fun convert(amount: Long, from: String, to: String): BigDecimal? {
        if (amount == 0L) return BigDecimal.ZERO
        if (from == to) return BigDecimal.valueOf(amount)
        val source = perUsd[from] ?: return null
        val target = perUsd[to] ?: return null
        return BigDecimal.valueOf(amount, currencyDigits(from))
            .multiply(target).divide(source, MathContext.DECIMAL128)
            .movePointRight(currencyDigits(to))
    }
}

@Serializable
internal data class ExchangeRateSnapshot(val updatedAt: Long, val nextUpdate: Long, val rates: Map<String, String>) {
    fun model() = ExchangeRates(rates.mapValues { BigDecimal(it.value) })
}

internal fun BigDecimal.roundMinorUnits(): Long = setScale(0, RoundingMode.HALF_UP)
    .coerceIn(BigDecimal.valueOf(-Long.MAX_VALUE), BigDecimal.valueOf(Long.MAX_VALUE)).longValueExact()
