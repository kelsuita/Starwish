package com.kelsuita.starswish

import com.kelsuita.starswish.data.SentenceQuote
import com.kelsuita.starswish.data.parseIcibaDaily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IcibaDailyTest {
    @Test
    fun readsTheEnglishSentenceAndItsChineseTranslation() {
        assertEquals(
            SentenceQuote(
                text = "Having a calm smile to face with being disdained indicates kind of confidence.",
                author = null,
                source = null,
                translation = "被轻蔑的时候能平静一笑，这是一种自信。",
            ),
            parseIcibaDaily(
                """{"errno":0,"errmsg":"","data":{"content":"Having a calm smile to face with being disdained indicates kind of confidence.","note":"被轻蔑的时候能平静一笑，这是一种自信。","caption":"词霸每日一句"}}""",
            ),
        )
    }

    @Test
    fun dropsATranslationIdenticalToTheSentence() {
        assertEquals(
            SentenceQuote("Same line", null, null, null),
            parseIcibaDaily("""{"errno":0,"data":{"content":"Same line","note":"Same line"}}"""),
        )
    }

    @Test
    fun rejectsFailuresAndMissingContent() {
        assertNull(parseIcibaDaily("""{"errno":1000,"errmsg":"failed"}"""))
        assertNull(parseIcibaDaily("""{"errno":0,"data":{"note":"only a note"}}"""))
        assertNull(parseIcibaDaily("""{"errno":0,"data":{"content":"   "}}"""))
        assertNull(parseIcibaDaily("not json"))
    }
}