package com.kelsuita.starswish.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.kelsuita.starswish.data.SavingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Whether the active network is Wi-Fi, including metered Wi-Fi. */
internal fun isOnWifi(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

internal sealed interface QuickSyncDecision {
    data object UpToDate : QuickSyncDecision
    data object UploadLocal : QuickSyncDecision
    data class UseCloud(val backup: WebDavBackup) : QuickSyncDecision
}

internal enum class CloudConflictReason { NEWER, DIVERGED, UNKNOWN }

private const val CLOCK_TOLERANCE_MS = 5_000L

/** A different name alone cannot establish chronology, especially on a stale DAV listing. */
internal fun cloudConflictReason(
    backup: WebDavBackup,
    remote: List<WebDavBackup>,
    knownRemoteName: String?,
    localChangedAt: Long,
    lastSyncAt: Long,
): CloudConflictReason {
    if (backup.modified <= 0) return CloudConflictReason.UNKNOWN
    val known = remote.firstOrNull { it.name == knownRemoteName }
    val baseline = maxOf(localChangedAt, lastSyncAt, known?.modified ?: 0L)
    if ((!knownRemoteName.isNullOrBlank() && (known == null || known.modified <= 0)) ||
        baseline <= 0 || backup.modified - baseline <= CLOCK_TOLERANCE_MS ||
        remote.any { it.name != backup.name && (it.modified <= 0 || it.modified >= backup.modified) }
    ) return CloudConflictReason.DIVERGED
    return CloudConflictReason.NEWER
}

internal fun decideQuickSync(
    remote: List<WebDavBackup>,
    localChangedAt: Long,
    lastBackupAt: Long,
    knownRemoteName: String?,
): QuickSyncDecision {
    if (remote.isEmpty()) return QuickSyncDecision.UploadLocal
    val known = remote.firstOrNull { it.name == knownRemoteName }
    val others = remote.filter { it.name != known?.name }
    val order = compareBy<WebDavBackup> { it.modified }.thenBy { it.name }
    val latest = others.maxWithOrNull(order)
    val undated = others.filter { it.modified <= 0 }.maxWithOrNull(order)
    if (known != null) {
        if (undated != null) return QuickSyncDecision.UseCloud(undated)
        if (latest != null && (known.modified <= 0 || latest.modified > known.modified)) {
            return if (latest.modified > 0 && localChangedAt > latest.modified) {
                QuickSyncDecision.UploadLocal
            } else {
                QuickSyncDecision.UseCloud(latest)
            }
        }
        return if (localChangedAt > lastBackupAt) QuickSyncDecision.UploadLocal
        else QuickSyncDecision.UpToDate
    }
    if (undated != null) return QuickSyncDecision.UseCloud(undated)
    val candidate = requireNotNull(latest)
    if (candidate.modified > 0 && localChangedAt > candidate.modified) {
        return QuickSyncDecision.UploadLocal
    }
    return QuickSyncDecision.UseCloud(candidate)
}

internal fun claimPendingIfPresent(store: SavingsStore, remote: List<WebDavBackup>) {
    val pending = store.quickSyncPending() ?: return
    val match = remote.firstOrNull { it.name == pending.name } ?: return
    if (pending.size <= 0L || match.length <= 0L || match.length == pending.size) {
        store.recordSync(
            name = pending.name,
            revision = pending.revision,
            at = match.modified.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )
    }
}

internal sealed interface QuickSyncOutcome {
    data object Skipped : QuickSyncOutcome
    data object UpToDate : QuickSyncOutcome
    data object AutoBackedUp : QuickSyncOutcome
    data class CloudConflict(val backup: WebDavBackup, val reason: CloudConflictReason) : QuickSyncOutcome
}

internal object QuickSync {
    data class CloudSource(val endpoint: Pair<String, String>, val file: WebDavBackup)
    private val syncLock = Mutex()
    private val deferred = DeferredCloudPrompts()

    fun defer(store: SavingsStore, backup: WebDavBackup) =
        deferred.defer(store.webDavBackupUrl(), store.webDavBackupAccount(), backup)

    fun isDeferred(store: SavingsStore, backup: WebDavBackup) =
        deferred.contains(store.webDavBackupUrl(), store.webDavBackupAccount(), backup)

    fun pending(store: SavingsStore, remote: List<WebDavBackup>): Boolean =
        remote.any { isDeferred(store, it) }

    // Null pauses both automatic paths. An empty listing after a sync may be stale.
    fun decision(store: SavingsStore, remote: List<WebDavBackup>): QuickSyncDecision? {
        claimPendingIfPresent(store, remote)
        val known = store.quickSyncKnownRemoteName()
        if (remote.isEmpty() && known.isNotBlank()) return null
        val decision = decideQuickSync(remote, store.lastLocalChangeAt(), store.syncedChangeAt(), known)
        val candidate = (decision as? QuickSyncDecision.UseCloud)?.backup
            ?: remote.maxWithOrNull(compareBy<WebDavBackup> { it.modified }.thenBy { it.name })
        if (candidate != null && candidate.name != known && isDeferred(store, candidate)) return null
        return decision
    }

    suspend fun check(context: Context, store: SavingsStore): QuickSyncOutcome = withContext(Dispatchers.IO) {
        if (!store.quickSyncEnabled() || !store.webDavBackupConfigured()) return@withContext QuickSyncOutcome.Skipped
        if (store.webDavBackupWifiOnly() && !isOnWifi(context)) return@withContext QuickSyncOutcome.Skipped
        syncLock.withLock {
            WebDavBackupLock.withLock {
                val service = WebDavBackupService(store)
                val remote = service.list()
                if (!store.quickSyncEnabled() || (store.webDavBackupWifiOnly() && !isOnWifi(context))) {
                    return@withContext QuickSyncOutcome.Skipped
                }
                when (val decision = decision(store, remote)) {
                    null -> QuickSyncOutcome.Skipped
                    QuickSyncDecision.UpToDate -> QuickSyncOutcome.UpToDate
                    QuickSyncDecision.UploadLocal -> {
                        service.backupAutomatic()
                        QuickSyncOutcome.AutoBackedUp
                    }
                    is QuickSyncDecision.UseCloud -> QuickSyncOutcome.CloudConflict(
                        decision.backup,
                        cloudConflictReason(
                            decision.backup, remote, store.quickSyncKnownRemoteName(),
                            store.lastLocalChangeAt(), store.webDavBackupLastAt(),
                        ),
                    )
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
