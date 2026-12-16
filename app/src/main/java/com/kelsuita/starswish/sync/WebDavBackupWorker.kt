package com.kelsuita.starswish.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kelsuita.starswish.data.BackupArchive
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Uploads one automatic backup when the last success is older than the configured interval.
 * Both the periodic worker and the app-open catch-up use this same guard, so they cannot upload
 * twice for the same interval.
 */
internal class WebDavBackupWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val store = SavingsStore(applicationContext)
        if (store.webDavBackupWifiOnly() && !isOnWifi(applicationContext)) return Result.success()
        // Claim the upload under one process-wide lock and re-check due inside it, so a manual
        // backup or quick sync that just uploaded is not duplicated.
        return WebDavBackupLock.withLock {
            if (!store.webDavBackupDue()) return@withLock Result.success()
            try {
                val service = WebDavBackupService(store)
                if (store.quickSyncEnabled()) {
                    val remote = service.list()
                    if (QuickSync.pending(store, remote) || decideQuickSync(
                            remote, store.lastLocalChangeAt(), store.webDavBackupLastAt(),
                            store.quickSyncKnownRemoteName(),
                        ) is QuickSyncDecision.UseCloud
                    ) return@withLock Result.success()
                }
                service.backupAutomatic()
                Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val failure = backupFailure(error)
                store.setWebDavBackupFailure(failure.first, failure.second)
                if (isPermanent(error)) Result.failure() else Result.retry()
            }
        }
    }
}

internal object WebDavBackupScheduler {
    private const val PERIODIC_WORK = "webdav-backup-periodic"
    private const val CATCH_UP_WORK = "webdav-backup-catch-up"

    private fun constraints(store: SavingsStore): Constraints = Constraints.Builder()
        .setRequiredNetworkType(if (store.webDavBackupWifiOnly()) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    /** Called on every app start: keeps the periodic worker in sync and catches up a missed run. */
    fun ensure(context: Context, store: SavingsStore) {
        if (!store.webDavBackupEnabled() || !store.webDavBackupConfigured()) {
            cancel(context)
            return
        }
        val manager = WorkManager.getInstance(context)
        val interval = store.webDavBackupIntervalHours().toLong().coerceAtLeast(1L)
        manager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<WebDavBackupWorker>(interval, TimeUnit.HOURS)
                .setConstraints(constraints(store))
                .build(),
        )
        if (store.webDavBackupDue()) {
            manager.enqueueUniqueWork(
                CATCH_UP_WORK,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<WebDavBackupWorker>()
                    .setConstraints(constraints(store))
                    .build(),
            )
        }
    }

    fun cancel(context: Context) {
        val manager = WorkManager.getInstance(context)
        manager.cancelUniqueWork(PERIODIC_WORK)
        manager.cancelUniqueWork(CATCH_UP_WORK)
    }
}

internal fun backupFailure(error: Exception): Pair<String, String?> = when (error) {
    is SyncError -> error.key to error.arg
    is BackupArchive.BackupPasswordException,
    is BackupArchive.BackupPasswordRequiredException -> "backup.webdav_decrypt_failed" to null
    is WebDavBackupCrypto.CryptoException -> "backup.webdav_decrypt_failed" to null
    is IOException -> "backup.webdav_connection_failed" to null
    is IllegalArgumentException -> "common.operation_failed" to error.message
    else -> "common.operation_failed" to (error.message ?: tr("common.operation_failed"))
}

internal fun isPermanent(error: Exception): Boolean = when (error) {
    is BackupArchive.BackupPasswordException,
    is BackupArchive.BackupPasswordRequiredException -> true
    is WebDavBackupCrypto.CryptoException -> true
    is IllegalArgumentException -> true
    is SyncError -> error.key in setOf(
        "webdav.error_auth", "webdav.error_credentials", "webdav.error_https",
        "webdav.error_url", "webdav.error_host", "webdav.error_no_backup",
    )
    else -> false
}
