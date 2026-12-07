package com.kelsuita.starswish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val INBOX_CARD_URL = "https://card.gudong.site/api/random-note"

/**
 * Requests one random knowledge card from the public inBox Card API. The endpoint needs no
 * authentication and has no category parameter, so [QuoteSentenceTypes] does not apply.
 *
 * Chinese builds take the author from the part before the slash in `tags` and the source from
 * `source`. Other languages use the collection id and the English collection name instead.
 */
suspend fun fetchInboxCard(chinese: Boolean): SentenceQuote? = withContext(Dispatchers.IO) {
    val json = fetchQuoteJson(INBOX_CARD_URL) ?: return@withContext null
    val text = json.stringOrNull("content") ?: return@withContext null
    val attribution = if (chinese) {
        Attribution(
            author = json.chineseAuthor() ?: json.stringOrNull("author"),
            source = json.stringOrNull("source"),
        )
    } else {
        Attribution(
            author = json.stringOrNull("collectionId") ?: json.stringOrNull("author"),
            source = json.stringOrNull("collectionNameEn") ?: json.stringOrNull("source"),
        )
    }
    SentenceQuote(text = text, author = attribution.author, source = attribution.source)
}

private data class Attribution(val author: String?, val source: String?)

/** The first tag is `作者/主题`; only the part before the slash is the Chinese author name. */
private fun JSONObject.chineseAuthor(): String? {
    val tags = optJSONArray("tags") ?: return null
    for (index in 0 until tags.length()) {
        val tag = tags.optString(index).trim()
        if (tag.isEmpty()) continue
        val author = tag.substringBefore('/', missingDelimiterValue = "").trim()
        if (author.isNotEmpty()) return author
    }
    return null
}

private fun JSONObject.stringOrNull(key: String): String? =
    optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }
