package com.kelsuita.starswish.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The app font choices behind 设置 → 主题设置 → 首页 → 自定义字体.
 *
 * [NOTO_SERIF] is not bundled: Noto Serif CJK is ~11 MB per weight, so the weights the UI asks
 * for are downloaded once into the app's own storage the first time the option is selected. [CUSTOM]
 * copies the file the user picked into the app's storage as well, so a document-provider URI that
 * expires or a file the user later deletes cannot break the UI.
 *
 * The family is cached because Compose would otherwise re-read ~45 MB of font files whenever the
 * activity recomposes; the cache key includes each file's length and timestamp so a finished
 * download or an imported file is picked up immediately.
 */
object AppFonts {
    /** Keep the system font. */
    const val FOLLOW_SYSTEM = 0
    /** Noto Serif CJK SC, downloaded on first use. */
    const val NOTO_SERIF = 1
    /** A font file the user picked and copied into the app. */
    const val CUSTOM = 2

    /** The whole app: every Miuix text style gets the family. */
    const val SCOPE_ALL = 0
    /** Only the home banner title gets the family. */
    const val SCOPE_BANNER = 1

    /** Roughly what the four Noto weights weigh, shown before the download starts. */
    const val NOTO_DOWNLOAD_MB = 44

    private const val MIN_FONT_BYTES = 256L * 1024
    private const val MAX_CUSTOM_BYTES = 64L * 1024 * 1024

    /** The Noto Serif CJK SC weights the UI actually asks for, downloaded in this order. */
    private val NotoWeights = listOf(
        "NotoSerifSC-Regular.otf" to FontWeight.Normal,
        "NotoSerifSC-Medium.otf" to FontWeight.Medium,
        "NotoSerifSC-Bold.otf" to FontWeight.Bold,
        "NotoSerifSC-Black.otf" to FontWeight.Black,
    )

    fun directory(context: Context): File = File(context.filesDir, "fonts").apply { mkdirs() }

    private fun notoFiles(context: Context): List<Pair<File, FontWeight>> =
        NotoWeights.map { (name, weight) -> File(directory(context), name) to weight }

    /**
     * Drops half-written downloads. A weight is only renamed into place once the whole file checked
     * out, so a part file is always a leftover from a run that died, never something to resume.
     */
    fun clearPartials(context: Context) {
        directory(context).listFiles { file -> file.name.endsWith(".part") }?.forEach { it.delete() }
    }

    fun customFile(context: Context): File = File(directory(context), "custom-font")

    fun notoDownloaded(context: Context): Boolean = notoFiles(context).all { (file, _) -> isUsable(file) }

    private fun isUsable(file: File): Boolean = file.isFile && file.length() >= MIN_FONT_BYTES

    /** The weights the UI asks for; a variable custom font is instantiated once per entry. */
    private val UiWeights = listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.Bold,
        FontWeight.Black,
    )

    /**
     * The `wght` axis range of a variable font, or null when the file has no such axis.
     *
     * The `fvar` table is read straight out of the file: `android.graphics.fonts.Font.getAxes()`
     * reports an empty array for variable files on some ROMs (it did on the PLZ110), so the
     * platform probe cannot be trusted here.
     */
    private fun wghtRange(file: File): ClosedFloatingPointRange<Float>? = runCatching {
        java.io.RandomAccessFile(file, "r").use { raf ->
            fun u16(at: Long): Int {
                raf.seek(at)
                return (raf.read() shl 8) or raf.read()
            }
            fun u32(at: Long): Long {
                raf.seek(at)
                return (u16(at).toLong() shl 16) or u16(at + 2).toLong()
            }
            fun tag(at: Long): String {
                raf.seek(at)
                return ByteArray(4).also { raf.readFully(it) }.toString(Charsets.US_ASCII)
            }
            if (raf.length() < 12) return@use null
            val tableCount = u16(4)
            var fvar = -1L
            for (i in 0 until tableCount) {
                val entry = 12L + i * 16
                if (tag(entry) == "fvar") fvar = u32(entry + 8)
            }
            if (fvar < 0) return@use null
            // fvar header: version(4) axesArrayOffset(2) countSizePairs(2) axisCount(2) axisSize(2) ...
            val axesOffset = u16(fvar + 4).toLong()
            val axisCount = u16(fvar + 8)
            val axisSize = u16(fvar + 10)
            for (i in 0 until axisCount) {
                // Axis record: tag(4) min(4) default(4) max(4) flags(2) nameId(2), values 16.16 fixed.
                val axis = fvar + axesOffset + i.toLong() * axisSize
                if (tag(axis) != "wght") continue
                return@use (u32(axis + 4) / 65536f)..(u32(axis + 12) / 65536f)
            }
            null
        }
    }.getOrNull()

    /**
     * True when the file carries a `wght` axis. Registering weights only makes sense for those:
     * claiming a static file has a 700 face would stop Compose from synthesising bold for it,
     * which is exactly what a one-face font needs.
     */
    private fun isVariable(file: File): Boolean = wghtRange(file) != null

    /**
     * True when [file] cannot draw one of [UiWeights]: a static file only has its default face,
     * and a variable one may stop short of 500, 700 or 900. The UI then synthesises the missing
     * weights, which is what the notice warns about.
     */
    fun lacksUiWeights(file: File): Boolean {
        val range = wghtRange(file) ?: return true
        return UiWeights.any { it.weight.toFloat() !in range }
    }

    /** Removes every downloaded Noto file so the option offers a fresh download again. */
    fun deleteNoto(context: Context) {
        notoFiles(context).forEach { (file, _) ->
            file.delete()
            File(file.parentFile, file.name + ".part").delete()
        }
        cachedChoice = -1
    }

    /** A variable font gets one instance per UI weight, so bold text is a real instance. */
    private fun customFamily(file: File): FontFamily =
        if (isVariable(file)) {
            FontFamily(
                UiWeights.map { weight ->
                    Font(
                        file,
                        weight = weight,
                        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
                    )
                },
            )
        } else {
            FontFamily(Font(file))
        }

    private var cachedChoice = -1
    private var cachedStamp = Long.MIN_VALUE
    private var cachedFamily: FontFamily? = null

    /**
     * The family for [choice], or null when the system font should stay in use (including a choice
     * whose files are missing, so a wiped storage falls back instead of rendering tofu).
     */
    fun load(context: Context, choice: Int): FontFamily? {
        val files = when (choice) {
            NOTO_SERIF -> notoFiles(context).map { it.first }
            CUSTOM -> listOf(customFile(context))
            else -> return null
        }
        val stamp = files.fold(0L) { acc, file -> (acc * 31 + file.length()) xor file.lastModified() }
        if (choice == cachedChoice && stamp == cachedStamp) return cachedFamily
        val family = runCatching {
            when (choice) {
                NOTO_SERIF -> {
                    // An install that predates a newly added weight still gets the weights it has,
                    // so bumping the set does not swap everyone back to the system font.
                    val usable = notoFiles(context).filter { (file, _) -> isUsable(file) }
                    if (usable.isEmpty()) null
                    else FontFamily(usable.map { (file, weight) -> Font(file, weight) })
                }
                else -> if (!isUsable(files[0])) null else customFamily(files[0])
            }
        }.getOrNull()
        cachedChoice = choice
        cachedStamp = stamp
        cachedFamily = family
        return family
    }

    /**
     * Downloads every Noto weight that is missing or truncated, reporting 0..1 across the whole
     * set. Mirrors are tried in order so a blocked or throttled host does not strand the option.
     */
    suspend fun downloadNoto(context: Context, onProgress: (Float) -> Unit) {
        withContext(Dispatchers.IO) {
            val files = notoFiles(context)
            val pending = files.filterNot { (file, _) -> isUsable(file) }
            var lastPercent = -1
            pending.forEachIndexed { index, (file, _) ->
                downloadFile(mirrors(file.name), file) { fraction ->
                    val percent = ((index + fraction) / pending.size * 100).toInt()
                    if (percent != lastPercent) {
                        lastPercent = percent
                        // Report on the main thread; the callback writes Compose state.
                        withContext(Dispatchers.Main) { onProgress((index + fraction) / pending.size) }
                    }
                }
            }
            // The cache must not keep serving an older family after new files land.
            cachedChoice = -1
        }
    }

    /**
     * Copies [uri] into the app's storage, replacing the previous custom font only once the new
     * file is a readable font. Throws [FontTooLarge] when the source is unreasonably big.
     */
    suspend fun importCustom(context: Context, uri: Uri) {
        withContext(Dispatchers.IO) {
            val temp = File(directory(context), "custom-font.part")
            temp.delete()
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("no stream for $uri")
                input.use { source ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            written += read
                            if (written > MAX_CUSTOM_BYTES) throw FontTooLarge()
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (temp.length() < MIN_FONT_BYTES) throw IOException("font file too small")
                // Parsing here keeps a non-font file from replacing a working one.
                Typeface.createFromFile(temp)
                if (!temp.renameTo(customFile(context))) throw IOException("cannot store font")
                cachedChoice = -1
            } finally {
                temp.delete()
            }
        }
    }

    class FontTooLarge : IOException("font file too large")

    private fun mirrors(name: String): List<String> {
        // Serif/SubsetOTF/SC holds the simplified-Chinese subset in OTF; each weight is ~11 MB.
        val path = "Serif/SubsetOTF/SC/$name"
        val raw = "https://raw.githubusercontent.com/notofonts/noto-cjk/main/$path"
        // gh-proxy mirrors raw.githubusercontent.com and is reachable from mainland networks,
        // where the direct host is often throttled.
        val proxy = "https://gh-proxy.com/$raw"
        val cdn = "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk@main/$path"
        return if (Languages.current == AppLanguage.SimplifiedChinese) listOf(proxy, cdn, raw)
            else listOf(cdn, proxy, raw)
    }

    private suspend fun downloadFile(urls: List<String>, target: File, onProgress: suspend (Float) -> Unit) {
        val temp = File(target.parentFile, target.name + ".part")
        var last: IOException? = null
        for (url in urls) {
            try {
                temp.delete()
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Starwish")
                }
                try {
                    if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                    val total = connection.contentLengthLong
                    connection.inputStream.use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var written = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                written += read
                                if (total > 0) onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                            }
                            if (written < MIN_FONT_BYTES) throw IOException("short font file")
                            if (total > 0 && written < total) throw IOException("truncated font file")
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                Typeface.createFromFile(temp)
                if (!temp.renameTo(target)) throw IOException("cannot store font")
                return
            } catch (error: IOException) {
                last = error
                temp.delete()
            } catch (error: RuntimeException) {
                // Typeface.createFromFile throws unchecked exceptions for non-font payloads, which
                // is what an intercepting page (a captive portal, for example) returns.
                last = IOException("invalid font file", error)
                temp.delete()
            }
        }
        throw last ?: IOException("download failed")
    }
}
