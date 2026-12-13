package com.kelsuita.starswish

import com.kelsuita.starswish.data.isSupportedCardImageUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardImageUrlTest {
    @Test
    fun `blank means no image`() {
        assertTrue(isSupportedCardImageUrl(""))
        assertTrue(isSupportedCardImageUrl("   "))
    }

    @Test
    fun `only plain http and https links are accepted`() {
        assertTrue(isSupportedCardImageUrl("https://example.com/card.png"))
        assertTrue(isSupportedCardImageUrl("http://example.com/card.jpg"))
        assertTrue(isSupportedCardImageUrl("  https://example.com/card.png  "))
        assertFalse(isSupportedCardImageUrl("ftp://example.com/card.png"))
        assertFalse(isSupportedCardImageUrl("file:///sdcard/card.png"))
        assertFalse(isSupportedCardImageUrl("card.png"))
        assertFalse(isSupportedCardImageUrl("javascript:alert(1)"))
    }

    @Test
    fun `links are length capped`() {
        val longest = "https://example.com/" + "a".repeat(2048 - "https://example.com/".length)
        assertTrue(isSupportedCardImageUrl(longest))
        assertFalse(isSupportedCardImageUrl(longest + "a"))
    }
}
