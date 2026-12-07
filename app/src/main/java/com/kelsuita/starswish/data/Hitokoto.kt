package com.kelsuita.starswish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Builds the request URL. Hitokoto expects one `c` parameter per category and returns every
 * category when none is supplied.
 */
internal fun hitokotoUrl(types: QuoteSentenceTypes = QuoteSentenceTypes()): String {
    val query = types.requestCodes()?.joinToString("&") { "c=$it" }.orEmpty()
    return if (query.isEmpty()) "https://v1.hitokoto.cn/" else "https://v1.hitokoto.cn/?$query"
}

/**
 * Request a sentence only on first launch or an explicit tap; never block the UI thread.
 * [types] narrows the request to the chosen categories, or leaves `c` off to ask for all of them.
 */
suspend fun fetchHitokoto(
    types: QuoteSentenceTypes = QuoteSentenceTypes(),
): SentenceQuote? = withContext(Dispatchers.IO) {
    val json = fetchQuoteJson(hitokotoUrl(types)) ?: return@withContext null
    val text = json.optString("hitokoto").trim().takeIf { it.isNotEmpty() }
        ?: return@withContext null
    SentenceQuote(
        text = text,
        author = json.optString("from_who").trim().takeIf { it.isNotEmpty() && it != "null" },
        source = json.optString("from").trim().takeIf { it.isNotEmpty() && it != "null" },
    )
}
