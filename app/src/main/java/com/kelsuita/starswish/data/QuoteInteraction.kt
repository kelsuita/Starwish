package com.kelsuita.starswish.data

import kotlinx.serialization.Serializable

/** How the quote card fetches new sentences, separate from how it looks. */
@Serializable
data class QuoteInteraction(
    /** Fetch a fresh sentence once per app process, even when a cached one exists. */
    val refreshOnLaunch: Boolean = true,
    /** Let tapping the home card or the settings preview request another sentence. */
    val tapToRefresh: Boolean = true,
)