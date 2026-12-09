package com.kelsuita.starswish

import com.kelsuita.starswish.data.FavoriteCopyScope
import com.kelsuita.starswish.data.FavoriteQuote
import com.kelsuita.starswish.data.copyText
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteQuoteTest {
    private val quote = FavoriteQuote(
        text = "睡起觉微寒",
        author = "李清照",
        source = "浣溪沙",
        translation = "Waking from sleep, a slight chill",
    )

    @Test
    fun bodyScopeKeepsOnlyTheSentence() {
        assertEquals("睡起觉微寒", quote.copyText(FavoriteCopyScope.BODY, "李清照 · 浣溪沙"))
    }

    @Test
    fun bodyTranslationScopeDropsTheAttribution() {
        assertEquals(
            "睡起觉微寒\nWaking from sleep, a slight chill",
            quote.copyText(FavoriteCopyScope.BODY_TRANSLATION, "李清照 · 浣溪沙"),
        )
    }

    @Test
    fun fullScopeAppendsTranslationAndAttribution() {
        assertEquals(
            "睡起觉微寒\nWaking from sleep, a slight chill\n李清照 · 浣溪沙",
            quote.copyText(FavoriteCopyScope.FULL, "李清照 · 浣溪沙"),
        )
    }

    @Test
    fun fullScopeSkipsMissingParts() {
        val bare = FavoriteQuote(text = "睡起觉微寒")
        assertEquals("睡起觉微寒", bare.copyText(FavoriteCopyScope.FULL))
        assertEquals("睡起觉微寒", bare.copyText(FavoriteCopyScope.BODY_TRANSLATION))
    }

    @Test
    fun duplicateTranslationIsNotRepeated() {
        val echoed = FavoriteQuote(text = "梅花鬓上残", translation = "梅花鬓上残")
        assertEquals("梅花鬓上残", echoed.copyText(FavoriteCopyScope.BODY_TRANSLATION))
    }
}