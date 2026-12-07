package com.kelsuita.starswish.data

/**
 * A sentence plus the optional attribution shown under it, independent of the service.
 * [translation] is the Chinese line that the iciba daily sentence pairs with its English quote.
 */
data class SentenceQuote(
    val text: String,
    val author: String?,
    val source: String?,
    val translation: String? = null,
)

/**
 * Fetches one sentence from [service]. Hitokoto honors [types]; inBox Card and the iciba daily
 * sentence have no categories. [chinese] selects the attribution language for services that
 * provide both a Chinese and an English name, and [language] is the requested wording for
 * Behind the Quotes.
 */
suspend fun fetchQuote(
    service: QuoteService,
    types: QuoteSentenceTypes = QuoteSentenceTypes(),
    chinese: Boolean,
    language: QuoteLanguage,
): SentenceQuote? = when (service) {
    QuoteService.HITOKOTO -> fetchHitokoto(types)
    QuoteService.INBOX_CARD -> fetchInboxCard(chinese)
    QuoteService.ICIBA_DAILY -> fetchIcibaDaily()
    QuoteService.BEHIND_THE_QUOTES -> fetchBehindTheQuotes(language)
}
