package com.kelsuita.starswish

import com.kelsuita.starswish.data.QuoteSentenceTypes
import com.kelsuita.starswish.data.hitokotoUrl
import org.junit.Assert.assertEquals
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
}