package com.kelsuita.starswish.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import com.kelsuita.starswish.data.BackupArchive
import com.kelsuita.starswish.data.BackupOptions
import com.kelsuita.starswish.data.LocalBackupPolicy
import com.kelsuita.starswish.data.LocalBackupStamp
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.kelsuita.starswish.data.BackupPayload
import java.io.IOException

internal data class LocalBackupFile(val name: String, val modified: Long, val size: Long, val uri: Uri)

/**
 * Backups stored as ZIP archives in a user-chosen SAF folder (default suggestion
 * `Documents/Starwish/备份`). The tree URI permission is persisted so the folder can be used for
 * automatic backups without asking again.
 */
internal object LocalBackupService {
    fun defaultFolderUri(): Uri? = runCatching {
        // Open the picker at Documents; the page suggests creating Starswish/备份 there. Passing
        // a non-existent nested folder makes DocumentsUI fall back to internal-storage root.
        DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Documents",
        )
    }.getOrNull()

    fun treeUri(value: String): Uri? =
        value.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun takePersistablePermission(context: Context, treeUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess
    }

    fun folderName(context: Context, treeUri: Uri): String? = runCatching {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        context.contentResolver.query(
            docUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    fun deviceName(context: Context): String {
        val global = runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()
        return global?.takeIf { it.isNotBlank() } ?: Build.MODEL.orEmpty()
    }

    private fun treeDocumentUri(treeUri: Uri): Uri {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    }

    fun list(context: Context, treeUri: Uri): List<LocalBackupFile> {
        val resolver = context.contentResolver
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val files = ArrayList<LocalBackupFile>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modifiedIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            if (idIndex < 0 || nameIndex < 0) return@use
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIndex) ?: continue
                if (!LocalBackupPolicy.isBackupName(name)) continue
                val id = cursor.getString(idIndex) ?: continue
                files += LocalBackupFile(
                    name = name,
                    modified = if (modifiedIndex < 0 || cursor.isNull(modifiedIndex)) 0L else cursor.getLong(modifiedIndex),
                    size = if (sizeIndex < 0 || cursor.isNull(sizeIndex)) 0L else cursor.getLong(sizeIndex),
                    uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                )
            }
        } ?: throw IOException("cannot list backups")
        return files.sortedWith(compareByDescending<LocalBackupFile> { it.modified }.thenByDescending { it.name })
    }

    fun write(
        context: Context,
        treeUri: Uri,
        fileName: String,
        archive: File,
        modifiedFallback: Long = System.currentTimeMillis(),
    ): LocalBackupFile {
        val resolver = context.contentResolver
        val created = DocumentsContract.createDocument(
            resolver,
            treeDocumentUri(treeUri),
            BackupArchive.MIME_TYPE,
            fileName,
        ) ?: throw IOException("cannot create backup file")
        try {
            val out = resolver.openOutputStream(created, "wt") ?: throw IOException("cannot open backup file")
            out.use { target -> archive.inputStream().use { it.copyTo(target) } }
        } catch (error: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, created) }
            throw error
        }
        val modified = runCatching {
            resolver.query(
                created,
                arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null,
            )?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L } ?: 0L
        }.getOrDefault(0L).takeIf { it > 0L } ?: modifiedFallback
        return LocalBackupFile(fileName, modified, archive.length(), created)
    }

    fun read(context: Context, uri: Uri, password: String?): BackupPayload {
        val file = File.createTempFile("import-", ".backup", context.cacheDir)
        try {
            checkNotNull(context.contentResolver.openInputStream(uri)) { tr("backup.error_read_selected") }.use { input ->
                file.outputStream().use { out ->
                    var total = 0L
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= BackupArchive.MAX_ARCHIVE_BYTES) { tr("backup.error_too_large") }
                        out.write(buffer, 0, read)
                    }
                }
            }
            return BackupArchive.read(file, password)
        } finally {
            file.delete()
        }
    }

    fun delete(context: Context, file: LocalBackupFile) {
        DocumentsContract.deleteDocument(context.contentResolver, file.uri)
    }

    /** Writes one local backup archive and trims old files beyond the configured retention. */
    @Synchronized
    fun backupNow(
        context: Context,
        store: SavingsStore,
        treeUri: Uri,
        options: BackupOptions = BackupOptions.AUTOMATIC,
        password: String? = null,
        now: Long = System.currentTimeMillis(),
    ): LocalBackupFile {
        val name = LocalBackupPolicy.fileName(deviceName(context), now)
        val archive = BackupArchive.createFile(context, store, options, password?.takeIf { it.isNotEmpty() })
        val file = try { write(context, treeUri, name, archive, now) } finally { archive.delete() }
        if (store.localBackupTreeUri() != treeUri.toString()) return file
        store.setLocalBackupLastAt(now)
        store.clearLocalBackupFailure()
        try {
            val files = list(context, treeUri)
            if (files.none { it.uri == file.uri } || files.any { it.modified <= 0 }) return file
            val stale = LocalBackupPolicy.stampsToDelete(
                files.filter { LocalBackupPolicy.isManagedName(it.name) }
                    .map { LocalBackupStamp(it.name, it.modified) },
                store.localBackupKeep(),
            ).mapTo(HashSet()) { it.name }
            if (stale.isNotEmpty()) {
                files.filter { it.uri != file.uri && it.name in stale }.forEach { runCatching { delete(context, it) } }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The new backup is already written; retention can wait for the next run.
        }
        return file
    }

    /** Runs the automatic local backup when the interval elapsed and Wi-Fi rules allow it. */
    suspend fun autoBackupIfDue(
        context: Context,
        store: SavingsStore,
        now: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        runAutomatic(context, store, now)
    }

    @Synchronized
    private fun runAutomatic(context: Context, store: SavingsStore, now: Long): Boolean {
        val treeUri = treeUri(store.localBackupTreeUri()) ?: return false
        if (!LocalBackupPolicy.due(
                store.localBackupEnabled(),
                true,
                store.localBackupLastAt(),
                store.localBackupIntervalHours(),
                now,
            )
        ) return false
        if (store.localBackupWifiOnly() && !isOnWifi(context)) return false
        return try {
            backupNow(context, store, treeUri, now = now)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val (key, arg) = localBackupFailure(error)
            store.setLocalBackupFailure(key, arg)
            false
        }
    }

    internal fun localBackupFailure(error: Exception): Pair<String, String?> = when (error) {
        is IllegalArgumentException -> "common.operation_failed" to (error.message ?: tr("common.operation_failed"))
        is SecurityException -> "backup.local_backup_permission" to null
        is IOException -> "backup.local_backup_io_failed" to null
        else -> "common.operation_failed" to (error.message ?: tr("common.operation_failed"))
    }
}
