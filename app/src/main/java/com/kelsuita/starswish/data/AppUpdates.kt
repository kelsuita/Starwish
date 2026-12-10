package com.kelsuita.starswish.data

import android.os.Build
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Checks Gitee and GitHub Releases for a newer Starwish version, parses the bilingual release
 * notes for the active UI language, and picks the APK asset matching the device's ABI.
 *
 * Simplified Chinese queries Gitee first and falls back to GitHub; other languages query GitHub
 * first and fall back to Gitee, matching [AppFonts].
 */
object AppUpdates {
    data class ReleaseAsset(
        val name: String,
        val downloadUrl: String,
    )

    data class ReleaseInfo(
        val tagName: String,
        val versionName: String,
        val body: String,
        val downloadUrl: String,
    )

    data class ReleaseChangelog(
        val headline: String?,
        val paragraphs: List<String>,
    )

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class UpToDate(val versionName: String) : State
        data class Available(val release: ReleaseInfo) : State
        data object Failed : State
    }

    internal const val GiteeLatestReleaseUrl =
        "https://gitee.com/api/v5/repos/kelsuita/Starwish/releases/latest"
    internal const val GitHubLatestReleaseUrl =
        "https://api.github.com/repos/kelsuita/Starwish/releases/latest"
    internal const val GiteeReleasesBaseUrl =
        "https://gitee.com/kelsuita/Starwish/releases"
    internal const val GitHubReleasesBaseUrl =
        "https://github.com/kelsuita/Starwish/releases"

    private const val MaxResponseChars = 256 * 1024
    private val VersionNumberRegex = Regex("""\d+(?:\.\d+)+""")
    private val MarkdownLinkRegex = Regex("""\[([^\]]+)]\([^)]+\)""")
    private val BoldItalicRegex = Regex("""\*{1,2}([^*]+)\*{1,2}""")
    private val InlineCodeRegex = Regex("""`([^`]+)`""")
    private val SubHeadingRegex = Regex("""^#{1,6}\s+""")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _dialogRelease = MutableStateFlow<ReleaseInfo?>(null)
    val dialogRelease: StateFlow<ReleaseInfo?> = _dialogRelease.asStateFlow()

    private var startupChecked = false

    /**
     * Runs once per process start so opening the app automatically surfaces a new release without
     * re-popping a dismissed dialog across screen rotations or tab switches.
     */
    fun checkOnStartup(currentVersionName: String) {
        if (startupChecked) return
        startupChecked = true
        runCheck(currentVersionName, onUpToDate = null, onFailed = null)
    }

    /** Triggered from the About page's 检查更新 card; reports up-to-date and failure feedback. */
    fun checkManually(
        currentVersionName: String,
        onUpToDate: () -> Unit,
        onFailed: () -> Unit,
    ) {
        startupChecked = true
        runCheck(currentVersionName, onUpToDate = onUpToDate, onFailed = onFailed)
    }

    fun dismissDialog() {
        _dialogRelease.value = null
    }

    private fun runCheck(
        currentVersionName: String,
        onUpToDate: (() -> Unit)?,
        onFailed: (() -> Unit)?,
    ) {
        if (_state.value is State.Checking) return
        _state.value = State.Checking
        val language = Languages.current
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        scope.launch {
            val release = withContext(Dispatchers.IO) { fetchLatestRelease(language, abis) }
            when {
                release == null -> {
                    _state.value = State.Failed
                    onFailed?.invoke()
                }
                isNewerVersion(currentVersionName, release.tagName, release.versionName) -> {
                    _state.value = State.Available(release)
                    _dialogRelease.value = release
                }
                else -> {
                    _state.value = State.UpToDate(currentVersionName)
                    onUpToDate?.invoke()
                }
            }
        }
    }

    internal fun releaseSources(language: AppLanguage): List<Pair<String, String>> =
        if (language == AppLanguage.SimplifiedChinese) {
            listOf(
                GiteeLatestReleaseUrl to GiteeReleasesBaseUrl,
                GitHubLatestReleaseUrl to GitHubReleasesBaseUrl,
            )
        } else {
            listOf(
                GitHubLatestReleaseUrl to GitHubReleasesBaseUrl,
                GiteeLatestReleaseUrl to GiteeReleasesBaseUrl,
            )
        }

    private fun fetchLatestRelease(
        language: AppLanguage,
        supportedAbis: List<String>,
    ): ReleaseInfo? {
        for ((apiUrl, pageBase) in releaseSources(language)) {
            val body = fetchJsonText(apiUrl) ?: continue
            val parsed = parseReleaseJson(body, supportedAbis, pageBase)
            if (parsed != null) return parsed
        }
        return null
    }

    private fun fetchJsonText(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Starwish")
            }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val builder = StringBuilder(4096)
                val buffer = CharArray(4096)
                while (builder.length < MaxResponseChars) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    builder.append(buffer, 0, minOf(count, MaxResponseChars - builder.length))
                }
                builder.toString()
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseReleaseJson(
        jsonText: String,
        supportedAbis: List<String>,
        fallbackPageBaseUrl: String,
    ): ReleaseInfo? = runCatching {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        if (root.bool("draft") == true || root.bool("prerelease") == true) return null
        val tagName = root.string("tag_name")?.trim().orEmpty()
        if (tagName.isEmpty()) return null
        val versionName = root.string("name")?.trim().orEmpty().ifEmpty { tagName }
        val body = root.string("body").orEmpty()
        val htmlUrl = root.string("html_url")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "$fallbackPageBaseUrl/tag/$tagName"
        val assets = (root["assets"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = obj.string("name")?.trim().orEmpty()
            val url = obj.string("browser_download_url")?.trim().orEmpty()
            if (name.isEmpty() || url.isEmpty()) null else ReleaseAsset(name, url)
        }.orEmpty()
        val downloadUrl = selectApkUrl(assets, supportedAbis, htmlUrl)
        ReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            body = body,
            downloadUrl = downloadUrl,
        )
    }.getOrNull()

    /**
     * Picks the signed APK matching the highest-priority device ABI (checking `-$abi-` so `x86`
     * never matches `x86_64`), falling back to `universal`, any other `.apk`, and finally the
     * release webpage.
     */
    internal fun selectApkUrl(
        assets: List<ReleaseAsset>,
        supportedAbis: List<String>,
        fallbackPageUrl: String,
    ): String {
        val apks = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        if (apks.isEmpty()) return fallbackPageUrl
        for (abi in supportedAbis) {
            val token = "-${abi.lowercase()}-"
            apks.firstOrNull { it.name.lowercase().contains(token) }?.let { return it.downloadUrl }
        }
        apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            ?.let { return it.downloadUrl }
        return apks.first().downloadUrl
    }

    internal fun parseVersion(raw: String): List<Int>? =
        VersionNumberRegex.find(raw)?.value
            ?.split('.')
            ?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.isNotEmpty() }

    internal fun isNewerVersion(
        currentVersionName: String,
        remoteTag: String,
        remoteName: String = "",
    ): Boolean {
        val current = parseVersion(currentVersionName) ?: return false
        val remote = parseVersion(remoteTag) ?: parseVersion(remoteName) ?: return false
        val length = maxOf(current.size, remote.size)
        for (index in 0 until length) {
            val c = current.getOrElse(index) { 0 }
            val r = remote.getOrElse(index) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    /**
     * Extracts the Chinese or English user-facing summary from Starwish's bilingual release body,
     * stripping the trailing `## Commits since ...` and `Full changelog` developer sections.
     */
    internal fun extractChangelog(rawBody: String, chinese: Boolean): ReleaseChangelog {
        val normalized = rawBody.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isEmpty()) return ReleaseChangelog(headline = null, paragraphs = emptyList())

        data class Section(val heading: String, val lines: MutableList<String>)
        val sections = mutableListOf<Section>()
        var current = Section("", mutableListOf())
        for (line in normalized.lines()) {
            if (line.startsWith("## ") && !line.startsWith("### ")) {
                if (current.heading.isNotEmpty() || current.lines.any { it.isNotBlank() }) {
                    sections += current
                }
                current = Section(line.removePrefix("## ").trim(), mutableListOf())
            } else {
                current.lines += line
            }
        }
        if (current.heading.isNotEmpty() || current.lines.any { it.isNotBlank() }) {
            sections += current
        }

        val userSections = sections.filterNot { section ->
            section.heading.startsWith("Commits", ignoreCase = true) ||
                section.heading.startsWith("Full changelog", ignoreCase = true) ||
                section.heading.contains("提交记录")
        }

        val chosen = if (chinese) {
            userSections.firstOrNull {
                it.heading.contains("中文") || it.heading.contains("Chinese", ignoreCase = true)
            } ?: userSections.firstOrNull()
        } else {
            userSections.firstOrNull { it.heading.contains("English", ignoreCase = true) }
                ?: userSections.firstOrNull { !it.heading.contains("中文") }
                ?: userSections.firstOrNull()
        } ?: return ReleaseChangelog(headline = null, paragraphs = emptyList())

        val contentLines = chosen.lines
            .filterNot { line ->
                val trimmed = line.trim().removePrefix("**")
                trimmed.startsWith("Full changelog:", ignoreCase = true)
            }
            .dropWhile { it.isBlank() }
            .dropLastWhile { it.isBlank() }

        if (contentLines.isEmpty()) return ReleaseChangelog(headline = null, paragraphs = emptyList())

        val firstLine = contentLines.first().trim()
        val hasHeadline = firstLine.startsWith("# ") && !firstLine.startsWith("## ")
        val headline = if (hasHeadline) cleanMarkdownLine(firstLine.removePrefix("# ").trim()) else null
        val bodyLines = if (hasHeadline) contentLines.drop(1) else contentLines

        val paragraphs = bodyLines
            .map { cleanMarkdownLine(it.trim()) }
            .filter { it.isNotEmpty() }

        return ReleaseChangelog(headline = headline, paragraphs = paragraphs)
    }

    private fun cleanMarkdownLine(line: String): String =
        line.replace(SubHeadingRegex, "")
            .replace(MarkdownLinkRegex, "$1")
            .replace(BoldItalicRegex, "$1")
            .replace(InlineCodeRegex, "$1")
            .trim()

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull
}
