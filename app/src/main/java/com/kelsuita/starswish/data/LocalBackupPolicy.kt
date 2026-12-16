package com.kelsuita.starswish.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pure naming, retention and due-time rules for backups stored in a local folder. */
data class LocalBackupStamp(val name: String, val modified: Long)

object LocalBackupPolicy {
    const val PREFIX = "starswish-backup-"
    const val EXTENSION = ".zip"
    const val MAX_DEVICE_NAME_LENGTH = 32

    fun fileName(deviceName: String, now: Long): String {
        val safe = sanitizeDeviceName(deviceName)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))
        return "$PREFIX$safe-$stamp$EXTENSION"
    }

    fun sanitizeDeviceName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^\\p{L}\\p{N}_.-]+"), "-")
            .trim('-', '.', '_')
        val trimmed = cleaned.take(MAX_DEVICE_NAME_LENGTH).trim('-', '.', '_')
        return trimmed.ifEmpty { "Starwish" }
    }

    fun isBackupName(name: String): Boolean =
        name.startsWith(PREFIX, ignoreCase = true) && name.endsWith(EXTENSION, ignoreCase = true)

    /**
     * True only for files this feature created (`starswish-backup-<device>-yyyyMMdd-HHmmss.zip`).
     * Manual exports in the same folder (`starswish-backup-yyyyMMdd-HHmmss.zip`) are restorable but
     * must never be removed by local-backup retention.
     */
    fun isManagedName(name: String): Boolean = managedPattern.matches(name)

    private val managedPattern = Regex("^starswish-backup-.+-\\d{8}-\\d{6}\\.zip$", RegexOption.IGNORE_CASE)

    /** Newest-first keep rule: returns the entries beyond [keep]. */
    fun stampsToDelete(stamps: List<LocalBackupStamp>, keep: Int): List<LocalBackupStamp> =
        stamps.sortedWith(compareByDescending<LocalBackupStamp> { it.modified }.thenByDescending { it.name })
            .drop(keep.coerceAtLeast(1))

    fun due(enabled: Boolean, hasFolder: Boolean, lastAt: Long, intervalHours: Int, now: Long): Boolean {
        if (!enabled || !hasFolder) return false
        if (lastAt <= 0L || lastAt > now) return true
        val interval = intervalHours.coerceAtLeast(1) * 60L * 60L * 1000L
        return now - lastAt >= interval
    }
}
