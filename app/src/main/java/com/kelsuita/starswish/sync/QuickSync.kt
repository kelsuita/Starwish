package com.kelsuita.starswish.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.kelsuita.starswish.data.SavingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Whether the active network is an unmetered local connection (Wi-Fi or Ethernet). */
internal fun isOnWifi(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

internal sealed interface QuickSyncDecision {
    data object UpToDate : QuickSyncDecision
    data object UploadLocal : QuickSyncDecision
    data class UseCloud(val backup: WebDavBackup) : QuickSyncDecision
}

/**
 * Compares the local data's last change against the newest cloud backup. [knownRemoteName] is
 * the remote file this device uploaded or restored last; while that file is still the newest,
 * only a newer local edit triggers an upload. Any other newest file came from another device and
 * wins unless the local data was changed after it.
 */
internal fun decideQuickSync(
    remote: List<WebDavBackup>,
    localChangedAt: Long,
    lastBackupAt: Long,
    knownRemoteName: String?,
    toleranceMs: Long = 5_000L,
): QuickSyncDecision {
    if (remote.isEmpty()) return QuickSyncDecision.UploadLocal
    val latest = remote.sortedWith(
        compareByDescending<WebDavBackup> { it.modified }.thenByDescending { it.name },
    ).first()
    if (!knownRemoteName.isNullOrBlank() && latest.name == knownRemoteName) {
        return if (localChangedAt > lastBackupAt) QuickSyncDecision.UploadLocal
        else QuickSyncDecision.UpToDate
    }
    if (latest.modified <= 0) return QuickSyncDecision.UseCloud(latest)
    if (lastBackupAt > 0 && !knownRemoteName.isNullOrBlank()) {
        // Another device wrote a different snapshot. Never bury it with an automatic upload.
        return QuickSyncDecision.UseCloud(latest)
    }
    return if (localChangedAt > latest.modified + toleranceMs) QuickSyncDecision.UploadLocal
    else QuickSyncDecision.UseCloud(latest)
}

internal sealed interface QuickSyncOutcome {
    data object Skipped : QuickSyncOutcome
    data object UpToDate : QuickSyncOutcome
    data object AutoBackedUp : QuickSyncOutcome
    data class CloudNewer(val backup: WebDavBackup) : QuickSyncOutcome
}

/**
 * Xiaoxing-style quick sync: runs when the app returns to the foreground. If local data changed
 * since the last backup it uploads automatically; if the cloud has a newer backup it reports it
 * so the UI can ask whether to restore or overwrite. The user's Wi-Fi-only switch applies here
 * too.
 */
internal object QuickSync {
    data class CloudSource(val endpoint: Pair<String, String>, val file: WebDavBackup)
    private val syncLock = Mutex()
    private val deferred = DeferredCloudPrompts()

    fun defer(store: SavingsStore, backup: WebDavBackup) =
        deferred.defer(store.webDavBackupUrl(), store.webDavBackupAccount(), backup)

    fun isDeferred(store: SavingsStore, backup: WebDavBackup) =
        deferred.contains(store.webDavBackupUrl(), store.webDavBackupAccount(), backup)

    // A dismissed conflict remains unresolved, even if a later local edit changes the timestamps.
    fun pending(store: SavingsStore, remote: List<WebDavBackup>): Boolean =
        remote.firstOrNull()?.let { isDeferred(store, it) } == true

    suspend fun check(context: Context, store: SavingsStore): QuickSyncOutcome = withContext(Dispatchers.IO) {
        if (!store.quickSyncEnabled() || !store.webDavBackupConfigured()) return@withContext QuickSyncOutcome.Skipped
        if (store.webDavBackupWifiOnly() && !isOnWifi(context)) return@withContext QuickSyncOutcome.Skipped
        syncLock.withLock {
            WebDavBackupLock.withLock {
                val service = WebDavBackupService(store)
                val remote = service.list()
                if (pending(store, remote)) return@withContext QuickSyncOutcome.Skipped
                val decision = decideQuickSync(
                    remote = remote,
                    localChangedAt = store.lastLocalChangeAt(),
                    lastBackupAt = store.syncedChangeAt(),
                    knownRemoteName = store.quickSyncKnownRemoteName(),
                )
                when (decision) {
                    QuickSyncDecision.UpToDate -> QuickSyncOutcome.UpToDate
                    QuickSyncDecision.UploadLocal -> {
                        service.backupAutomatic()
                        QuickSyncOutcome.AutoBackedUp
                    }
                    is QuickSyncDecision.UseCloud -> QuickSyncOutcome.CloudNewer(decision.backup)
                }
            }
        }
    }

    /** Wait for preference callbacks queued by the IO-thread restore before recording its revision. */
    suspend fun <T> applyRestore(store: SavingsStore, source: CloudSource?, apply: () -> T): T =
        WebDavBackupLock.withLock {
            withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                if (source != null) require(source.endpoint == store.backupEndpoint())
                val result = apply()
                if (source != null && source.endpoint == store.backupEndpoint()) {
                    withContext(Dispatchers.Main) {
                        store.recordSync(source.file.name, store.lastLocalChangeAt())
                    }
                }
                result
            }
        }

    /** "Discard" choice: uploads the local data so it becomes the newest cloud backup. */
    suspend fun overwriteCloud(store: SavingsStore): WebDavBackup = withContext(Dispatchers.IO) {
        syncLock.withLock {
            WebDavBackupLock.withLock {
                WebDavBackupService(store).backupAutomatic()
            }
        }
    }
}
