package com.kelsuita.starswish.data

/** A sentence plus the optional attribution shown under it, independent of the service. */
data class SentenceQuote(val text: String, val author: String?, val source: String?)

/**
 * Fetches one sentence from [service]. Hitokoto honors [types]; inBox Card and QuoteSlate have no
 * categories. [chinese] selects the attribution language for services that provide both a Chinese
 * and an English name.
 */
suspend fun fetchQuote(
    service: QuoteService,
    types: QuoteSentenceTypes = QuoteSentenceTypes(),
    chinese: Boolean,
): SentenceQuote? = when (service) {
    QuoteService.HITOKOTO -> fetchHitokoto(types)
    QuoteService.INBOX_CARD -> fetchInboxCard(chinese)
    QuoteService.QUOTE_SLATE -> fetchQuoteSlate()
}
