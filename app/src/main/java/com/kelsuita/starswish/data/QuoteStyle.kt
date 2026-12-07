package com.kelsuita.starswish.data

import kotlinx.serialization.Serializable

/** Typography and attribution settings for the home quote card. */
@Serializable
data class QuoteStyle(
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val letterSpacingSp: Float = DEFAULT_LETTER_SPACING_SP,
    val lineHeightScale: Float = DEFAULT_LINE_HEIGHT_SCALE,
    val attributionFontSizeSp: Float = DEFAULT_ATTRIBUTION_FONT_SIZE_SP,
    val indentFirstLine: Boolean = false,
    val showAuthor: Boolean = false,
    val showSource: Boolean = false,
    val italicAttribution: Boolean = false,
) {
    val isValid: Boolean
        get() = fontSizeSp.isFinite() && fontSizeSp in MIN_FONT_SIZE_SP..MAX_FONT_SIZE_SP &&
            letterSpacingSp.isFinite() && letterSpacingSp in MIN_LETTER_SPACING_SP..MAX_LETTER_SPACING_SP &&
            lineHeightScale.isFinite() && lineHeightScale in MIN_LINE_HEIGHT_SCALE..MAX_LINE_HEIGHT_SCALE &&
            attributionFontSizeSp.isFinite() &&
            attributionFontSizeSp in MIN_ATTRIBUTION_FONT_SIZE_SP..MAX_ATTRIBUTION_FONT_SIZE_SP

    fun normalized(): QuoteStyle = copy(
        fontSizeSp = fontSizeSp.takeIf { it.isFinite() }
            ?.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP) ?: DEFAULT_FONT_SIZE_SP,
        letterSpacingSp = letterSpacingSp.takeIf { it.isFinite() }
            ?.coerceIn(MIN_LETTER_SPACING_SP, MAX_LETTER_SPACING_SP) ?: DEFAULT_LETTER_SPACING_SP,
        lineHeightScale = lineHeightScale.takeIf { it.isFinite() }
            ?.coerceIn(MIN_LINE_HEIGHT_SCALE, MAX_LINE_HEIGHT_SCALE) ?: DEFAULT_LINE_HEIGHT_SCALE,
        attributionFontSizeSp = attributionFontSizeSp.takeIf { it.isFinite() }
            ?.coerceIn(MIN_ATTRIBUTION_FONT_SIZE_SP, MAX_ATTRIBUTION_FONT_SIZE_SP)
            ?: DEFAULT_ATTRIBUTION_FONT_SIZE_SP,
    )

    /** Both attribution parts are on, which is the menu's "全部选择" state. */
    val allAttribution: Boolean get() = showAuthor && showSource

    /** Toggles the author row; "全部选择" unchecks only the author and keeps the source. */
    fun toggledAttributionAuthor(): QuoteStyle =
        if (allAttribution) copy(showAuthor = false, showSource = true)
        else copy(showAuthor = !showAuthor)

    /** Toggles the source row; "全部选择" unchecks only the source and keeps the author. */
    fun toggledAttributionSource(): QuoteStyle =
        if (allAttribution) copy(showAuthor = true, showSource = false)
        else copy(showSource = !showSource)

    /** Toggles "全部选择"; turning it off leaves the author selected. */
    fun toggledAllAttribution(): QuoteStyle =
        if (allAttribution) copy(showAuthor = true, showSource = false)
        else copy(showAuthor = true, showSource = true)

    companion object {
        const val MIN_FONT_SIZE_SP = 10f
        const val MAX_FONT_SIZE_SP = 30f
        const val DEFAULT_FONT_SIZE_SP = 14f
        const val MIN_LETTER_SPACING_SP = -0.5f
        const val MAX_LETTER_SPACING_SP = 2f
        const val DEFAULT_LETTER_SPACING_SP = 0.8f
        const val MIN_LINE_HEIGHT_SCALE = 1f
        const val MAX_LINE_HEIGHT_SCALE = 2f
        const val DEFAULT_LINE_HEIGHT_SCALE = 1.4f
        const val MIN_ATTRIBUTION_FONT_SIZE_SP = 8f
        const val MAX_ATTRIBUTION_FONT_SIZE_SP = 30f
        const val DEFAULT_ATTRIBUTION_FONT_SIZE_SP = 12f

        fun defaultAttributionFontSize(fontSizeSp: Float): Float =
            (fontSizeSp - 2f).coerceAtLeast(MIN_ATTRIBUTION_FONT_SIZE_SP)
    }
}
