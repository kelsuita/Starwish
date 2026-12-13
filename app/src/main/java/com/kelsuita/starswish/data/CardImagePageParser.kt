package com.kelsuita.starswish.data

/**
 * Finds the card image behind a normal web page.
 *
 * Card-face sites publish a page per card rather than a direct image link, so the loader has to
 * read the page and pick the picture. The order follows how sites mark their main artwork:
 *
 * 1. `data-full-preview` — the high-resolution picture next to a smaller thumbnail;
 * 2. a `<link rel="preload" as="image">` — the image the page itself loads first, which is
 *    normally the hero card at card ratio;
 * 3. `og:image` / `twitter:image` — the share card, often a wider banner with branding;
 * 4. the first `<img>` whose class names a preview or face;
 * 5. the first `<img>` at all.
 *
 * Everything here is pure Kotlin so the unit tests can feed it real page snippets.
 */
object CardImagePageParser {

    /** True when the response is a page rather than an image (Content-Type or a leading `<`). */
    fun looksLikeHtml(contentType: String?, bytes: ByteArray): Boolean {
        val type = contentType?.lowercase().orEmpty()
        if (type.startsWith("text/html") || type.startsWith("application/xhtml")) return true
        if (type.startsWith("image/")) return false
        val first = bytes.firstOrNull { !it.toInt().toChar().isWhitespace() } ?: return false
        return first == '<'.code.toByte()
    }

    /** The absolute URL of the main image, or null when the page names none. */
    fun extractImageUrl(html: String, pageUrl: String): String? {
        val candidates = buildList {
            // The page's own hero artwork first: a share banner is often 1.9:1 with branding,
            // while `data-full-preview` / the preloaded hero is the card itself at card ratio.
            addAll(regex(html, """data-full-preview\s*=\s*["']([^"']+)"""))
            addAll(preloadImage(html))
            addAll(metaImage(html, "og:image"))
            addAll(metaImage(html, "twitter:image"))
            addAll(imgWithClass(html))
            addAll(regex(html, """<img[^>]*?\ssrc\s*=\s*["']([^"']+)"""))
        }
        return candidates.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("data:", ignoreCase = true) }
            .filter { !it.contains(".svg", ignoreCase = true) }
            .mapNotNull { resolve(pageUrl, it) }
            .firstOrNull()
    }

    /** Resolves a relative, protocol-relative or absolute reference against [pageUrl]. */
    fun resolveUrl(pageUrl: String, candidate: String): String? = resolve(pageUrl, candidate)

    private fun resolve(pageUrl: String, candidate: String): String? {
        val cleaned = candidate.trim().replace("&amp;", "&")
        if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) return cleaned
        if (cleaned.startsWith("//")) return "https:$cleaned"
        val base = runCatching { java.net.URI(pageUrl) }.getOrNull() ?: return null
        val scheme = base.scheme ?: "https"
        val authority = base.rawAuthority ?: return null
        if (cleaned.startsWith("/")) return "$scheme://$authority$cleaned"
        val path = base.path.orEmpty()
        val directory = path.substringBeforeLast('/', "")
        return "$scheme://$authority$directory/$cleaned"
    }

    private fun metaImage(html: String, name: String): List<String> {
        val quoted = Regex.escape(name)
        return regex(html, """<meta[^>]*?(?:property|name)\s*=\s*["']$quoted["'][^>]*?\scontent\s*=\s*["']([^"']+)""") +
            regex(html, """<meta[^>]*?\scontent\s*=\s*["']([^"']+)["'][^>]*?(?:property|name)\s*=\s*["']$quoted["']""")
    }

    private fun preloadImage(html: String): List<String> =
        regex(html, """<link[^>]*?\sas\s*=\s*["']image["'][^>]*?\shref\s*=\s*["']([^"']+)""") +
            regex(html, """<link[^>]*?\shref\s*=\s*["']([^"']+)["'][^>]*?\sas\s*=\s*["']image["']""")

    private fun imgWithClass(html: String): List<String> =
        regex(html, """<img[^>]*?\sclass\s*=\s*["'][^"']*(?:preview|face)[^"']*["'][^>]*?\ssrc\s*=\s*["']([^"']+)""") +
            regex(html, """<img[^>]*?\ssrc\s*=\s*["']([^"']+)["'][^>]*?\sclass\s*=\s*["'][^"']*(?:preview|face)[^"']*["']""")

    private fun regex(html: String, pattern: String): List<String> =
        runCatching { Regex(pattern, RegexOption.IGNORE_CASE).findAll(html).map { it.groupValues[1] }.toList() }
            .getOrDefault(emptyList())
}
