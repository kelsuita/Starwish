package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.QuoteLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class QuoteLanguageTest {
    @Test
    fun followsTheAppLanguageByDefault() {
        assertEquals(
            QuoteLanguage.SIMPLIFIED_CHINESE,
            QuoteLanguage.forAppLanguage(AppLanguage.SimplifiedChinese),
        )
        assertEquals(
            QuoteLanguage.TRADITIONAL_CHINESE,
            QuoteLanguage.forAppLanguage(AppLanguage.TraditionalChinese),
        )
        assertEquals(QuoteLanguage.ENGLISH, QuoteLanguage.forAppLanguage(AppLanguage.English))
        assertEquals(QuoteLanguage.JAPANESE, QuoteLanguage.forAppLanguage(AppLanguage.Japanese))
    }

    @Test
    fun usesTheCodesTheSiteAccepts() {
        assertEquals("cn", QuoteLanguage.SIMPLIFIED_CHINESE.apiCode)
        assertEquals("tw", QuoteLanguage.TRADITIONAL_CHINESE.apiCode)
        assertEquals("en", QuoteLanguage.ENGLISH.apiCode)
        assertEquals("jp", QuoteLanguage.JAPANESE.apiCode)
    }
}