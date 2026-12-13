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
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Uploads one encrypted backup when the last success is at least a day old. Both the periodic
 * worker and the app-open catch-up use this same guard, so they cannot upload twice in a day.
 */
internal class WebDavBackupWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val store = SavingsStore(applicationContext)
        // The periodic worker and the app-open catch-up can run at the same time. Claim the
        // upload under one process-wide lock and re-check due inside it, so the second runner
        // sees the fresh timestamp and skips instead of uploading the same day twice.
        return backupMutex.withLock {
            if (!store.webDavBackupDue()) return@withLock Result.success()
            try {
                WebDavBackupService(store).backup()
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

    private companion object {
        val backupMutex = Mutex()
    }
}

internal object WebDavBackupScheduler {
    private const val PERIODIC_WORK = "webdav-backup-periodic"
    private const val CATCH_UP_WORK = "webdav-backup-catch-up"
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Called on every app start: keeps the daily worker armed and catches up after a missed day. */
    fun ensure(context: Context, store: SavingsStore) {
        if (!store.webDavBackupEnabled()) {
            cancel(context)
            return
        }
        val manager = WorkManager.getInstance(context)
        manager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WebDavBackupWorker>(24, TimeUnit.HOURS)
                .setConstraints(network)
                .build(),
        )
        if (store.webDavBackupDue()) {
            manager.enqueueUniqueWork(
                CATCH_UP_WORK,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<WebDavBackupWorker>()
                    .setConstraints(network)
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
    is WebDavBackupCrypto.CryptoException -> "backup.webdav_decrypt_failed" to null
    is IOException -> "backup.webdav_connection_failed" to null
    is IllegalArgumentException -> "common.operation_failed" to error.message
    else -> "common.operation_failed" to (error.message ?: tr("common.operation_failed"))
}

private fun isPermanent(error: Exception): Boolean = when (error) {
    is WebDavBackupCrypto.CryptoException -> true
    is IllegalArgumentException -> true
    is SyncError -> error.key in setOf(
        "webdav.error_auth", "webdav.error_credentials", "webdav.error_https",
        "webdav.error_url", "webdav.error_host", "webdav.error_no_backup",
    )
    else -> false
}
