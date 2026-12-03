package com.kelsuita.starswish.data

import java.util.Currency
import java.util.Locale

private val currencyLocales = mapOf(
    AppLanguage.SimplifiedChinese to Locale.SIMPLIFIED_CHINESE,
    AppLanguage.TraditionalChinese to Locale.TRADITIONAL_CHINESE,
    AppLanguage.English to Locale.ENGLISH,
    AppLanguage.Japanese to Locale.JAPANESE,
)

/**
 * "人民币 CNY": the currency's name in the app language followed by its ISO code, so the menu
 * reads the same no matter which pack the user picked. Falls back to the bare code when the
 * platform has no name for it.
 */
fun currencyLabel(code: String): String {
    val locale = currencyLocales[Languages.current] ?: Locale.getDefault()
    val name = runCatching { Currency.getInstance(code).getDisplayName(locale) }.getOrNull()
    return if (name.isNullOrBlank() || name.equals(code, ignoreCase = true)) code else "$name $code"
}
