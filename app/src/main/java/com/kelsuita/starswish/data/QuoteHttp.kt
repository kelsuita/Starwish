package com.kelsuita.starswish.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches a small JSON object from [url]. Returns null on any network, status, or parse failure
 * so callers can keep the sentence already on screen.
 */
internal fun fetchQuoteJson(url: String, maxChars: Int = 8192): JSONObject? =
    fetchQuoteBody(url, maxChars)?.let { body ->
        runCatching { JSONObject(body) }.getOrNull()
    }

/**
 * Fetches a small response body from [url]. Returns null on any network or status failure so
 * callers can keep the sentence already on screen.
 */
internal fun fetchQuoteBody(url: String, maxChars: Int = 8192): String? {
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Starwish")
        }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            val builder = StringBuilder(1024)
            val buffer = CharArray(2048)
            while (builder.length < maxChars) {
                val count = reader.read(buffer)
                if (count < 0) break
                builder.append(buffer, 0, minOf(count, maxChars - builder.length))
            }
            builder.toString()
        }
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}