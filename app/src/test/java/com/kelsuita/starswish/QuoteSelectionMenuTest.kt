package com.kelsuita.starswish

import com.kelsuita.starswish.data.QuotePlacement
import com.kelsuita.starswish.data.QuoteStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteSelectionMenuTest {
    @Test
    fun placementAllUnchecksOnlyTheTappedSpot() {
        val all = QuotePlacement(showOnHome = true, showOnSettingsTop = true)
        assertTrue(all.all)
        assertEquals(
            QuotePlacement(showOnHome = false, showOnSettingsTop = true),
            all.toggledHome(),
        )
        assertEquals(
            QuotePlacement(showOnHome = true, showOnSettingsTop = false),
            all.toggledSettings(),
        )
    }

    @Test
    fun placementRefusesToRemoveTheLastSpot() {
        val homeOnly = QuotePlacement(showOnHome = true, showOnSettingsTop = false)
        assertEquals(homeOnly, homeOnly.toggledHome())
        val settingsOnly = QuotePlacement(showOnHome = false, showOnSettingsTop = true)
        assertEquals(settingsOnly, settingsOnly.toggledSettings())
    }

    @Test
    fun placementSelectingBothTurnsAllOn() {
        assertTrue(QuotePlacement(showOnHome = true, showOnSettingsTop = false).toggledSettings().all)
        assertTrue(QuotePlacement(showOnHome = false, showOnSettingsTop = true).toggledHome().all)
    }

    @Test
    fun placementTappingAllAgainLeavesHome() {
        val next = QuotePlacement(showOnHome = true, showOnSettingsTop = true).toggledAll()
        assertEquals(QuotePlacement(showOnHome = true, showOnSettingsTop = false), next)
    }

    @Test
    fun placementTappingAllFromOneSpotSelectsBoth() {
        assertTrue(QuotePlacement(showOnHome = true, showOnSettingsTop = false).toggledAll().all)
    }

    @Test
    fun attributionAllUnchecksOnlyTheTappedPart() {
        val all = QuoteStyle(showAuthor = true, showSource = true)
        assertTrue(all.allAttribution)
        assertEquals(
            QuoteStyle(showAuthor = false, showSource = true),
            all.toggledAttributionAuthor(),
        )
        assertEquals(
            QuoteStyle(showAuthor = true, showSource = false),
            all.toggledAttributionSource(),
        )
    }

    @Test
    fun attributionCanBeClearedCompletely() {
        assertEquals(
            QuoteStyle(),
            QuoteStyle(showAuthor = true, showSource = false).toggledAttributionAuthor(),
        )
        assertEquals(
            QuoteStyle(),
            QuoteStyle(showAuthor = false, showSource = true).toggledAttributionSource(),
        )
    }

    @Test
    fun attributionTappingAllAgainLeavesAuthor() {
        assertEquals(
            QuoteStyle(showAuthor = true, showSource = false),
            QuoteStyle(showAuthor = true, showSource = true).toggledAllAttribution(),
        )
    }

    @Test
    fun attributionTappingAllFromNoneSelectsBoth() {
        assertTrue(QuoteStyle().toggledAllAttribution().allAttribution)
    }

    @Test
    fun attributionSinglePartIsNotAll() {
        assertFalse(QuoteStyle(showAuthor = true, showSource = false).allAttribution)
        assertFalse(QuoteStyle(showAuthor = false, showSource = true).allAttribution)
    }
}