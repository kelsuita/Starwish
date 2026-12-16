package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.Languages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageTest {
    @Test
    fun `the picker offers only system, simplified chinese and english`() {
        assertEquals(
            listOf(AppLanguage.FollowSystem, AppLanguage.SimplifiedChinese, AppLanguage.English),
            AppLanguage.selectable,
        )
    }

    @Test
    fun `enum positions stay stable for stored choices and old backups`() {
        assertEquals(0, AppLanguage.FollowSystem.ordinal)
        assertEquals(1, AppLanguage.SimplifiedChinese.ordinal)
        assertEquals(2, AppLanguage.TraditionalChinese.ordinal)
        assertEquals(3, AppLanguage.English.ordinal)
        assertEquals(4, AppLanguage.Japanese.ordinal)
    }

    @Test
    fun `paused languages resolve to english`() {
        assertEquals(AppLanguage.English, Languages.resolve(AppLanguage.TraditionalChinese))
        assertEquals(AppLanguage.English, Languages.resolve(AppLanguage.Japanese))
        assertEquals(AppLanguage.SimplifiedChinese, Languages.resolve(AppLanguage.SimplifiedChinese))
        assertEquals(AppLanguage.English, Languages.resolve(AppLanguage.English))
    }

    @Test
    fun `a stored paused language is coerced back to english`() {
        try {
            Languages.set(AppLanguage.Japanese)
            assertEquals(AppLanguage.English, Languages.choice)
            assertEquals(AppLanguage.English, Languages.current)
            Languages.set(AppLanguage.TraditionalChinese)
            assertEquals(AppLanguage.English, Languages.choice)
            assertFalse(Languages.current in setOf(AppLanguage.TraditionalChinese, AppLanguage.Japanese))
        } finally {
            Languages.set(AppLanguage.English)
        }
        assertTrue(AppLanguage.selectable.none { it == AppLanguage.Japanese || it == AppLanguage.TraditionalChinese })
    }
}
