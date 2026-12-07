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

    /** Falls back to the home banner when a stored or imported value has both spots off. */
    fun normalized(): QuotePlacement = if (anySelected) this else copy(showOnHome = true)
}