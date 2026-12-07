package com.kelsuita.starswish.data

import kotlinx.serialization.Serializable

/**
 * Where the quote card is allowed to appear. Both spots can be on at once, but at least one must
 * stay on so an enabled quote is never invisible.
 */
@Serializable
data class QuotePlacement(
    val showOnHome: Boolean = true,
    val showOnSettingsTop: Boolean = false,
) {
    val anySelected: Boolean get() = showOnHome || showOnSettingsTop

    /** True only when both spots are on, which is the menu's "全部选择" state. */
    val all: Boolean get() = showOnHome && showOnSettingsTop

    /** Falls back to the home banner when a stored or imported value has both spots off. */
    fun normalized(): QuotePlacement = if (anySelected) this else copy(showOnHome = true)

    /** Unchecks the home spot while both are on, or refuses to remove the last spot. */
    fun toggledHome(): QuotePlacement {
        if (all) return QuotePlacement(showOnHome = false, showOnSettingsTop = true)
        return if (showOnHome) this else copy(showOnHome = true)
    }

    /** Unchecks the settings spot while both are on, or refuses to remove the last spot. */
    fun toggledSettings(): QuotePlacement {
        if (all) return QuotePlacement(showOnHome = true, showOnSettingsTop = false)
        return if (showOnSettingsTop) this else copy(showOnSettingsTop = true)
    }

    /** Toggles "全部选择"; turning it off leaves the home spot selected. */
    fun toggledAll(): QuotePlacement =
        if (all) QuotePlacement(showOnHome = true, showOnSettingsTop = false)
        else QuotePlacement(showOnHome = true, showOnSettingsTop = true)
}