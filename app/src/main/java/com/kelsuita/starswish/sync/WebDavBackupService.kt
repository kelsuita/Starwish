package com.kelsuita.starswish.sync

import com.kelsuita.starswish.data.BackupArchive
import com.kelsuita.starswish.data.BackupData
import com.kelsuita.starswish.data.BackupOptions
import com.kelsuita.starswish.data.BackupPayload
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object WebDavBackupRemote {
    /** Kept separate from Xiaoxing's `小星记账备份/` so either feature can be used alone. */
    const val FOLDER = "Starswish/"
    const val EXTENSION = ".swenc"
    const val MAX_FILES = 30
    /** One backup archive (JSON, account images and optional fonts) must fit in this limit. */
    const val MAX_BYTES = BackupArchive.MAX_ARCHIVE_BYTES

    fun fileName(now: Long): String =
        "starswish-backup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))}-${java.util.UUID.randomUUID()}$EXTENSION"
}

/** Serializes uploads/restores across the worker, quick sync and manual actions. */
internal val WebDavBackupLock = Mutex()

/** Newest-first files that should be kept; the remainder is what the caller deletes. */
internal fun webDavBackupFilesToDelete(backups: List<WebDavBackup>, keep: Int = WebDavBackupRemote.MAX_FILES): List<WebDavBackup> =
    backups.sortedWith(compareByDescending<WebDavBackup> { it.modified }.thenByDescending { it.name }).drop(keep)

internal fun safeRetention(files: List<WebDavBackup>, keep: Int, uploaded: String): List<WebDavBackup> {
    val managed = files.filter { it.name.matches(Regex("starswish-backup-[0-9]{8}-[0-9]{6}(-[a-f0-9-]{36})?[.]swenc")) }
        .distinctBy { it.name }
    if (managed.none { it.name == uploaded } || managed.any { it.modified <= 0 }) return emptyList()
    return webDavBackupFilesToDelete(managed, keep.coerceAtLeast(1)).filterNot { it.name == uploaded }
}

internal class WebDavBackupService(private val store: SavingsStore) {
    /**
     * Uploads a backup archive. Manual callers pass the password typed in the export sheet (null or
     * blank means an unencrypted ZIP); automatic callers use [backupAutomatic].
     */
    suspend fun backup(
        now: Long = System.currentTimeMillis(),
        password: String? = null,
        options: BackupOptions = store.backupOptions(),
    ): WebDavBackup = withContext(Dispatchers.IO) {
        requireConfigured()
        val client = client()
        val revision = store.lastLocalChangeAt()
        val archive = BackupArchive.create(store.context(), store, options, password?.takeIf { it.isNotEmpty() })
        val size = archive.size.toLong()
        val name = WebDavBackupRemote.fileName(now)
        try {
            client.upload(WebDavBackupRemote.FOLDER, name, archive)
            store.recordSync(name, revision)
        } finally {
            archive.fill(0)
        }
        // Retention is best-effort: a server that refuses DELETE must not turn a successful
        // upload into a failed backup.
        try {
            safeRetention(
                client.listBackups(WebDavBackupRemote.FOLDER, WebDavBackupRemote.EXTENSION),
                store.webDavBackupKeep(), name,
            ).forEach { client.delete(it) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The upload already succeeded; the next backup can retry retention.
        }
        WebDavBackup(name, now, size, WebDavBackupRemote.FOLDER + name)
    }

    /** Automatic backup: uses the encryption password from the WebDAV settings when set. */
    suspend fun backupAutomatic(now: Long = System.currentTimeMillis()): WebDavBackup =
        backup(now = now, password = automaticSecret(), options = store.backupOptions())

    suspend fun list(): List<WebDavBackup> = withContext(Dispatchers.IO) {
        requireConfigured()
        try {
            client().listBackups(WebDavBackupRemote.FOLDER, WebDavBackupRemote.EXTENSION)
        } catch (error: SyncError) {
            // A fresh server has no Starswish folder yet; that is an empty list, not a failure.
            if (error.key == "webdav.error_http" && error.arg == "404") emptyList() else throw error
        }
    }

    suspend fun testConnection() = withContext(Dispatchers.IO) {
        requireConfigured()
        client().ensureFolder(WebDavBackupRemote.FOLDER)
    }

    /**
     * Proves candidate credentials against the server without persisting them, so a failed test
     * leaves the stored configuration (and the scheduler that reads it) untouched.
     */
    suspend fun testConnection(url: String, account: String, encryptedPassword: String) = withContext(Dispatchers.IO) {
        val client = WebDavClient(url, account, WebDavSettings.decryptPassword(encryptedPassword))
        try {
            client.ensureFolder(WebDavBackupRemote.FOLDER)
        } finally {
            client.close()
        }
    }

    /**
     * Downloads and decodes a remote backup. Current backups are ZIP archives; older `.swenc`
     * files keep the custom encrypted JSON envelope. When [password] is null the locally stored
     * encryption password is tried first; a missing or rejected password raises
     * [BackupArchive.BackupPasswordRequiredException] / [BackupArchive.BackupPasswordException]
     * so the caller can ask the user.
     */
    suspend fun restore(backup: WebDavBackup, password: String? = null): BackupPayload = withContext(Dispatchers.IO) {
        requireConfigured()
        val bytes = client().downloadBytes(backup, WebDavBackupRemote.MAX_BYTES)
        try {
            if (BackupArchive.isLegacyWebDavEnvelope(bytes)) {
                restoreLegacy(bytes, password)
            } else {
                restoreArchive(bytes, password)
            }
        } finally {
            bytes.fill(0)
        }
    }

    private fun restoreLegacy(bytes: ByteArray, password: String?): BackupPayload {
        val explicit = password?.takeIf { it.isNotEmpty() }
        val secret = explicit ?: storedSecretOrNull()
            ?: throw BackupArchive.BackupPasswordRequiredException()
        val chars = secret.toCharArray()
        val plain = try {
            WebDavBackupCrypto.decrypt(bytes, chars)
        } catch (error: WebDavBackupCrypto.CryptoException) {
            if (explicit == null) {
                throw BackupArchive.BackupPasswordRequiredException().also { it.initCause(error) }
            }
            throw BackupArchive.BackupPasswordException().also { it.initCause(error) }
        } finally {
            chars.fill('\u0000')
        }
        try {
            return BackupPayload(BackupData.fromJson(String(plain, Charsets.UTF_8)))
        } finally {
            plain.fill(0)
        }
    }

    private fun restoreArchive(bytes: ByteArray, password: String?): BackupPayload {
        val explicit = password?.takeIf { it.isNotEmpty() }
        val candidate = explicit ?: storedSecretOrNull()
        return try {
            BackupArchive.read(bytes, candidate)
        } catch (error: BackupArchive.BackupPasswordRequiredException) {
            if (explicit == null) throw error
            throw BackupArchive.BackupPasswordException().also { it.initCause(error) }
        } catch (error: BackupArchive.BackupPasswordException) {
            if (explicit == null) throw BackupArchive.BackupPasswordRequiredException().also { it.initCause(error) }
            throw error
        }
    }

    private suspend fun client(): WebDavClient = withContext(Dispatchers.IO) {
        val password = WebDavSettings.decryptPassword(store.encryptedWebDavBackupPassword())
        WebDavClient(store.webDavBackupUrl(), store.webDavBackupAccount(), password)
    }

    private fun automaticSecret(): String? {
        val encrypted = store.encryptedWebDavBackupSecret()
        if (encrypted.isBlank()) return null
        return runCatching { WebDavSettings.decryptPassword(encrypted) }
            .getOrNull()?.takeIf { it.isNotEmpty() }
            ?: throw SyncError("backup.webdav_secret_missing")
    }

    private fun storedSecretOrNull(): String? {
        val encrypted = store.encryptedWebDavBackupSecret()
        if (encrypted.isBlank()) return null
        return runCatching { WebDavSettings.decryptPassword(encrypted) }
            .getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun requireConfigured() {
        require(store.webDavBackupConfigured()) { tr("backup.webdav_error_not_configured") }
    }
}
