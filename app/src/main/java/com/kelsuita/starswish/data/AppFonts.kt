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
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    /** The slider's stock value and the midpoint of the supported range. */
    const val DEFAULT_WEIGHT = 400
    const val MIN_WEIGHT = 100
    const val MAX_WEIGHT = 900

    /** Keeps a stored weight inside the supported range; any integer is a valid weight. */
    fun normalizeWeight(weight: Int): Int = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)

    /** The whole app: every Miuix text style gets the family. */
    const val SCOPE_ALL = 0
    /** Only the home banner title gets the family. */
    const val SCOPE_BANNER = 1
    /** Only the home 一言 card's text gets the family. */
    const val SCOPE_QUOTE = 2
    /** Both partial scopes: the banner title and the 一言 card, and nothing else. */
    const val SCOPE_BANNER_AND_QUOTE = 3

    /** True when [scope] gives the family to the home banner title. */
    fun bannerScoped(scope: Int) = scope == SCOPE_BANNER || scope == SCOPE_BANNER_AND_QUOTE

    /** True when [scope] gives the family to the home 一言 card. */
    fun quoteScoped(scope: Int) = scope == SCOPE_QUOTE || scope == SCOPE_BANNER_AND_QUOTE

    /** Roughly what one Noto weight weighs; each is an ~11 MB OTF. */
    private const val NOTO_WEIGHT_MB = 11

    /** Roughly what the four Noto weights weigh, shown when the whole set is deleted. */
    const val NOTO_DOWNLOAD_MB = NOTO_WEIGHT_MB * 4

    // Noto downloads stay guarded against captive-portal pages; a user-picked font may be a
    // small Latin face, so the custom import accepts much smaller files.
    private const val MIN_NOTO_BYTES = 256L * 1024
    private const val MIN_CUSTOM_BYTES = 16L * 1024
    private const val MAX_CUSTOM_BYTES = 128L * 1024 * 1024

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

    fun notoDownloaded(context: Context): Boolean = notoFiles(context).all { (file, _) -> isUsableNoto(file) }

    /** Data the next Noto download will use: only the weights still missing are fetched. */
    fun notoDownloadMb(context: Context): Int =
        (notoFiles(context).count { (file, _) -> !isUsableNoto(file) } * NOTO_WEIGHT_MB).coerceAtLeast(NOTO_WEIGHT_MB)

    private fun isUsableNoto(file: File): Boolean = file.isFile && file.length() >= MIN_NOTO_BYTES

    private fun isUsableCustom(file: File): Boolean = file.isFile && file.length() >= MIN_CUSTOM_BYTES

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
     * The weight a UI slot asks for after [baseWeight] shifts the whole ladder. 400 stays the
     * regular slot, so a lower base lightens body text while titles remain heavier.
     *
     * [availableMax] is the font's top `wght`. A narrow variable font (many stop at 700) would
     * otherwise pin the title at its maximum for every slider value above 300, so the black slot's
     * extra step shrinks to fit the range. At 400 the resulting target still equals the font's
     * previous top weight, so the default look does not change.
     */
    private fun shiftedWeight(
        weight: Int,
        baseWeight: Int,
        availableMax: Int = MAX_WEIGHT,
        scale: Float = 1f,
    ): Int {
        val offset = if (weight == FontWeight.Black.weight) {
            (availableMax - DEFAULT_WEIGHT).coerceIn(300, 500)
        } else {
            weight - DEFAULT_WEIGHT
        }
        return (baseWeight + (offset * scale).roundToInt()).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    /**
     * Below 400 the whole ladder contracts toward the chosen base: titles stay heavier than body
     * text but actually follow the slider, instead of sitting on the font's top weight for every
     * value. At 400 and above the stock offsets stay untouched.
     */
    private fun ladderScale(baseWeight: Int): Float =
        if (baseWeight < DEFAULT_WEIGHT) baseWeight.toFloat() / DEFAULT_WEIGHT else 1f

    /** The weights the static Noto files can draw; there is no face lighter than Regular. */
    val NOTO_WEIGHT_RANGE = 400..900

    /**
     * Turns a font's raw `wght` range into the integers the slider may show, or null when the
     * range cannot offer even one step. Bounds are rounded inward so the slider never claims a
     * weight the font cannot draw.
     */
    internal fun continuousWeightRange(min: Float, max: Float): IntRange? {
        if (!min.isFinite() || !max.isFinite()) return null
        val start = ceil(min).toInt().coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        val end = floor(max).toInt().coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return if (start < end) start..end else null
    }

    private var cachedRangeFile: File? = null
    private var cachedRangeStamp = Long.MIN_VALUE
    private var cachedRange: IntRange? = null

    /** The slider range a custom file can actually draw, or null when it has a single face. */
    fun customWeightRange(file: File): IntRange? {
        // The slider writes on every step while dragging; read the font header only when the file
        // itself changes instead of on each prefs write.
        val stamp = file.length() xor file.lastModified()
        if (file == cachedRangeFile && stamp == cachedRangeStamp) return cachedRange
        val range = wghtRange(file)?.let { continuousWeightRange(it.start, it.endInclusive) }
        cachedRangeFile = file
        cachedRangeStamp = stamp
        cachedRange = range
        return range
    }

    /** The slider range for [choice], or null when the slider should stay disabled. */
    fun weightRange(context: Context, choice: Int): IntRange? = when (choice) {
        NOTO_SERIF -> NOTO_WEIGHT_RANGE
        CUSTOM -> customWeightRange(customFile(context))
        else -> null
    }

    /** The Noto files that actually exist as separate static faces. */
    private val NOTO_FACES = listOf(400, 500, 700, 900)

    /**
     * The standard 100-step name closest to [weight], used only for the right-hand label. Noto has
     * files at 400/500/700/900, so it must pick one of those instead of naming a missing 600 face.
     */
    fun nearestStandardWeight(choice: Int, weight: Int): Int {
        val clamped = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        if (choice == NOTO_SERIF) {
            return NOTO_FACES.minByOrNull { abs(it - clamped) } ?: DEFAULT_WEIGHT
        }
        return ((clamped + 50) / 100 * 100).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    /**
     * True when [file] has no usable `wght` ladder, so the weight slider has nothing to move and is
     * disabled instead of pretending to change the outline.
     */
    fun isSingleWeight(file: File): Boolean = customWeightRange(file) == null

    /**
     * True when [file] cannot draw one of [UiWeights] after the chosen [baseWeight] shift: a static
     * file only has its default face, and a variable one may stop short. The UI then synthesises the
     * missing weights, which is what the notice warns about.
     */
    fun lacksUiWeights(file: File, baseWeight: Int = DEFAULT_WEIGHT): Boolean {
        val range = wghtRange(file) ?: return true
        val availableMax = range.endInclusive.toInt()
        return UiWeights.any {
            shiftedWeight(it.weight, baseWeight, availableMax, ladderScale(baseWeight)).toFloat() !in range
        }
    }

    /** Removes every downloaded Noto file so the option offers a fresh download again. */
    fun deleteNoto(context: Context) {
        notoFiles(context).forEach { (file, _) ->
            file.delete()
            File(file.parentFile, file.name + ".part").delete()
        }
        cachedChoice = -1
    }

    /**
     * A variable font gets one instance per UI weight, shifted by [baseWeight], so bold text stays
     * bold while the whole ladder moves. A static file only has one face, so it becomes the base.
     */
    private fun customFamily(file: File, baseWeight: Int): FontFamily {
        val range = wghtRange(file)
        if (range != null) {
            return FontFamily(
                UiWeights.map { weight ->
                    val target = shiftedWeight(
                        weight.weight, baseWeight, range.endInclusive.toInt(), ladderScale(baseWeight),
                    ).coerceIn(range.start.toInt(), range.endInclusive.toInt())
                    Font(
                        file,
                        weight = weight,
                        variationSettings = FontVariation.Settings(FontVariation.weight(target)),
                    )
                },
            )
        }
        return FontFamily(Font(file, weight = FontWeight(baseWeight.coerceIn(MIN_WEIGHT, MAX_WEIGHT))))
    }

    /**
     * Noto ships static files and has no face below 400, so the body face cannot get lighter than
     * Regular. The shifted UI weights still pick the closest available face (preferring the lower
     * one on a tie), which lets titles drop from Black toward Bold as the slider goes down instead
     * of staying pinned to the top of the ladder.
     */
    private fun notoFamily(context: Context, baseWeight: Int): FontFamily? {
        // An install that predates a newly added weight still gets the weights it has, so bumping
        // the set does not swap everyone back to the system font.
        val usable = notoFiles(context).filter { (file, _) -> isUsableNoto(file) }
            .sortedBy { (_, weight) -> weight.weight }
        if (usable.isEmpty()) return null
        return FontFamily(
            UiWeights.map { requested ->
                val target = shiftedWeight(
                    requested.weight, baseWeight, scale = ladderScale(baseWeight),
                )
                val file = usable.minByOrNull { (_, weight) -> abs(weight.weight - target) }?.first
                    ?: usable.first().first
                Font(file, weight = requested)
            },
        )
    }

    private var cachedChoice = -1
    private var cachedWeight = DEFAULT_WEIGHT
    private var cachedStamp = Long.MIN_VALUE
    private var cachedFamily: FontFamily? = null

    /**
     * The family for [choice], or null when the system font should stay in use (including a choice
     * whose files are missing, so a wiped storage falls back instead of rendering tofu).
     */
    fun load(context: Context, choice: Int, baseWeight: Int = DEFAULT_WEIGHT): FontFamily? {
        // Clamp onto the chosen font's real ladder: Noto cannot go below Regular, and a narrow
        // variable font must not be handed a weight it cannot draw.
        val weight = when (choice) {
            NOTO_SERIF -> baseWeight.coerceIn(NOTO_WEIGHT_RANGE)
            CUSTOM -> customWeightRange(customFile(context))?.let { baseWeight.coerceIn(it) }
                ?: DEFAULT_WEIGHT
            else -> baseWeight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        }
        val files = when (choice) {
            NOTO_SERIF -> notoFiles(context).map { it.first }
            CUSTOM -> listOf(customFile(context))
            else -> return null
        }
        val stamp = files.fold(0L) { acc, file -> (acc * 31 + file.length()) xor file.lastModified() }
        if (choice == cachedChoice && weight == cachedWeight && stamp == cachedStamp) return cachedFamily
        val family = runCatching {
            when (choice) {
                NOTO_SERIF -> notoFamily(context, weight)
                else -> if (!isUsableCustom(files[0])) null else customFamily(files[0], weight)
            }
        }.getOrNull()
        cachedChoice = choice
        cachedWeight = weight
        cachedStamp = stamp
        cachedFamily = family
        return family
    }

    /**
     * Downloads every Noto weight that is missing or truncated, reporting 0..1 across the whole
     * set plus the mirror carrying it. In simplified Chinese the sources are probed first and the
     * fastest one is used, so a blocked or throttled host does not strand the option; a route that
     * dies mid-download falls through to the next-fastest.
     */
    suspend fun downloadNoto(context: Context, onProgress: (Float, String?) -> Unit) {
        withContext(Dispatchers.IO) {
            val files = notoFiles(context)
            val pending = files.filterNot { (file, _) -> isUsableNoto(file) }
            val simplified = Languages.current == AppLanguage.SimplifiedChinese
            val probeName = pending.firstOrNull()?.first?.name
            val routes = if (simplified && probeName != null) {
                rankRoutes(TestRoutes, probeName).ifEmpty { TestRoutes }
            } else {
                DefaultRoutes
            }
            val report: suspend (Float, String?) -> Unit = { value, mirror ->
                // Report on the main thread; the callback writes Compose state.
                withContext(Dispatchers.Main) { onProgress(value, mirror) }
            }
            var lastPercent = -1
            pending.forEachIndexed { index, (file, _) ->
                var mirror: String? = null
                downloadFile(
                    routes = routes,
                    target = file,
                    onRoute = { route ->
                        mirror = if (simplified) route.label else null
                        report(index.toFloat() / pending.size, mirror)
                    },
                ) { fraction ->
                    val percent = ((index + fraction) / pending.size * 100).toInt()
                    if (percent != lastPercent) {
                        lastPercent = percent
                        report((index + fraction) / pending.size, mirror)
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
                if (temp.length() < MIN_CUSTOM_BYTES) throw IOException("font file too small")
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

    /** One host serving the Noto files; [label] is null for GitHub itself. */
    private class NotoRoute(val label: String?, val base: String) {
        // Serif/SubsetOTF/SC holds the simplified-Chinese subset in OTF; each weight is ~11 MB.
        fun url(name: String): String = base + "Serif/SubsetOTF/SC/" + name
    }

    private val RawBase = "https://raw.githubusercontent.com/notofonts/noto-cjk/main/"
    private val CdnBase = "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk@main/"

    // gh-proxy, ghfast and ghproxy.net all forward raw.githubusercontent.com, which mainland
    // networks often throttle; jsDelivr serves the same repository through its own CDN.
    private val TestRoutes = listOf(
        NotoRoute("gh-proxy", "https://gh-proxy.com/$RawBase"),
        NotoRoute("ghfast", "https://ghfast.top/$RawBase"),
        NotoRoute("ghproxy.net", "https://ghproxy.net/$RawBase"),
        NotoRoute("jsDelivr", CdnBase),
        NotoRoute(null, RawBase),
    )

    private val DefaultRoutes = listOf(TestRoutes[3], TestRoutes[0], TestRoutes[4])

    /** How much of a file a speed probe reads; enough to rank, small enough to stay cheap. */
    private const val ProbeBytes = 64 * 1024

    /**
     * Times the first [ProbeBytes] of [name] from every route in parallel and returns the ones
     * that answered, fastest first. Parallel probes share the link, but they all fetch the same
     * small slice at once, so the ranking still reflects each host's latency and throughput.
     */
    private suspend fun rankRoutes(routes: List<NotoRoute>, name: String): List<NotoRoute> =
        coroutineScope {
            routes.map { route -> async { route to probeMillis(route.url(name)) } }
                .awaitAll()
                .mapNotNull { (route, millis) -> millis?.let { route to it } }
                .sortedBy { it.second }
                .map { it.first }
        }

    /** Milliseconds to fetch [ProbeBytes], or null when the host failed or returned a stub. */
    private suspend fun probeMillis(url: String): Long? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Starwish")
                setRequestProperty("Range", "bytes=0-${ProbeBytes - 1}")
            }
            val started = System.nanoTime()
            if (connection.responseCode !in 200..299) return@withContext null
            var read = 0
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (read < ProbeBytes) {
                    val count = input.read(buffer, 0, minOf(buffer.size, ProbeBytes - read))
                    if (count <= 0) break
                    read += count
                }
            }
            // A captive portal answers 200 with a short page; that is not a usable route.
            if (read < ProbeBytes / 2) null else (System.nanoTime() - started) / 1_000_000
        } catch (_: IOException) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun downloadFile(
        routes: List<NotoRoute>,
        target: File,
        onRoute: suspend (NotoRoute) -> Unit,
        onProgress: suspend (Float) -> Unit,
    ) {
        val temp = File(target.parentFile, target.name + ".part")
        var last: IOException? = null
        for (route in routes) {
            try {
                temp.delete()
                onRoute(route)
                val connection = (URL(route.url(target.name)).openConnection() as HttpURLConnection).apply {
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
                            if (written < MIN_NOTO_BYTES) throw IOException("short font file")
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
