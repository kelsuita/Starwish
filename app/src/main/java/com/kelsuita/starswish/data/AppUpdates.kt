package com.kelsuita.starswish.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.kelsuita.starswish.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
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
import kotlinx.serialization.json.longOrNull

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
        /** Monotonic build number from `update.json`; null on releases that predate the manifest. */
        val versionCode: Long? = null,
        /** Short git commit of the release build, for display and diagnostics. */
        val buildCommit: String? = null,
        /** Expected APK hash from `update.json`, verified right after download. */
        val downloadSha256: String? = null,
        /** Expected APK size in bytes from `update.json`; null when the manifest omits it. */
        val downloadSize: Long? = null,
    ) {
        /** False when the release has no APK asset and [downloadUrl] is only the release page. */
        val canDownloadInApp: Boolean
            get() = downloadUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
    }

    internal data class ManifestApk(
        val name: String,
        val abi: String? = null,
        val size: Long? = null,
        val sha256: String? = null,
    )

    internal data class UpdateManifest(
        val versionCode: Long,
        val versionName: String? = null,
        val tagName: String? = null,
        val buildCommit: String? = null,
        val apks: List<ManifestApk> = emptyList(),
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

    /** Progress of the in-app APK download that the update dialog and the About card mirror. */
    sealed interface Download {
        data object Idle : Download
        data class Running(val progress: Float) : Download
        data object Done : Download
        data object Failed : Download
    }

    enum class InstallResult { Launched, NeedsPermission, Missing, Failed }

    /** The finished-download notification opens the app on this release's install prompt. */
    const val EXTRA_INSTALL_UPDATE = "com.kelsuita.starswish.INSTALL_UPDATE"

    /** The progress and failure notifications bring the update dialog back. */
    const val EXTRA_OPEN_UPDATE = "com.kelsuita.starswish.OPEN_UPDATE"

    private const val UpdatesDirName = "updates"
    private const val ApkMimeType = "application/vnd.android.package-archive"
    private const val MinApkBytes = 100L * 1024
    internal const val UpdateManifestAssetName = "update.json"
    // Absorbs a configuration-change resume right after a check; one app open still gets one
    // network request.
    private const val AutoCheckDebounceMs = 2_000L

    private val _download = MutableStateFlow<Download>(Download.Idle)
    val download: StateFlow<Download> = _download.asStateFlow()

    private var latestRelease: ReleaseInfo? = null
    private var autoInstallPending = false
    private var lastAutoPresentedKey: String? = null
    private var openDialogAfterCheck = false
    private var lastAutoCheckElapsed = 0L

    /** The release the running or finished download belongs to. */
    internal var downloadingRelease: ReleaseInfo? = null
        private set

    /**
     * Runs every time the app enters the foreground: the user checks again on each open, without a
     * background schedule. Once per process the update dialog is auto-surfaced for a given release,
     * so dismissing it does not re-pop it on every resume; a replaced release gets a new key.
     */
    fun checkOnOpen(
        context: Context,
        currentVersionName: String,
        currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    ) {
        val now = SystemClock.elapsedRealtime()
        if (_state.value is State.Checking) return
        if (lastAutoCheckElapsed != 0L && now - lastAutoCheckElapsed < AutoCheckDebounceMs) return
        lastAutoCheckElapsed = now
        val app = context.applicationContext
        scope.launch(Dispatchers.IO) { cleanupStale(app) }
        runCheck(app, currentVersionName, currentVersionCode, automatic = true, onUpToDate = null, onFailed = null)
    }

    /** Triggered from the About page's 检查更新 card; reports up-to-date and failure feedback. */
    fun checkManually(
        currentVersionName: String,
        currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
        onUpToDate: () -> Unit,
        onFailed: () -> Unit,
    ) {
        runCheck(null, currentVersionName, currentVersionCode, automatic = false,
            onUpToDate = onUpToDate, onFailed = onFailed)
    }

    fun dismissDialog() {
        _dialogRelease.value = null
    }

    /**
     * Brings the update dialog back from what is already known: no network request, so the
     * release notes and the running download stay exactly as they were.
     */
    fun reopenDialog() {
        val release = if (_download.value is Download.Idle) latestRelease else downloadingRelease ?: latestRelease
        if (release != null) {
            _dialogRelease.value = release
        } else {
            // A notification can outlive the process; let the next successful check open it.
            openDialogAfterCheck = true
        }
    }

    internal fun releaseKey(release: ReleaseInfo): String =
        "${release.tagName}|${release.versionCode ?: 0L}|${release.buildCommit.orEmpty()}"

    fun startDownload(context: Context, release: ReleaseInfo) {
        if (_download.value is Download.Running) return
        UpdateNotifications.cancel(context)
        downloadingRelease = release
        _download.value = Download.Running(0f)
        context.startForegroundService(Intent(context, UpdateDownloadService::class.java))
    }

    fun cancelDownload(context: Context) {
        context.stopService(Intent(context, UpdateDownloadService::class.java))
        _download.value = Download.Idle
        // Sweeping the leftovers is disk IO; keep it off the caller's (main) thread, and skip it
        // when a fresh download already owns the directory.
        val app = context.applicationContext
        scope.launch(Dispatchers.IO) {
            if (_download.value is Download.Running) return@launch
            updatesDir(app).listFiles { file -> file.name.endsWith(".part") }?.forEach { it.delete() }
        }
    }

    internal fun publishProgress(progress: Float) {
        if (_download.value is Download.Running) _download.value = Download.Running(progress)
    }

    internal fun finishDownload(success: Boolean) {
        autoInstallPending = success
        _download.value = if (success) Download.Done else Download.Failed
    }

    /** True once after a download finishes, so a recreated screen does not reopen the installer. */
    fun takeAutoInstall(): Boolean = autoInstallPending.also { autoInstallPending = false }

    private fun updatesDir(context: Context): File =
        File(context.cacheDir, UpdatesDirName).apply { mkdirs() }

    /** GET_SIGNING_CERTIFICATES on API 28+, the legacy flag on the two versions below it. */
    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES

    private fun signaturesOf(info: PackageInfo): Set<Signature> =
        if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.toSet().orEmpty()
        }

    /** True when [info] carries exactly the signing certificates of the installed app. */
    private fun signedLikeInstalled(context: Context, info: PackageInfo): Boolean {
        val installed = runCatching {
            context.packageManager.getPackageInfo(context.packageName, signingFlags())
        }.getOrNull() ?: return false
        val expected = signaturesOf(installed)
        return expected.isNotEmpty() && expected == signaturesOf(info)
    }

    internal fun updateFileName(release: ReleaseInfo): String =
        "starwish-" + release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"

    private fun latestApk(context: Context): File? =
        updatesDir(context).listFiles { file -> file.isFile && file.extension == "apk" }
            ?.maxByOrNull { it.lastModified() }

    /** Drops half-written downloads and APKs that are no newer than the installed version. */
    private fun cleanupStale(context: Context) {
        if (_download.value is Download.Running) return
        val files = File(context.cacheDir, UpdatesDirName).listFiles() ?: return
        val packages = context.packageManager
        val installed = runCatching {
            PackageInfoCompat.getLongVersionCode(packages.getPackageInfo(context.packageName, 0))
        }.getOrDefault(Long.MAX_VALUE)
        for (file in files) {
            if (file.name.endsWith(".part")) {
                file.delete()
                continue
            }
            val info = packages.getPackageArchiveInfo(file.path, 0)
            if (info == null || PackageInfoCompat.getLongVersionCode(info) <= installed) file.delete()
        }
    }

    /** Hands the downloaded APK to the system installer, or to the unknown-apps permission page. */
    fun install(context: Context): InstallResult {
        val file = latestApk(context) ?: return InstallResult.Missing
        if (!context.packageManager.canRequestPackageInstalls()) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Exception) {
                // The permission page is missing on this ROM; the notice still names the step.
            }
            return InstallResult.NeedsPermission
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, ApkMimeType)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            InstallResult.Launched
        } catch (_: Exception) {
            InstallResult.Failed
        }
    }

    /**
     * Streams the release's APK into the app cache, reporting 0..1 on the main thread. The file only
     * gets its final name once it is complete and is a Starwish package.
     */
    internal suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ) {
        withContext(Dispatchers.IO) {
            val dir = updatesDir(context)
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, updateFileName(release))
            val temp = File(dir, target.name + ".part")
            val digest = MessageDigest.getInstance("SHA-256")
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(release.downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Starwish")
                }
                if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                val total = connection.contentLengthLong
                var lastPercent = -1
                connection.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            written += read
                            if (total > 0) {
                                val fraction = (written.toFloat() / total).coerceIn(0f, 1f)
                                val percent = (fraction * 100).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    withContext(Dispatchers.Main) { onProgress(fraction) }
                                }
                            }
                        }
                        if (total > 0 && written != total) throw IOException("truncated apk")
                        if (written < MinApkBytes) throw IOException("apk too small")
                        if (release.downloadSize != null && release.downloadSize > 0 && written != release.downloadSize) {
                            throw IOException("apk size mismatch")
                        }
                    }
                }
                release.downloadSha256?.let { expected ->
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actual.equals(expected, ignoreCase = true)) throw IOException("apk sha256 mismatch")
                }
                val info = context.packageManager.getPackageArchiveInfo(temp.path, signingFlags())
                if (info == null || info.packageName != context.packageName) {
                    throw IOException("not a Starwish package")
                }
                // A release install only accepts an APK signed with its own certificate, so a
                // tampered asset cannot ride the update channel. Debuggable development builds
                // keep accepting the release key so the flow stays testable.
                val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                if (!debuggable && !signedLikeInstalled(context, info)) {
                    throw IOException("apk signer mismatch")
                }
                if (!temp.renameTo(target)) throw IOException("cannot store apk")
            } catch (error: Throwable) {
                temp.delete()
                throw error
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun runCheck(
        context: Context?,
        currentVersionName: String,
        currentVersionCode: Long,
        automatic: Boolean,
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
                isUpdateAvailable(currentVersionName, currentVersionCode, release) -> {
                    latestRelease = release
                    _state.value = State.Available(release)
                    val key = releaseKey(release)
                    if (!automatic || key != lastAutoPresentedKey || openDialogAfterCheck) {
                        _dialogRelease.value = release
                        lastAutoPresentedKey = key
                        openDialogAfterCheck = false
                    }
                    if (automatic && context != null &&
                        SavingsStore(context).notificationSettings().updateNotifications
                    ) {
                        UpdateNotifications.showAvailable(context, release)
                    }
                }
                else -> {
                    latestRelease = null
                    _state.value = State.UpToDate(currentVersionName)
                    lastAutoPresentedKey = null
                    openDialogAfterCheck = false
                    if (automatic && context != null) UpdateNotifications.cancel(context)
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
            val manifestUrl = releaseManifestUrl(body)
            val manifestJson = manifestUrl?.let { fetchJsonText(it) }
            val parsed = parseReleaseJson(body, supportedAbis, pageBase, manifestJson) ?: continue
            return parsed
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
        manifestJson: String? = null,
    ): ReleaseInfo? = runCatching {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        if (root.bool("draft") == true || root.bool("prerelease") == true) return null
        val tagName = root.string("tag_name")?.trim().orEmpty()
        if (tagName.isEmpty()) return null
        val versionName = root.string("name")?.trim().orEmpty().ifEmpty { tagName }
        val body = root.string("body").orEmpty()
        val htmlUrl = root.string("html_url")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "$fallbackPageBaseUrl/tag/$tagName"
        val assets = parseReleaseAssets(root)
        val manifest = manifestJson?.let(::parseUpdateManifest)
        val manifestApk = manifest?.apks?.let { selectManifestApk(it, supportedAbis) }
        val matched = manifestApk?.let { apk ->
            assets.firstOrNull { it.name.equals(apk.name, ignoreCase = true) }?.let { apk to it }
        }
        val downloadUrl = matched?.second?.downloadUrl ?: selectApkUrl(assets, supportedAbis, htmlUrl)
        ReleaseInfo(
            tagName = tagName,
            versionName = manifest?.versionName ?: versionName,
            body = body,
            downloadUrl = downloadUrl,
            versionCode = manifest?.versionCode,
            buildCommit = manifest?.buildCommit,
            downloadSha256 = matched?.first?.sha256,
            downloadSize = matched?.first?.size,
        )
    }.getOrNull()

    private fun parseReleaseAssets(root: JsonObject): List<ReleaseAsset> =
        (root["assets"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = obj.string("name")?.trim().orEmpty()
            val url = obj.string("browser_download_url")?.trim().orEmpty()
            if (name.isEmpty() || url.isEmpty()) null else ReleaseAsset(name, url)
        }.orEmpty()

    /** Finds the `update.json` release asset URL in a GitHub/Gitee release payload. */
    internal fun releaseManifestUrl(jsonText: String): String? = runCatching {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        parseReleaseAssets(root)
            .firstOrNull { it.name.equals(UpdateManifestAssetName, ignoreCase = true) }
            ?.downloadUrl
    }.getOrNull()

    /** Parses the small release manifest uploaded alongside the APKs. */
    internal fun parseUpdateManifest(jsonText: String): UpdateManifest? = runCatching {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        val versionCode = (root["versionCode"] as? JsonPrimitive)?.longOrNull
            ?.takeIf { it > 0 } ?: return@runCatching null
        val apks = (root["apks"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = obj.string("name")?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            ManifestApk(
                name = name,
                abi = obj.string("abi")?.trim()?.takeIf { it.isNotEmpty() },
                size = (obj["size"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 },
                sha256 = normalizeSha256(obj.string("sha256")),
            )
        }.orEmpty()
        UpdateManifest(
            versionCode = versionCode,
            versionName = root.string("versionName")?.trim()?.takeIf { it.isNotEmpty() },
            tagName = root.string("tagName")?.trim()?.takeIf { it.isNotEmpty() },
            buildCommit = root.string("buildCommit")?.trim()?.takeIf { it.isNotEmpty() },
            apks = apks,
        )
    }.getOrNull()

    private fun normalizeSha256(raw: String?): String? {
        val value = raw?.trim()?.lowercase()?.removePrefix("sha256:") ?: return null
        return value.takeIf { candidate ->
            candidate.length == 64 && candidate.all { it in '0'..'9' || it in 'a'..'f' }
        }
    }

    /** Picks the manifest APK for this device, mirroring [selectApkUrl]'s ABI priority. */
    internal fun selectManifestApk(apks: List<ManifestApk>, supportedAbis: List<String>): ManifestApk? {
        if (apks.isEmpty()) return null
        for (abi in supportedAbis) {
            val token = "-${abi.lowercase()}-"
            apks.firstOrNull {
                it.abi?.equals(abi, ignoreCase = true) == true ||
                    it.name.lowercase().contains(token)
            }?.let { return it }
        }
        apks.firstOrNull {
            it.abi?.equals("universal", ignoreCase = true) == true ||
                it.name.contains("universal", ignoreCase = true)
        }?.let { return it }
        return apks.first()
    }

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
     * A manifest's monotonic versionCode is authoritative when present, so replacing a release with
     * a new build that bumps only versionCode still counts as an update. Older releases without
     * `update.json` fall back to comparing the semantic version in the tag/name.
     */
    internal fun isUpdateAvailable(
        currentVersionName: String,
        currentVersionCode: Long,
        release: ReleaseInfo,
    ): Boolean {
        val remoteCode = release.versionCode
        if (remoteCode != null) {
            if (remoteCode > currentVersionCode) return true
            if (remoteCode < currentVersionCode) return false
        }
        return isNewerVersion(currentVersionName, release.tagName, release.versionName)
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
