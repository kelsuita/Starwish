package com.kelsuita.starswish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val QUOTE_SLATE_URL = "https://quoteslate.vercel.app/api/quotes/random"

private val QuoteSlateJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class QuoteSlateResponse(val quote: String, val author: String? = null)

/**
 * Requests one random quote from the public QuoteSlate API. The endpoint needs no authentication
 * and has no category parameter, so [QuoteSentenceTypes] does not apply.
 *
 * QuoteSlate only returns an author, with no source field, so the attribution shows the author
 * alone.
 */
suspend fun fetchQuoteSlate(): SentenceQuote? = withContext(Dispatchers.IO) {
    fetchQuoteBody(QUOTE_SLATE_URL)?.let(::parseQuoteSlate)
}

internal fun parseQuoteSlate(body: String): SentenceQuote? = runCatching {
    val response = QuoteSlateJson.decodeFromString<QuoteSlateResponse>(body)
    val text = response.quote.trim().takeIf { it.isNotEmpty() } ?: return null
    SentenceQuote(
        text = text,
        author = response.author?.trim()?.takeIf { it.isNotEmpty() && it != "null" },
        source = null,
    )
}.getOrNull()