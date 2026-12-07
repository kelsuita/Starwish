package com.kelsuita.starswish

import org.junit.Assert.assertEquals
import org.junit.Test

class QuoteAttributionTest {
    @Test
    fun chineseWrapsTheSourceInBookMarks() {
        assertEquals(
            "—— 苏东坡《前赤壁赋》",
            quoteAttribution("苏东坡", "前赤壁赋", showAuthor = true, showSource = true, chinese = true),
        )
    }

    @Test
    fun chineseDoesNotDoubleWrapAnAlreadyMarkedSource() {
        assertEquals(
            "—— 苏东坡《前赤壁赋》",
            quoteAttribution("苏东坡", "《前赤壁赋》", showAuthor = true, showSource = true, chinese = true),
        )
    }

    @Test
    fun englishSeparatesAuthorAndSourceWithAComma() {
        assertEquals(
            "—— su-dongpo, Su Dongpo's Philosophy",
            quoteAttribution(
                "su-dongpo",
                "Su Dongpo's Philosophy",
                showAuthor = true,
                showSource = true,
                chinese = false,
            ),
        )
    }

    @Test
    fun aSinglePartNeedsNoSeparator() {
        assertEquals(
            "—— Sun Tzu",
            quoteAttribution("Sun Tzu", null, showAuthor = true, showSource = true, chinese = false),
        )
        assertEquals(
            "—— Sun Tzu",
            quoteAttribution(null, "Sun Tzu", showAuthor = true, showSource = true, chinese = false),
        )
    }

    @Test
    fun hiddenPartsStayHidden() {
        assertEquals(
            "—— 《前赤壁赋》",
            quoteAttribution("苏东坡", "前赤壁赋", showAuthor = false, showSource = true, chinese = true),
        )
        assertEquals(
            null,
            quoteAttribution("苏东坡", "前赤壁赋", showAuthor = false, showSource = false, chinese = true),
        )
    }
}