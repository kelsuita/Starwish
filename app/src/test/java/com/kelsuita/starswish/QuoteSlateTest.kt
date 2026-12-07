package com.kelsuita.starswish

import com.kelsuita.starswish.data.SentenceQuote
import com.kelsuita.starswish.data.parseQuoteSlate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuoteSlateTest {
    @Test
    fun readsTheQuoteAndAuthor() {
        assertEquals(
            SentenceQuote(
                text = "Every strike brings me closer to the next home run.",
                author = "Babe Ruth",
                source = null,
            ),
            parseQuoteSlate(
                """{"id":498,"quote":"Every strike brings me closer to the next home run.","author":"Babe Ruth","length":51,"tags":["wisdom"]}""",
            ),
        )
    }

    @Test
    fun trimsWhitespaceAndAcceptsAMissingAuthor() {
        assertEquals(
            SentenceQuote("  All great achievements require time.  ".trim(), null, null),
            parseQuoteSlate("""{"quote":"  All great achievements require time.  "}"""),
        )
    }

    @Test
    fun rejectsAnEmptyOrMalformedQuote() {
        assertNull(parseQuoteSlate("""{"quote":"   ","author":"Someone"}"""))
        assertNull(parseQuoteSlate("""{"author":"Someone"}"""))
        assertNull(parseQuoteSlate("not json"))
    }
}