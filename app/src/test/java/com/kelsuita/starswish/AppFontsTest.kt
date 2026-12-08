package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppFontsTest {
    @Test fun keepsTheFontsRawWeightRange() {
        assertEquals(100..900, AppFonts.continuousWeightRange(100f, 900f))
        assertEquals(300..700, AppFonts.continuousWeightRange(300f, 700f))
        assertEquals(350..750, AppFonts.continuousWeightRange(350f, 750f))
        assertEquals(301..700, AppFonts.continuousWeightRange(300.2f, 700.8f))
        assertEquals(500..900, AppFonts.continuousWeightRange(500f, 900f))
    }

    @Test fun rangeWithoutAnIntegerStepHasNoSlider() {
        assertNull(AppFonts.continuousWeightRange(300.2f, 300.8f))
        assertNull(AppFonts.continuousWeightRange(400f, 400f))
        assertNull(AppFonts.continuousWeightRange(Float.NaN, 700f))
    }

    @Test fun normalizeWeightKeepsAnyInteger() {
        assertEquals(100, AppFonts.normalizeWeight(50))
        assertEquals(350, AppFonts.normalizeWeight(350))
        assertEquals(437, AppFonts.normalizeWeight(437))
        assertEquals(900, AppFonts.normalizeWeight(950))
        assertEquals(900, AppFonts.normalizeWeight(5000))
    }

    @Test fun nearestStandardWeightUsesOnlyNotoFaces() {
        assertEquals(400, AppFonts.nearestStandardWeight(AppFonts.NOTO_SERIF, 437))
        assertEquals(500, AppFonts.nearestStandardWeight(AppFonts.NOTO_SERIF, 600))
        assertEquals(700, AppFonts.nearestStandardWeight(AppFonts.NOTO_SERIF, 800))
        assertEquals(900, AppFonts.nearestStandardWeight(AppFonts.NOTO_SERIF, 900))
    }

    @Test fun nearestStandardWeightRoundsForVariableFonts() {
        assertEquals(400, AppFonts.nearestStandardWeight(AppFonts.CUSTOM, 437))
        assertEquals(500, AppFonts.nearestStandardWeight(AppFonts.CUSTOM, 450))
        assertEquals(900, AppFonts.nearestStandardWeight(AppFonts.CUSTOM, 850))
    }
}