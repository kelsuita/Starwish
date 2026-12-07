package com.kelsuita.starswish.data

/**
 * The language requested from Behind the Quotes. [apiCode] is the site's own URL code, which the
 * API also accepts. [nativeName] is shown as-is in the picker, following the app's language menu.
 */
enum class QuoteLanguage(val apiCode: String, val nativeName: String) {
    SIMPLIFIED_CHINESE("cn", "简体中文"),
    TRADITIONAL_CHINESE("tw", "繁體中文"),
    ENGLISH("en", "English"),
    JAPANESE("jp", "日本語"),
    ;

    companion object {
        /** The default before the user picks a language: follow the current app language. */
        fun forAppLanguage(language: AppLanguage): QuoteLanguage = when (language) {
            AppLanguage.SimplifiedChinese -> SIMPLIFIED_CHINESE
            AppLanguage.TraditionalChinese -> TRADITIONAL_CHINESE
            AppLanguage.Japanese -> JAPANESE
            else -> ENGLISH
        }
    }
}