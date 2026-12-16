package com.kelsuita.starswish.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Blank is valid (no image); anything else must be a plain http(s) link. Kept outside the object so
 * backup validation and storage checks never touch the image loader or its Android caches.
 */
fun isSupportedCardImageUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return true
    if (trimmed.length > AccountCardImages.MAX_URL_LENGTH) return false
    return trimmed.startsWith("http://") || trimmed.startsWith("https://")
}

/**
 * Account card-face images.
 *
 * The user only supplies a link. The bitmap is downloaded once, sampled down to a card-sized
 * width and kept in app-private storage keyed by the URL, so the account card keeps its face
 * offline and after a restart. Nothing is written outside the app sandbox, and deleting the last
 * account that uses a link deletes its file too.
 */
object AccountCardImages {
    const val MAX_URL_LENGTH = 2048
    private const val MAX_BYTES = 8L * 1024L * 1024L
    private const val MAX_RESTORE_BYTES = 16 * 1024 * 1024
    private const val MAX_WIDTH_PX = 1200
    private const val DIR_NAME = "card_images"
    // A desktop-ish UA and a Referer on the image request: several card sites reject the default
    // OkHttp agent or hot-link protection without one.
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        // A stalled server must not hold the loader forever even when nothing cancels it.
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** Small enough to hold a screenful of accounts; decoding is the expensive part. */
    private val memory = LruCache<String, Bitmap>(6)

    /** Blank is valid (no image); anything else must be a plain http(s) link. */
    fun isSupported(url: String): Boolean = isSupportedCardImageUrl(url)

    /**
     * Returns the bitmap for [url], downloading it when [persist] is set. Previews pass
     * `persist = false` so browsing links does not litter the cache before the user saves.
     */
    suspend fun load(context: Context, url: String, persist: Boolean = true, widthPx: Int = MAX_WIDTH_PX): Bitmap? =
        withContext(Dispatchers.IO) {
            val key = url.trim()
            if (!isSupported(key) || key.isEmpty()) return@withContext null
            val file = fileFor(context, key)
            val memo = memory.get(key)?.takeIf { !it.isRecycled }
            if (persist) {
                // The preview decoded this URL with `persist = false`, so saving finds it in memory
                // without a file; write the file here instead of handing the bitmap straight back.
                if (memo != null) {
                    if (!file.exists()) writeAtomically(file, memo)
                    return@withContext memo
                }
                if (file.exists()) {
                    decode(file.readBytes(), widthPx)?.let { fromDisk ->
                        memory.put(key, fromDisk)
                        return@withContext fromDisk
                    }
                }
            } else if (memo != null) {
                return@withContext memo
            }
            val downloaded = download(key, widthPx) ?: return@withContext null
            if (persist) writeAtomically(file, downloaded)
            memory.put(key, downloaded)
            downloaded
        }

    /** Used by the save action: makes sure the file exists before the URL is stored. */
    suspend fun ensure(context: Context, url: String): Boolean = load(context, url, persist = true) != null

    /** Drops both the file and the decoded copy; safe when the URL is unknown. */
    fun delete(context: Context, url: String) {
        val key = url.trim()
        if (key.isEmpty()) return
        memory.remove(key)
        runCatching { fileFor(context, key).delete() }
    }

    /** Stable file name for [url] inside archives and the private card-image folder. */
    internal fun fileNameFor(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    /** The cached file for [url], or null when it has not been downloaded yet. */
    internal fun storedFile(context: Context, url: String): File? {
        val key = url.trim()
        if (key.isEmpty() || !isSupported(key)) return null
        return fileFor(context, key).takeIf { it.isFile }
    }

    /** Restores a card image from a backup archive, replacing any cached copy. */
    internal fun restore(context: Context, url: String, source: File) {
        val key = url.trim()
        if (key.isEmpty() || !isSupported(key) || source.length() !in 1..MAX_RESTORE_BYTES.toLong()) throw java.io.IOException("Invalid attachment")
        val file = fileFor(context, key)
        val temp = File.createTempFile(file.name, ".tmp", file.parentFile)
        try {
            source.copyTo(temp, overwrite = true)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0)
            val options = BitmapFactory.Options().apply {
                while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 512) inSampleSize *= 2
            }
            requireNotNull(BitmapFactory.decodeFile(temp.path, options)).recycle()
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            memory.remove(key)
        } finally {
            temp.delete()
        }
    }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun fileFor(context: Context, url: String): File = File(dir(context), fileNameFor(url))

    private suspend fun download(url: String, widthPx: Int): Bitmap? = runCatching {
        val page = fetch(url) ?: return@runCatching null
        if (CardImagePageParser.looksLikeHtml(page.contentType, page.bytes)) {
            // Card-face sites publish one page per card, so read the page and follow the picture it
            // marks as its main artwork. One hop only: the extracted link is fetched as an image.
            val imageUrl = CardImagePageParser.extractImageUrl(
                page.bytes.toString(Charsets.UTF_8),
                page.finalUrl,
            ) ?: return@runCatching null
            val image = fetch(imageUrl, referer = page.finalUrl) ?: return@runCatching null
            if (CardImagePageParser.looksLikeHtml(image.contentType, image.bytes)) return@runCatching null
            decode(image.bytes, widthPx)
        } else {
            decode(page.bytes, widthPx)
        }
    }.getOrNull()

    private suspend fun fetch(url: String, referer: String? = null): Fetched? = runCatching {
        // runInterruptible answers cancellation with a thread interrupt, which the blocking OkHttp
        // read reports as an IOException; leaving the page no longer keeps the transfer running.
        runInterruptible {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "image/avif,image/webp,image/png,image/*;q=0.9,text/html;q=0.8,*/*;q=0.5")
                .apply { if (referer != null) header("Referer", referer) }
                .build()
            // The label matters: an unlabelled return@use inside the stream loop would only leave
            // the inner lambda, and the oversized buffer would still be handed back as a valid fetch.
            client.newCall(request).execute().use response@{ response ->
                if (!response.isSuccessful) return@response null
                val body = response.body ?: return@response null
                if (body.contentLength() > MAX_BYTES) return@response null
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                body.byteStream().use { stream ->
                    while (true) {
                        val read = stream.read(chunk)
                        if (read < 0) break
                        buffer.write(chunk, 0, read)
                        if (buffer.size() > MAX_BYTES) return@response null
                    }
                }
                Fetched(buffer.toByteArray(), body.contentType()?.toString(), response.request.url.toString())
            }
        }
    }.getOrNull()

    private data class Fetched(val bytes: ByteArray, val contentType: String?, val finalUrl: String)

    /** Two-pass decode: read the bounds, pick a power-of-two sample, then decode the pixels. */
    private fun decode(bytes: ByteArray, widthPx: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= widthPx) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }.getOrNull()

    private fun writeAtomically(file: File, bitmap: Bitmap) {
        // A unique temp name per call: two concurrent saves of the same card must not share one
        // .tmp file and interleave their PNG bytes.
        val temp = File.createTempFile(file.name, ".tmp", file.parentFile)
        runCatching {
            temp.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            if (!temp.renameTo(file)) {
                file.delete()
                if (!temp.renameTo(file)) temp.delete()
            }
        }.onFailure { temp.delete() }
    }
}
