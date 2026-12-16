package com.kelsuita.starswish.data

import android.content.Context
import com.kelsuita.starswish.sync.WebDavSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Which optional extras the user chose to include when creating a backup archive.
 * Core data and settings always travel in `backup.json`; the flags below only control the
 * attachments next to it. Custom fonts are opt-in because they can be tens of megabytes.
 */
@Serializable
data class BackupOptions(
    val cardImages: Boolean = true,
    val appLock: Boolean = true,
    val webDavConfig: Boolean = true,
    val accountReadConfig: Boolean = true,
    val customFonts: Boolean = false,
)

/** App lock settings and the stored PIN digest, copied into `extras.json`. */
@Serializable
data class AppLockBackup(
    val enabled: Boolean = false,
    val autoLockSeconds: Int = AppLock.DEFAULT_AUTO_LOCK_SECONDS,
    val lockOnScreenOff: Boolean = true,
    val allowScreenshots: Boolean = true,
    val persistUnlocked: Boolean = false,
    val lockAfterReboot: Boolean = true,
    val biometricEnabled: Boolean = false,
    val biometricRequireConfirmation: Boolean = false,
    val biometricTimeoutSeconds: Long = AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS,
    val autoUnlockBiometric: Boolean = true,
    val pinHash: String? = null,
    val pinLength: Int = 0,
)

/**
 * WebDAV server details stored in plain text inside the archive (the archive itself can be
 * encrypted with a password). The password and encryption secret are decrypted from the
 * device-bound Keystore copy before export and re-encrypted on restore.
 */
@Serializable
data class WebDavCredentialsBackup(
    val url: String = "",
    val account: String = "",
    val password: String = "",
    val secret: String? = null,
)

@Serializable
data class BackupImage(val url: String, val fileName: String)

@Serializable
data class BackupExtras(
    val appLock: AppLockBackup? = null,
    val webDavBackup: WebDavCredentialsBackup? = null,
    val webDavRead: WebDavCredentialsBackup? = null,
    val images: List<BackupImage> = emptyList(),
    val fonts: List<String> = emptyList(),
)

/** One decoded backup: the core JSON plus any files that came with it. */
class BackupPayload(
    val backup: BackupData,
    val extras: BackupExtras? = null,
    /** Card-face image bytes keyed by the account's image URL. */
    val images: Map<String, ByteArray> = emptyMap(),
    /** Font file bytes keyed by the app-private file name. */
    val fonts: Map<String, ByteArray> = emptyMap(),
)

/**
 * Starwish backup archives.
 *
 * A current backup is a ZIP file with:
 *  - `backup.json` — the same [BackupData] JSON older versions wrote
 *  - `extras.json` — optional metadata (app lock, WebDAV credentials, image index, font list)
 *  - `images/<sha256(url)>` — cached account card-face images
 *  - `fonts/<name>` — optional font files (never included unless the user opts in)
 *
 * The whole ZIP can be AES-256 encrypted with a user-supplied password. Older raw JSON backups
 * (and the legacy `.swenc` WebDAV envelope, handled by the WebDAV service) remain readable.
 */
object BackupArchive {
    const val MIME_TYPE = "application/zip"
    const val EXTENSION = ".zip"

    /** Hard ceiling for an archive read from a file picker or WebDAV. */
    const val MAX_ARCHIVE_BYTES = 256L * 1024 * 1024
    private const val MAX_BACKUP_JSON_BYTES = 2L * 1024 * 1024
    private const val MAX_EXTRAS_BYTES = 1024L * 1024
    private const val MAX_IMAGE_BYTES = 16L * 1024 * 1024
    private const val MAX_FONT_BYTES = 128L * 1024 * 1024
    private const val MAX_ENTRIES = 256
    private const val MAX_IMAGES = 200

    private const val ENTRY_BACKUP = "backup.json"
    private const val ENTRY_EXTRAS = "extras.json"
    private const val IMAGES_PREFIX = "images/"
    private const val FONTS_PREFIX = "fonts/"

    private val legacyWebDavMagic = "STARWISH-WEBDAV-BACKUP-1\n".toByteArray(Charsets.US_ASCII)
    private val safeName = Regex("[A-Za-z0-9._-]{1,128}")
    private val extrasCodec = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    class BackupPasswordRequiredException : Exception()

    class BackupPasswordException : Exception()

    fun isLegacyWebDavEnvelope(bytes: ByteArray): Boolean =
        bytes.size >= legacyWebDavMagic.size &&
            bytes.copyOfRange(0, legacyWebDavMagic.size).contentEquals(legacyWebDavMagic)

    fun isLegacyJson(bytes: ByteArray): Boolean {
        var index = 0
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            index = 3
        }
        while (index < bytes.size) {
            val byte = bytes[index].toInt() and 0xFF
            val whitespace = byte == ' '.code || byte == '\t'.code || byte == '\r'.code || byte == '\n'.code
            if (!whitespace) return byte == '{'.code
            index++
        }
        return false
    }

    /** Builds the archive bytes for [store] with the chosen [options] and optional password. */
    fun create(context: Context, store: SavingsStore, options: BackupOptions, password: String?): ByteArray {
        val backup = store.exportBackup()
        val assets = ArrayList<Pair<String, ByteArray>>()
        var extras = BackupExtras()

        if (options.appLock) {
            val settings = store.appLockSettings()
            extras = extras.copy(
                appLock = AppLockBackup(
                    enabled = settings.enabled,
                    autoLockSeconds = settings.autoLockSeconds,
                    lockOnScreenOff = settings.lockOnScreenOff,
                    allowScreenshots = settings.allowScreenshots,
                    persistUnlocked = settings.persistUnlocked,
                    lockAfterReboot = settings.lockAfterReboot,
                    biometricEnabled = settings.biometricEnabled,
                    biometricRequireConfirmation = settings.biometricRequireConfirmation,
                    biometricTimeoutSeconds = settings.biometricTimeoutSeconds,
                    autoUnlockBiometric = settings.autoUnlockBiometric,
                    pinHash = store.appLockPinHash().takeIf { it.isNotBlank() },
                    pinLength = settings.pinLength,
                ),
            )
        }

        if (options.webDavConfig) {
            val url = store.webDavBackupUrl()
            val account = store.webDavBackupAccount()
            val passwordText = decryptStored(store.encryptedWebDavBackupPassword())
            val secretText = decryptStored(store.encryptedWebDavBackupSecret())
            if (url.isNotBlank() || account.isNotBlank() || passwordText.isNotBlank() || secretText.isNotBlank()) {
                extras = extras.copy(
                    webDavBackup = WebDavCredentialsBackup(
                        url = url,
                        account = account,
                        password = passwordText.takeIf { passwordText.length <= 2048 }.orEmpty(),
                        secret = secretText.takeIf { it.length <= 2048 },
                    ),
                )
            }
        }

        if (options.accountReadConfig) {
            val url = store.webDavUrl()
            val account = store.webDavAccount()
            val passwordText = decryptStored(store.encryptedWebDavPassword())
            if (url.isNotBlank() || account.isNotBlank() || passwordText.isNotBlank()) {
                extras = extras.copy(
                    webDavRead = WebDavCredentialsBackup(
                        url = url,
                        account = account,
                        password = passwordText.takeIf { passwordText.length <= 2048 }.orEmpty(),
                    ),
                )
            }
        }

        if (options.cardImages) {
            val images = ArrayList<BackupImage>()
            val urls = backup.accounts.map { it.cardImageUrl.trim() }.filter { it.isNotBlank() }.distinct()
            for (url in urls.take(MAX_IMAGES)) {
                val file = AccountCardImages.storedFile(context, url) ?: continue
                if (!file.isFile || file.length() <= 0L || file.length() > MAX_IMAGE_BYTES) continue
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
                val fileName = AccountCardImages.fileNameFor(url)
                images += BackupImage(url, fileName)
                assets += "$IMAGES_PREFIX$fileName" to bytes
            }
            extras = extras.copy(images = images)
        }

        if (options.customFonts) {
            val names = ArrayList<String>()
            for (name in listOf(AppFonts.SERIF_FILE_NAME, AppFonts.CUSTOM_FILE_NAME)) {
                val file = File(AppFonts.directory(context), name)
                if (!file.isFile || file.length() <= 0L || file.length() > MAX_FONT_BYTES) continue
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
                names += name
                assets += "$FONTS_PREFIX$name" to bytes
            }
            extras = extras.copy(fonts = names)
        }

        val entries = ArrayList<Pair<String, ByteArray>>()
        entries += ENTRY_BACKUP to backup.toJson().toByteArray(Charsets.UTF_8)
        entries += ENTRY_EXTRAS to extrasCodec.encodeToString(extras).toByteArray(Charsets.UTF_8)
        entries += assets
        return writeBackupZip(entries, password?.takeIf { it.isNotEmpty() })
    }

    /**
     * Reads a current ZIP archive or an older raw JSON backup. Encrypted archives without a
     * password raise [BackupPasswordRequiredException]; a wrong password raises
     * [BackupPasswordException].
     */
    fun read(bytes: ByteArray, password: String? = null): BackupPayload {
        require(bytes.isNotEmpty()) { tr("backup.error_invalid_file") }
        if (isLegacyJson(bytes)) {
            require(bytes.size <= BackupData.MAX_BYTES) { tr("backup.error_over_1mb") }
            return BackupPayload(BackupData.fromJson(bytes.toString(Charsets.UTF_8)))
        }
        val entries = readBackupZip(bytes, password)
        val byName = entries.toMap()
        val backupBytes = byName[ENTRY_BACKUP]
            ?: throw IllegalArgumentException(tr("backup.error_invalid_file"))
        val backup = BackupData.fromJson(backupBytes.toString(Charsets.UTF_8))
        val extras = byName[ENTRY_EXTRAS]?.let { raw ->
            val text = raw.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            try {
                extrasCodec.decodeFromString<BackupExtras>(text)
            } catch (error: SerializationException) {
                throw IllegalArgumentException(tr("backup.error_invalid_file"), error)
            }
        }
        val sanitized = extras?.let(::validateExtras)
        val images = LinkedHashMap<String, ByteArray>()
        sanitized?.images?.forEach { image ->
            byName["$IMAGES_PREFIX${image.fileName}"]?.let { images[image.url] = it }
        }
        val fonts = LinkedHashMap<String, ByteArray>()
        sanitized?.fonts?.forEach { name ->
            byName["$FONTS_PREFIX$name"]?.let { fonts[name] = it }
        }
        return BackupPayload(backup, sanitized, images, fonts)
    }

    private fun validateExtras(extras: BackupExtras): BackupExtras {
        val images = extras.images
            .filter { safeName.matches(it.fileName) && isSupportedCardImageUrl(it.url) && it.url.isNotBlank() }
            .take(MAX_IMAGES)
        val fonts = extras.fonts.filter { it == AppFonts.SERIF_FILE_NAME || it == AppFonts.CUSTOM_FILE_NAME }
        val appLock = extras.appLock?.let { lock ->
            lock.copy(
                pinHash = lock.pinHash?.takeIf { it.length <= 512 },
                autoLockSeconds = AppLock.normalizeAutoLockSeconds(lock.autoLockSeconds),
                biometricTimeoutSeconds = AppLock.normalizeBiometricTimeoutSeconds(lock.biometricTimeoutSeconds),
                pinLength = lock.pinLength.coerceIn(0, AppLock.MAX_PIN_LENGTH),
            )
        }
        fun sanitizeCredentials(value: WebDavCredentialsBackup?): WebDavCredentialsBackup? = value?.let { config ->
            if (config.url.length > 2048 || config.account.length > 512) {
                throw IllegalArgumentException(tr("backup.error_invalid_file"))
            }
            WebDavCredentialsBackup(
                url = config.url.trim(),
                account = config.account.trim(),
                password = config.password.takeIf { it.length <= 2048 }.orEmpty(),
                secret = config.secret?.takeIf { it.length <= 2048 },
            )
        }
        return extras.copy(
            appLock = appLock,
            webDavBackup = sanitizeCredentials(extras.webDavBackup),
            webDavRead = sanitizeCredentials(extras.webDavRead),
            images = images,
            fonts = fonts,
        )
    }

    /** Replaces local data and restores every attachment present in [payload]. */
    fun applyPayload(context: Context, store: SavingsStore, payload: BackupPayload) {
        payload.images.forEach { (url, bytes) ->
            runCatching { AccountCardImages.restore(context, url, bytes) }
        }
        payload.fonts.forEach { (name, bytes) ->
            runCatching { AppFonts.restore(context, name, bytes) }
        }
        if (payload.fonts.isNotEmpty()) AppFonts.repairSerif(context)

        store.importBackup(payload.backup)

        payload.extras?.let { extras ->
            extras.webDavBackup?.let { config ->
                if (config.url.isNotBlank() || config.account.isNotBlank() ||
                    config.password.isNotBlank() || config.secret.orEmpty().isNotBlank()
                ) {
                    store.saveWebDavBackupSettings(
                        config.url,
                        config.account,
                        WebDavSettings.encryptPassword(config.password),
                        WebDavSettings.encryptPassword(config.secret.orEmpty()),
                    )
                }
            }
            extras.webDavRead?.let { config ->
                if (config.url.isNotBlank() || config.account.isNotBlank() || config.password.isNotBlank()) {
                    store.saveWebDavSettings(
                        config.url,
                        config.account,
                        WebDavSettings.encryptPassword(config.password),
                        credentialsChanged = true,
                    )
                }
            }
            extras.appLock?.let { store.restoreAppLockBackup(it) }
        }
    }

    private fun decryptStored(encrypted: String): String {
        if (encrypted.isBlank()) return ""
        return runCatching { WebDavSettings.decryptPassword(encrypted) }.getOrDefault("")
    }

    private fun entryLimit(name: String): Long? = when {
        name == ENTRY_BACKUP -> MAX_BACKUP_JSON_BYTES
        name == ENTRY_EXTRAS -> MAX_EXTRAS_BYTES
        name.startsWith(IMAGES_PREFIX) && safeName.matches(name.removePrefix(IMAGES_PREFIX)) -> MAX_IMAGE_BYTES
        name.startsWith(FONTS_PREFIX) && name.removePrefix(FONTS_PREFIX) in
            setOf(AppFonts.SERIF_FILE_NAME, AppFonts.CUSTOM_FILE_NAME) -> MAX_FONT_BYTES
        else -> null
    }

    internal fun writeBackupZip(entries: List<Pair<String, ByteArray>>, password: String?): ByteArray {
        val out = ByteArrayOutputStream()
        val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray()
        try {
            val zip = if (secret != null) ZipOutputStream(out, secret) else ZipOutputStream(out)
            zip.use { stream ->
                for ((name, bytes) in entries) {
                    val params = ZipParameters().apply {
                        fileNameInZip = name
                        compressionMethod = CompressionMethod.DEFLATE
                        if (secret != null) {
                            isEncryptFiles = true
                            encryptionMethod = EncryptionMethod.AES
                            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        }
                    }
                    stream.putNextEntry(params)
                    stream.write(bytes)
                    stream.closeEntry()
                }
            }
        } finally {
            secret?.fill('\u0000')
        }
        return out.toByteArray()
    }

    internal fun readBackupZip(bytes: ByteArray, password: String?): List<Pair<String, ByteArray>> {
        val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray()
        val result = ArrayList<Pair<String, ByteArray>>()
        val buffer = ByteArray(16 * 1024)
        try {
            val stream = ByteArrayInputStream(bytes)
            val zip = if (secret != null) ZipInputStream(stream, secret) else ZipInputStream(stream)
            zip.use { input ->
                while (true) {
                    val entry = try {
                        input.nextEntry
                    } catch (error: ZipException) {
                        throw zipFailure(bytes, secret, error)
                    } ?: break
                    val name = entry.fileName
                    if (name.endsWith("/")) continue
                    val limit = entryLimit(name) ?: continue
                    if (result.size >= MAX_ENTRIES) throw IllegalArgumentException(tr("backup.error_invalid_file"))
                    val output = ByteArrayOutputStream()
                    var total = 0L
                    while (true) {
                        val read = try {
                            input.read(buffer)
                        } catch (error: ZipException) {
                            throw zipFailure(bytes, secret, error)
                        }
                        if (read < 0) break
                        total += read
                        if (total > limit) throw IllegalArgumentException(tr("backup.error_too_large"))
                        output.write(buffer, 0, read)
                    }
                    result += name to output.toByteArray()
                }
            }
        } finally {
            secret?.fill('\u0000')
        }
        return result
    }

    private fun zipFailure(bytes: ByteArray, secret: CharArray?, error: ZipException): Exception {
        val encrypted = runCatching {
            val temp = File.createTempFile("starwish-backup-check", ".zip")
            try {
                temp.writeBytes(bytes)
                ZipFile(temp).isEncrypted
            } finally {
                temp.delete()
            }
        }.getOrDefault(false)
        return when {
            encrypted && (secret == null || secret.isEmpty()) ->
                BackupPasswordRequiredException().also { it.initCause(error) }
            encrypted -> BackupPasswordException().also { it.initCause(error) }
            else -> IllegalArgumentException(tr("backup.error_invalid_file"), error)
        }
    }
}
