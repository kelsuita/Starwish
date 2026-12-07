package com.kelsuita.starswish

import com.kelsuita.starswish.data.HitokotoSentenceTypeCodes
import com.kelsuita.starswish.data.QuoteSentenceTypes
import com.kelsuita.starswish.data.hitokotoUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteSentenceTypesTest {
    @Test
    fun allCategoriesLeaveOutTheTypeParameter() {
        assertEquals("https://v1.hitokoto.cn/", hitokotoUrl(QuoteSentenceTypes()))
    }

    @Test
    fun chosenCategoriesAreSentInDocumentedOrder() {
        val types = QuoteSentenceTypes(all = false, selected = setOf("d", "a"))
        assertEquals("https://v1.hitokoto.cn/?c=a&c=d", hitokotoUrl(types))
    }

    @Test
    fun togglingNeverDropsTheLastCategory() {
        val one = QuoteSentenceTypes(all = false, selected = setOf("a"))
        assertEquals(one, one.toggled("a"))
    }

    @Test
    fun unknownStoredCategoriesNormalizeBackToAll() {
        val stale = QuoteSentenceTypes(all = false, selected = setOf("z"))
        assertEquals(QuoteSentenceTypes(), stale.normalized())
    }

    @Test
    fun everyCategoryIsCheckedWhileAllIsActive() {
        val all = QuoteSentenceTypes()
        assertTrue(all.isSelected("a"))
        assertTrue(all.isSelected("l"))
    }

    @Test
    fun uncheckingOneFromAllKeepsTheRest() {
        val next = QuoteSentenceTypes().toggled("a")
        assertFalse(next.all)
        assertEquals(HitokotoSentenceTypeCodes - "a", next.selected)
    }

    @Test
    fun tappingAllAgainLeavesOnlyTheFirstType() {
        val first = QuoteSentenceTypes().toggledAll()
        assertFalse(first.all)
        assertEquals(setOf("a"), first.selected)
    }

    @Test
    fun tappingAllFromASubsetSelectsEveryType() {
        val subset = QuoteSentenceTypes(all = false, selected = setOf("d"))
        assertTrue(subset.toggledAll().all)
    }

    @Test
    fun selectingEveryTypeTurnsAllBackOn() {
        val almost = QuoteSentenceTypes(all = false, selected = HitokotoSentenceTypeCodes - "l")
        val all = almost.toggled("l")
        assertTrue(all.all)
        assertEquals(emptySet<String>(), all.selected)
    }

    @Test
    fun aStoredFullSetNormalizesToAll() {
        assertEquals(
            QuoteSentenceTypes(),
            QuoteSentenceTypes(all = false, selected = HitokotoSentenceTypeCodes).normalized(),
        )
    }
}