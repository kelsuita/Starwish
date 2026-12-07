package com.kelsuita.starswish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val INBOX_CARD_URL = "https://card.gudong.site/api/random-note"

/**
 * Requests one random knowledge card from the public inBox Card API. The endpoint needs no
 * authentication and has no category parameter, so [QuoteSentenceTypes] does not apply.
 */
suspend fun fetchInboxCard(): SentenceQuote? = withContext(Dispatchers.IO) {
    val json = fetchQuoteJson(INBOX_CARD_URL) ?: return@withContext null
    val text = json.optString("content").trim().takeIf { it.isNotEmpty() }
        ?: return@withContext null
    SentenceQuote(
        text = text,
        author = json.optString("author").trim().takeIf { it.isNotEmpty() && it != "null" },
        source = json.optString("source").trim().takeIf { it.isNotEmpty() && it != "null" },
    )
}