package com.kelsuita.starswish

import com.kelsuita.starswish.data.CardImagePageParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardImagePageTest {
    @Test
    fun `preloaded hero artwork wins over the share banner`() {
        val html = """
            <html><head>
            <link rel="preload" as="image" href="/img/cards/HmE0uHrbQG/v1/w1536.webp" fetchPriority="high"/>
            <meta property="og:image" content="https://cardart.cc/img/cards/HmE0uHrbQG/v1/og2.jpg"/>
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://cardart.cc/img/cards/HmE0uHrbQG/v1/w1536.webp",
            CardImagePageParser.extractImageUrl(html, "https://cardart.cc/c/HmE0uHrbQG"),
        )
    }

    @Test
    fun `full preview attribute beats the small thumbnail next to it`() {
        val html = """
            <div class="card-preview-stage" data-card-preview>
                <div class="card-preview-solid">
                    <img class="card-preview-face" style="width: 666px; aspect-ratio: 1720 / 1084"
                        src="/uploads/cards/previews/1d6e34b5-480.webp"
                        data-full-preview="/uploads/cards/previews/1d6e34b5-960.webp"
                        alt="万事达人民币借记卡" fetchpriority="high">
                </div>
            </div>
        """.trimIndent()
        assertEquals(
            "https://cardfacedb.com/uploads/cards/previews/1d6e34b5-960.webp",
            CardImagePageParser.extractImageUrl(html, "https://cardfacedb.com/card/445"),
        )
    }

    @Test
    fun `meta content first also works`() {
        val html = """<meta content="//cdn.example.com/card.png" name="twitter:image">"""
        assertEquals(
            "https://cdn.example.com/card.png",
            CardImagePageParser.extractImageUrl(html, "https://example.com/card/1"),
        )
    }

    @Test
    fun `preload image is used when there is no meta image`() {
        val html = """<link rel="preload" as="image" href="/img/cards/abc/v1/w1536.webp">"""
        assertEquals(
            "https://cardart.cc/img/cards/abc/v1/w1536.webp",
            CardImagePageParser.extractImageUrl(html, "https://cardart.cc/c/abc"),
        )
    }

    @Test
    fun `a page without an image yields nothing`() {
        assertNull(CardImagePageParser.extractImageUrl("<html><body>No art</body></html>", "https://example.com"))
    }

    @Test
    fun `relative links resolve against the page path`() {
        assertEquals(
            "https://example.com/card/face.png",
            CardImagePageParser.resolveUrl("https://example.com/card/445", "face.png"),
        )
        assertEquals(
            "https://example.com/face.png",
            CardImagePageParser.resolveUrl("https://example.com/card/445", "/face.png"),
        )
        assertEquals(
            "https://cdn.example.com/a.png",
            CardImagePageParser.resolveUrl("https://example.com/card/445", "//cdn.example.com/a.png"),
        )
    }

    @Test
    fun `html is detected from the content type or the first byte`() {
        assertTrue(CardImagePageParser.looksLikeHtml("text/html; charset=utf-8", ByteArray(0)))
        assertTrue(CardImagePageParser.looksLikeHtml(null, "  <!DOCTYPE html>".toByteArray()))
        assertFalse(CardImagePageParser.looksLikeHtml("image/webp", byteArrayOf(0x52, 0x49, 0x46, 0x46)))
    }
}
