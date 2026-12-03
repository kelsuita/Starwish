package com.kelsuita.starswish.data

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.json.Json
import org.json.JSONObject

/** Daily base-USD rates. The last successful snapshot is cached for offline viewing. */
internal class ExchangeRateRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("exchange_rates_v1", Context.MODE_PRIVATE)
    @Volatile private var cached: ExchangeRateSnapshot? = null

    @Synchronized fun current(): ExchangeRateSnapshot? = cached ?: run {
        cached ?: prefs.getString("snapshot", null)?.let {
            runCatching { Json.decodeFromString<ExchangeRateSnapshot>(it) }.getOrNull()
        }?.also { cached = it }
    }

    @Synchronized fun refresh(): ExchangeRateSnapshot {
        current()?.takeIf { it.nextUpdate > System.currentTimeMillis() / 1000 }?.let { return it }
        val connection = URL("https://open.er-api.com/v6/latest/USD").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 12_000
            connection.readTimeout = 12_000
            connection.requestMethod = "GET"
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            check(json.optString("result") == "success" && json.optString("base_code") == "USD")
            val ratesJson = json.getJSONObject("rates")
            val rates = buildMap {
                for (code in SavingsCurrencies) {
                    val value = ratesJson.optString(code).toBigDecimalOrNull() ?: continue
                    if (value.signum() > 0 && value.precision() <= 32 && value.scale() in -12..24) {
                        put(code, value.toPlainString())
                    }
                }
            }
            val updated = json.getLong("time_last_update_unix")
            val nextUpdate = json.getLong("time_next_update_unix")
            check(CNY in rates && "USD" in rates && updated > 0 && nextUpdate > updated)
            val snapshot = ExchangeRateSnapshot(updated, nextUpdate, rates)
            val encoded = Json.encodeToString(ExchangeRateSnapshot.serializer(), snapshot)
            check(prefs.edit().putString("snapshot", encoded).commit()) { "Could not save exchange rates" }
            cached = snapshot
            return snapshot
        } finally {
            connection.disconnect()
        }
    }
}
