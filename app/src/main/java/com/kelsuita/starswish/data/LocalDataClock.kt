package com.kelsuita.starswish.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Stamps `local_data_changed_at` whenever user data or a backed-up setting changes.
 *
 * The quick sync compares this stamp with the latest cloud backup. Bookkeeping keys (WebDAV
 * credentials, backup timestamps, app-lock unlock state, update/font progress and sort orders)
 * are ignored so background work never looks like a user edit.
 */
internal object LocalDataClock {
    const val PREFS_NAME = "savings_v1"
    const val KEY_LAST_CHANGE = "local_data_changed_at"

    private val ignoredKeys = setOf(
        KEY_LAST_CHANGE,
        "noto_resume_offered",
        "balance_read_mode_migrated",
        "goal_links_v2",
        "goal_missing_accounts_migrated",
        "deleted_account_names",
        "capture",
        "candidate",
        "goal_sort",
        "vault_sort",
        "account_sort",
        "webdav_connected",
        // Refresh-on-launch writes cached quote text without a user edit.
        "hitokoto", "hitokoto_author", "hitokoto_source", "hitokoto_translation",
    )

    private val ignoredPrefixes = listOf(
        "webdav_backup_",
        "local_backup_",
        "quick_sync_",
        "backup_option_",
        "app_lock_",
        "update_",
        "noto_",
    )

    @Volatile
    private var attached = false

    // SharedPreferences keeps listeners in a WeakHashMap; hold a strong reference here.
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun attach(context: Context) {
        if (attached) return
        attached = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val changeListener = SharedPreferences.OnSharedPreferenceChangeListener { shared, key ->
            if (key == null || !shouldTrack(key)) return@OnSharedPreferenceChangeListener
            val now = System.currentTimeMillis()
            if (shared.getLong(KEY_LAST_CHANGE, 0L) != now) {
                shared.edit().putLong(KEY_LAST_CHANGE, now).apply()
            }
        }
        listener = changeListener
        prefs.registerOnSharedPreferenceChangeListener(changeListener)
    }

    internal fun shouldTrack(key: String): Boolean =
        key !in ignoredKeys && ignoredPrefixes.none { key.startsWith(it) }
}
