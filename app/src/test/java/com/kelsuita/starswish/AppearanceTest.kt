package com.kelsuita.starswish

import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.KEY_COLOR_COUNT
import com.kelsuita.starswish.data.KEY_COLOR_LABELS
import com.kelsuita.starswish.data.KEY_COLOR_VALUES
import com.kelsuita.starswish.data.migrateLegacyAccent
import com.kelsuita.starswish.data.migratedAccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.kelsuita.starswish.data.withMonet
import org.junit.Test

class AppearanceTest {
    @Test fun fixedColorsRemainSelectableWithoutWallpaperSupport() {
        assertEquals(1, Appearance().withMonet(true, false).keyColorIndex)
        assertEquals(0, Appearance().withMonet(true, true).keyColorIndex)
        val old = Appearance(monetEnabled = true, keyColorIndex = 4)
        assertEquals(4, old.withMonet(true, false).keyColorIndex)
        assertEquals(false, old.withMonet(false, false).monetEnabled)
    }

    @Test
    fun `demo key colours list seven entries`() {
        assertEquals(7, KEY_COLOR_COUNT)
        assertEquals(KEY_COLOR_COUNT, KEY_COLOR_VALUES.size)
        assertEquals(KEY_COLOR_COUNT, KEY_COLOR_LABELS.size)
    }

    @Test
    fun `legacy accent choices map to monet switch and key colour`() {
        assertEquals(false to 0, migrateLegacyAccent(0))
        assertEquals(true to 0, migrateLegacyAccent(1))
        assertEquals(true to 1, migrateLegacyAccent(2))
        assertEquals(true to 2, migrateLegacyAccent(3))
        assertEquals(true to 5, migrateLegacyAccent(4))
        assertEquals(true to 3, migrateLegacyAccent(5))
    }

    @Test
    fun `old backups migrate their accent and new selections stay untouched`() {
        val old = Appearance(accentIndex = 4).migratedAccent()
        assertTrue(old.monetEnabled)
        assertEquals(5, old.keyColorIndex)
        assertEquals(0, old.accentIndex)

        val fresh = Appearance(monetEnabled = false, keyColorIndex = 0).migratedAccent()
        assertFalse(fresh.monetEnabled)
        assertEquals(0, fresh.keyColorIndex)

        val seeded = Appearance(monetEnabled = true, keyColorIndex = 7).migratedAccent()
        assertTrue(seeded.monetEnabled)
        assertEquals(7, seeded.keyColorIndex)
    }
}
