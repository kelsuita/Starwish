package com.kelsuita.starswish

import com.kelsuita.starswish.data.SentenceQuote
import com.kelsuita.starswish.data.parseBehindTheQuotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BehindTheQuotesTest {
    @Test
    fun readsTheQuoteAndSpeaker() {
        assertEquals(
            SentenceQuote(
                text = "Stay hungry, stay foolish.",
                author = "Steve Jobs",
                source = null,
            ),
            parseBehindTheQuotes(
                """{"items":[{"title":"Stay hungry, stay foolish.","speaker":{"name":"Steve Jobs"}}]}""",
            ),
        )
    }

    @Test
    fun acceptsAQuoteWithoutASpeaker() {
        assertEquals(
            SentenceQuote("The journey is the reward.", null, null),
            parseBehindTheQuotes("""{"items":[{"title":"The journey is the reward."}]}"""),
        )
    }

    @Test
    fun rejectsAnEmptyListOrTitle() {
        assertNull(parseBehindTheQuotes("""{"items":[]}"""))
        assertNull(parseBehindTheQuotes("""{"items":[{"title":"   "}]}"""))
        assertNull(parseBehindTheQuotes("not json"))
    }
}