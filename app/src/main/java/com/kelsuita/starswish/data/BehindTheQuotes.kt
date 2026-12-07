package com.kelsuita.starswish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BEHIND_THE_QUOTES_URL = "https://behindthequotes.com/api/v1/quotes/random"

private val BehindTheQuotesJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class BehindTheQuotesResponse(val items: List<BehindTheQuotesItem> = emptyList())

@Serializable
private data class BehindTheQuotesItem(val title: String? = null, val speaker: BehindTheQuotesSpeaker? = null)

@Serializable
private data class BehindTheQuotesSpeaker(val name: String? = null)

/**
 * Requests one quote in [language] from the public Behind the Quotes API.
 *
 * The site asks callers to keep the quote, intro, image and story link together. The app's compact
 * card shows only the sentence and speaker, as chosen for this app; the request still carries the
 * `ref` parameter so the site can attribute the traffic.
 */
suspend fun fetchBehindTheQuotes(language: QuoteLanguage): SentenceQuote? = withContext(Dispatchers.IO) {
    val url = "$BEHIND_THE_QUOTES_URL?lang=${language.apiCode}&count=1&ref=Starwish"
    fetchQuoteBody(url, maxChars = 65536)?.let(::parseBehindTheQuotes)
}

internal fun parseBehindTheQuotes(body: String): SentenceQuote? = runCatching {
    val item = BehindTheQuotesJson.decodeFromString<BehindTheQuotesResponse>(body).items.firstOrNull()
        ?: return null
    val text = item.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    SentenceQuote(
        text = text,
        author = item.speaker?.name?.trim()?.takeIf { it.isNotEmpty() },
        source = null,
    )
}.getOrNull()