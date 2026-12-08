package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppFontsTest {
    @Test fun snapsRawRangeOntoHundredStepLadder() {
        assertEquals(100..900, AppFonts.snapWeightRange(100f, 900f))
        assertEquals(300..700, AppFonts.snapWeightRange(300f, 700f))
        assertEquals(400..700, AppFonts.snapWeightRange(350f, 750f))
        assertEquals(500..900, AppFonts.snapWeightRange(500f, 900f))
    }

    @Test fun rangeWithoutAStepHasNoSlider() {
        assertNull(AppFonts.snapWeightRange(300f, 350f))
        assertNull(AppFonts.snapWeightRange(400f, 400f))
        assertNull(AppFonts.snapWeightRange(Float.NaN, 700f))
    }

    @Test fun normalizeWeightStillRoundsToTheNearestHundred() {
        assertEquals(100, AppFonts.normalizeWeight(50))
        assertEquals(400, AppFonts.normalizeWeight(350))
        assertEquals(900, AppFonts.normalizeWeight(950))
        assertEquals(900, AppFonts.normalizeWeight(5000))
    }
}