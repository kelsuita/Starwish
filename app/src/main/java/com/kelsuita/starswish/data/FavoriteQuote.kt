package com.kelsuita.starswish.data

import kotlinx.serialization.Serializable

/** A sentence the user saved from a quote card. [text] is unique across the list. */
@Serializable
data class FavoriteQuote(
    val text: String,
    val author: String? = null,
    val source: String? = null,
    val translation: String? = null,
    /** Wall-clock time used only for ordering; newest saved quotes come first. */
    val savedAt: Long = 0L,
)

/** Which parts of a saved sentence the copy action should put on the clipboard. */
enum class FavoriteCopyScope {
    BODY,
    BODY_TRANSLATION,
    FULL,
}

/**
 * Builds the clipboard text for one saved sentence. [attribution] is already formatted by the
 * caller (it follows the quote's author/source switches), so this stays independent of the UI.
 */
fun FavoriteQuote.copyText(scope: FavoriteCopyScope, attribution: String? = null): String {
    val body = text.trim()
    val translated = translation?.trim()?.takeIf { it.isNotEmpty() && it != body }
    val signature = attribution?.trim()?.takeIf { it.isNotEmpty() }
    return when (scope) {
        FavoriteCopyScope.BODY -> body
        FavoriteCopyScope.BODY_TRANSLATION -> if (translated == null) body else "$body\n$translated"
        FavoriteCopyScope.FULL -> buildString {
            append(body)
            if (translated != null) append('\n').append(translated)
            if (signature != null) append('\n').append(signature)
        }
    }
}