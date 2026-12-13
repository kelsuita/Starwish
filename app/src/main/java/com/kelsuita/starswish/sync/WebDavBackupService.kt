package com.kelsuita.starswish.sync

import com.kelsuita.starswish.data.BackupData
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object WebDavBackupRemote {
    /** Kept separate from Xiaoxing's `小星记账备份/` so either feature can be used alone. */
    const val FOLDER = "Starswish/"
    const val EXTENSION = ".swenc"
    const val MAX_FILES = 30
    /** One encrypted BackupData is at most 1 MB plus the envelope and Base64-free overhead. */
    const val MAX_BYTES = 2L * 1024 * 1024

    fun fileName(now: Long): String =
        "starswish-backup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))}$EXTENSION"
}

/** Newest-first files that should be kept; the remainder is what the caller deletes. */
internal fun webDavBackupFilesToDelete(backups: List<WebDavBackup>, keep: Int = WebDavBackupRemote.MAX_FILES): List<WebDavBackup> =
    backups.sortedWith(compareByDescending<WebDavBackup> { it.modified }.thenByDescending { it.name }).drop(keep)

internal class WebDavBackupService(private val store: SavingsStore) {
    suspend fun backup(now: Long = System.currentTimeMillis()): WebDavBackup = withContext(Dispatchers.IO) {
        requireConfigured()
        val client = client()
        val plain = store.exportBackup().toJson().toByteArray(Charsets.UTF_8)
        val secret = storedSecret()
        val encrypted = try {
            WebDavBackupCrypto.encrypt(plain, secret)
        } finally {
            secret.fill('\u0000')
            plain.fill(0)
        }
        val name = WebDavBackupRemote.fileName(now)
        try {
            client.upload(WebDavBackupRemote.FOLDER, name, encrypted)
            store.setWebDavBackupLastAt(now)
            store.clearWebDavBackupFailure()
        } catch (error: Exception) {
            throw error
        } finally {
            encrypted.fill(0)
        }
        // Retention is best-effort: a server that refuses DELETE must not turn a successful
        // upload into a failed backup.
        try {
            webDavBackupFilesToDelete(client.listBackups(WebDavBackupRemote.FOLDER, WebDavBackupRemote.EXTENSION))
                .forEach { client.delete(it) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The upload already succeeded; the next backup can retry retention.
        }
        WebDavBackup(name, now, encrypted.size.toLong(), WebDavBackupRemote.FOLDER + name)
    }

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
     * Uses the locally stored secret for a normal restore. A backup made with an older password
     * raises [WebDavBackupCrypto.CryptoException]; the caller then asks the user for that password.
     */
    suspend fun restore(backup: WebDavBackup, secretText: String? = null): BackupData = withContext(Dispatchers.IO) {
        requireConfigured()
        // If the saved secret cannot be read (for example after the Keystore key changed),
        // ask for the password instead of failing the restore outright.
        val secretValue = secretText ?: runCatching { decryptStoredSecret() }.getOrNull()
        if (secretValue == null) throw WebDavBackupCrypto.CryptoException()
        val client = client()
        val encrypted = client.downloadBytes(backup, WebDavBackupRemote.MAX_BYTES)
        val secret = secretValue.toCharArray()
        val plain = try {
            WebDavBackupCrypto.decrypt(encrypted, secret)
        } finally {
            secret.fill('\u0000')
            encrypted.fill(0)
        }
        try {
            BackupData.fromJson(String(plain, Charsets.UTF_8))
        } finally {
            plain.fill(0)
        }
    }

    private suspend fun client(): WebDavClient = withContext(Dispatchers.IO) {
        val password = WebDavSettings.decryptPassword(store.encryptedWebDavBackupPassword())
        WebDavClient(store.webDavBackupUrl(), store.webDavBackupAccount(), password)
    }

    private fun storedSecret(): CharArray = decryptStoredSecret().toCharArray()

    private fun decryptStoredSecret(): String {
        val encrypted = store.encryptedWebDavBackupSecret()
        if (encrypted.isBlank()) throw IllegalArgumentException(tr("backup.webdav_secret_missing"))
        return WebDavSettings.decryptPassword(encrypted)
    }

    private fun requireConfigured() {
        require(store.webDavBackupConfigured()) { tr("backup.webdav_error_not_configured") }
    }
}
