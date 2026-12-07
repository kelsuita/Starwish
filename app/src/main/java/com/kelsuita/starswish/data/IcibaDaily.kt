package com.kelsuita.starswish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val ICIBA_DAILY_URL = "https://api.timelessq.com/english-sentence/random"

private val IcibaJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class IcibaEnvelope(val errno: Int = -1, val data: IcibaSentence? = null)

@Serializable
private data class IcibaSentence(val content: String? = null, val note: String? = null)

/**
 * Requests one English daily sentence from the iciba API. The response pairs the English [content]
 * with its Chinese [note]; the app shows both lines in the sentence card. The API has no category
 * or language parameter, so [QuoteSentenceTypes] and the app language do not apply.
 */
suspend fun fetchIcibaDaily(): SentenceQuote? = withContext(Dispatchers.IO) {
    fetchQuoteBody(ICIBA_DAILY_URL)?.let(::parseIcibaDaily)
}

internal fun parseIcibaDaily(body: String): SentenceQuote? = runCatching {
    val envelope = IcibaJson.decodeFromString<IcibaEnvelope>(body)
    if (envelope.errno != 0) return null
    val data = envelope.data ?: return null
    val text = data.content?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val translation = data.note?.trim()?.takeIf { it.isNotEmpty() && it != text }
    SentenceQuote(text = text, author = null, source = null, translation = translation)
}.getOrNull()