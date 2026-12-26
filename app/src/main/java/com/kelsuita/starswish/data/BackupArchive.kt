package com.kelsuita.starswish.data

import android.content.Context
import com.kelsuita.starswish.sync.WebDavSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.kelsuita.starswish.sync.WebDavBackupCrypto
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.InputStream
import java.io.OutputStream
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
) {
    companion object {
        /** Fixed defaults for background automatic backups so manual exports cannot bloat them. */
        val AUTOMATIC = BackupOptions(
            cardImages = true,
            appLock = false,
            webDavConfig = true,
            accountReadConfig = true,
            customFonts = false,
        )
    }
}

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

/** The caller owns the staged files until close. The source archive is independent. */
class BackupPayload internal constructor(
    val backup: BackupData,
    val extras: BackupExtras? = null,
    val images: Map<String, File> = emptyMap(),
    val fonts: Map<String, File> = emptyMap(),
    internal val attachmentFailures: Int = 0,
) : java.io.Closeable {
    override fun close() {
        images.values.forEach { it.delete() }
        fonts.values.forEach { it.delete() }
    }
}

object BackupArchive {
    const val MIME_TYPE = "application/zip"
    const val EXTENSION = ".zip"

    /** Hard ceiling for an archive read from a file picker or WebDAV. */
    const val MAX_ARCHIVE_BYTES = 384L * 1024 * 1024
    private const val MAX_BACKUP_JSON_BYTES = BackupData.MAX_BYTES.toLong()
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
        encodeDefaults = false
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

    /** The caller must delete the completed file after transport. */
    fun createFile(context: Context, store: SavingsStore, options: BackupOptions, password: String?): File {
        val original = store.exportBackup()
        val backup = if (options.accountReadConfig) {
            original
        } else {
            original.copy(ledgerReaderApp = null, webDavBalanceEnabled = null, starroadAutoSync = null)
        }
        val assets = linkedMapOf<String, File>()
        val encrypted = !password.isNullOrEmpty()
        var extras = BackupExtras()
        if (encrypted && options.webDavConfig) {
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

        if (encrypted && options.accountReadConfig) {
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
                val fileName = AccountCardImages.fileNameFor(url)
                images += BackupImage(url, fileName)
                assets["$IMAGES_PREFIX$fileName"] = file
            }
            extras = extras.copy(images = images)
        }

        if (options.customFonts) {
            val names = ArrayList<String>()
            for (name in listOf(AppFonts.SERIF_FILE_NAME, AppFonts.CUSTOM_FILE_NAME)) {
                val file = File(AppFonts.directory(context), name)
                if (!file.isFile || file.length() <= 0L || file.length() > MAX_FONT_BYTES) continue
                names += name
                assets["$FONTS_PREFIX$name"] = file
            }
            extras = extras.copy(fonts = names)
        }

        val file = File.createTempFile("starwish-", EXTENSION, context.cacheDir)
        try {
            writeArchive(file, backup, extras, assets, password)
            return file
        } catch (error: Throwable) {
            file.delete()
            throw error
        }
    }

    internal fun writeArchive(file: File, backup: BackupData, extras: BackupExtras, assets: Map<String, File>, password: String?) {
        val metadata = if (password.isNullOrEmpty()) {
            extras.copy(appLock = null, webDavBackup = null, webDavRead = null)
        } else extras.copy(appLock = null)
        val texts = mapOf(ENTRY_BACKUP to backup.toJson(), ENTRY_EXTRAS to extrasCodec.encodeToString(metadata))
        val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray()
        try {
            file.outputStream().buffered().use { out ->
                val zip = if (secret == null) ZipOutputStream(out) else ZipOutputStream(out, secret)
                zip.use {
                    val budget = Budget()
                    fun entry(name: String, source: InputStream) = source.use { input ->
                        zip.putNextEntry(ZipParameters().apply {
                            fileNameInZip = name
                            compressionMethod = CompressionMethod.DEFLATE
                            if (secret != null) {
                                isEncryptFiles = true
                                encryptionMethod = EncryptionMethod.AES
                                aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                            }
                        })
                        require(budget.transfer(input, zip, entryLimit(name)!!) > 0)
                        zip.closeEntry()
                    }
                    texts.forEach { (name, text) -> entry(name, text.byteInputStream()) }
                    assets.forEach { (name, asset) -> entry(name, asset.inputStream()) }
                }
            }
            require(file.length() <= MAX_ARCHIVE_BYTES) { tr("backup.error_too_large") }
        } finally {
            secret?.fill('\u0000')
        }
    }

    private class Budget {
        private var remaining = MAX_ARCHIVE_BYTES
        private val buffer = ByteArray(64 * 1024)

        fun transfer(input: InputStream, output: OutputStream?, limit: Long): Long {
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) return total
                total += count
                remaining -= count
                require(remaining >= 0 && total <= limit) { tr("backup.error_too_large") }
                output?.write(buffer, 0, count)
            }
        }
    }

    fun read(file: File, password: String? = null): BackupPayload {
        require(file.length() in 1..MAX_ARCHIVE_BYTES) { tr("backup.error_too_large") }
        file.inputStream().buffered().use { input ->
            input.mark(legacyWebDavMagic.size)
            val prefix = ByteArray(minOf(file.length(), legacyWebDavMagic.size.toLong()).toInt())
            java.io.DataInputStream(input).readFully(prefix)
            input.reset()
            if (prefix.size >= 2 && prefix[0] == 80.toByte() && prefix[1] == 75.toByte()) {
                return readZip(input, file.absoluteFile.parentFile!!, password)
            }
            val envelope = isLegacyWebDavEnvelope(prefix)
            val raw = ByteArrayOutputStream()
            Budget().transfer(input, raw, MAX_BACKUP_JSON_BYTES + if (envelope) 128 else 0)
            val bytes = raw.toByteArray()
            if (!envelope) return BackupPayload(BackupData.fromJson(bytes.decodeToString()))
            val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray() ?: throw BackupPasswordRequiredException()
            try {
                val plain = WebDavBackupCrypto.decrypt(bytes, secret)
                return try {
                    BackupPayload(BackupData.fromJson(plain.decodeToString()))
                } finally {
                    plain.fill(0)
                }
            } catch (error: WebDavBackupCrypto.CryptoException) {
                throw BackupPasswordException().also { it.initCause(error) }
            } finally {
                secret.fill('\u0000')
            }
        }
    }

    private fun readZip(input: InputStream, directory: File, password: String?): BackupPayload {
        val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray()
        val staged = mutableMapOf<String, File>()
        val seen = hashSetOf<String>()
        val budget = Budget()
        var backup: BackupData? = null
        var extras: BackupExtras? = null
        var sawCoreEntry = false
        var encrypted = true
        try {
            val zip = if (secret == null) ZipInputStream(input) else ZipInputStream(input, secret)
            zip.use {
                while (true) {
                    val header = zip.nextEntry ?: break
                    val name = header.fileName
                    require(seen.add(name) && seen.size <= MAX_ENTRIES) { tr("backup.error_invalid_file") }
                    val limit = entryLimit(name)
                    when {
                        limit == null -> budget.transfer(zip, null, MAX_ARCHIVE_BYTES)
                        name == ENTRY_BACKUP || name == ENTRY_EXTRAS -> {
                            sawCoreEntry = true
                            encrypted = encrypted && header.isEncrypted && header.encryptionMethod == EncryptionMethod.AES
                            val out = ByteArrayOutputStream()
                            budget.transfer(zip, out, limit)
                            val text = out.toString("UTF-8").removePrefix("\uFEFF")
                            if (name == ENTRY_BACKUP) backup = BackupData.fromJson(text)
                            else extras = extrasCodec.decodeFromString<BackupExtras>(text)
                        }
                        else -> {
                            val temp = File.createTempFile("starwish-", ".stage", directory)
                            staged[name] = temp
                            temp.outputStream().use { budget.transfer(zip, it, limit) }
                        }
                    }
                }
            }
            val core = requireNotNull(backup) { tr("backup.error_invalid_file") }
            val allCoreEncrypted = sawCoreEntry && encrypted
            val index = extras?.let {
                validateExtras(if (allCoreEncrypted) it else it.copy(webDavBackup = null, webDavRead = null))
            }
            val images = linkedMapOf<String, File>()
            val fonts = linkedMapOf<String, File>()
            index?.images?.forEach { image ->
                staged["$IMAGES_PREFIX${image.fileName}"]?.takeIf { it.length() > 0 }?.let { images[image.url] = it }
            }
            index?.fonts?.forEach { name ->
                staged["$FONTS_PREFIX$name"]?.takeIf { it.length() > 0 }?.let { fonts[name] = it }
            }
            val requestedImages = extras?.images.orEmpty().distinctBy { it.url to it.fileName }
            val requestedFonts = extras?.fonts.orEmpty().distinct()
            val failures = (requestedImages.size - images.size).coerceAtLeast(0) +
                (requestedFonts.size - fonts.size).coerceAtLeast(0)
            val payload = BackupPayload(core, index, images, fonts, failures)
            staged.values.removeAll((images.values + fonts.values).toSet())
            return payload
        } catch (error: ZipException) {
            if (error.type == ZipException.Type.WRONG_PASSWORD || error.message?.contains("password", true) == true) {
                if (secret == null) throw BackupPasswordRequiredException().also { it.initCause(error) }
                throw BackupPasswordException().also { it.initCause(error) }
            }
            throw IllegalArgumentException(tr("backup.error_invalid_file"), error)
        } finally {
            staged.values.forEach { it.delete() }
            secret?.fill('\u0000')
        }
    }

    private fun validateExtras(extras: BackupExtras): BackupExtras {
        val images = extras.images
            .filter { it.url.isNotBlank() && isSupportedCardImageUrl(it.url) && it.fileName == AccountCardImages.fileNameFor(it.url) }
            .distinctBy { it.url }
            .take(MAX_IMAGES)
        val fonts = extras.fonts
            .filter { it == AppFonts.SERIF_FILE_NAME || it == AppFonts.CUSTOM_FILE_NAME }
            .distinct()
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
            appLock = extras.appLock?.let { AppLockBackup(enabled = it.enabled) },
            webDavBackup = sanitizeCredentials(extras.webDavBackup),
            webDavRead = sanitizeCredentials(extras.webDavRead),
            images = images,
            fonts = fonts,
        )
    }

    internal data class RestoreResult(val attachmentFailures: Int, val pinNeedsSetup: Boolean)

    internal fun applyPayload(context: Context, store: SavingsStore, payload: BackupPayload): RestoreResult {
        fun encrypted(config: WebDavCredentialsBackup?) = config?.copy(
            password = WebDavSettings.encryptPassword(config.password),
            secret = config.secret?.let(WebDavSettings::encryptPassword),
        )
        val extras = payload.extras
        store.importBackup(payload.backup, encrypted(extras?.webDavBackup), encrypted(extras?.webDavRead))
        var failures = payload.attachmentFailures
        payload.images.forEach { (url, file) ->
            if (runCatching { AccountCardImages.restore(context, url, file) }.isFailure) failures++
        }
        payload.fonts.forEach { (name, file) ->
            if (runCatching { AppFonts.restore(context, name, file) }.isFailure) failures++
        }
        return RestoreResult(failures, extras?.appLock?.enabled == true && !store.appLockSettings().enabled)
    }

    private fun decryptStored(encrypted: String): String = WebDavSettings.decryptPassword(encrypted)

    private fun entryLimit(name: String): Long? = when {
        name == ENTRY_BACKUP -> MAX_BACKUP_JSON_BYTES
        name == ENTRY_EXTRAS -> MAX_EXTRAS_BYTES
        name.startsWith(IMAGES_PREFIX) && safeName.matches(name.removePrefix(IMAGES_PREFIX)) -> MAX_IMAGE_BYTES
        name.startsWith(FONTS_PREFIX) && name.removePrefix(FONTS_PREFIX) in
            setOf(AppFonts.SERIF_FILE_NAME, AppFonts.CUSTOM_FILE_NAME) -> MAX_FONT_BYTES
        else -> null
    }
}
