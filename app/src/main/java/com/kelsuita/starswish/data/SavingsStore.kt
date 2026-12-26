package com.kelsuita.starswish.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import com.kelsuita.starswish.sync.LedgerReaderApp
import com.kelsuita.starswish.sync.WebDavImportPlan
import com.kelsuita.starswish.sync.resolveInitialLedgerReaderApp
import org.json.JSONArray
import org.json.JSONObject

data class SortSettings(
    val criterion: Int = -1,
    val descending: Boolean = false,
    val manualOrder: List<String>? = null,
)

internal enum class SortList(val key: String) {
    GOALS("goal_sort"), VAULT("vault_sort"), ACCOUNTS("account_sort"),
}

internal data class PendingSync(val name: String, val revision: Long, val size: Long)

data class WebDavBackupFailure(val key: String, val arg: String?)

/** One private preference file. Writes update memory immediately and flush to disk asynchronously. */
class SavingsStore(context: Context) {
    companion object {
        /** Hard cap enforced by [saveAccount]; the WebDAV picker checks it before creating accounts. */
        const val MAX_ACCOUNTS = 50
        const val DEFAULT_BACKUP_INTERVAL_HOURS = 24
        const val MAX_BACKUP_INTERVAL_HOURS = 168
        const val DEFAULT_BACKUP_KEEP = 30
        const val MAX_BACKUP_KEEP = 200
        // The activity, the accessibility service and the backup worker each own a store for the
        // same file. One process-wide lock guards every read-modify-write so concurrent instances
        // cannot lose updates; the parsed lists are cached once per process.
        private val StoreLock = Any()
        private val FavoriteLock = Any()
        private var accountsCache: List<BankAccount>? = null
        private var goalsCache: List<SavingGoal>? = null

        private fun invalidateAccounts() { synchronized(StoreLock) { accountsCache = null } }
        private fun invalidateGoals() { synchronized(StoreLock) { goalsCache = null } }
    }
    private val prefs = context.applicationContext.getSharedPreferences("savings_v1", Context.MODE_PRIVATE)
    private val appContext = context.applicationContext
    internal fun context(): Context = appContext
    private val blurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun predictiveBackEnabled(): Boolean = prefs.getBoolean("predictive_back_enabled", true)
    fun developerModeEnabled(): Boolean = prefs.getBoolean("developer_mode", false)
    fun setDeveloperMode(enabled: Boolean) {
        prefs.edit().putBoolean("developer_mode", enabled).apply()
    }

    /** Keys owned by Developer options; add new developer settings here so turning it off resets them. */
    private val developerOptionKeys = listOf("liquid_bar_blur_radius", "ios_bar_blur_radius")

    /** Restores every Developer options setting to its default when the mode is switched off. */
    fun resetDeveloperOptions() {
        val editor = prefs.edit()
        developerOptionKeys.forEach { editor.remove(it) }
        editor.apply()
    }
    /** Blur radius of the liquid glass bar. The legacy key is still read so an existing choice
     *  survives the rename; it is dropped as soon as the new key is written. */
    fun liquidBarBlurRadius(): Int {
        val raw = when {
            prefs.contains("liquid_bar_blur_radius") -> prefs.getInt("liquid_bar_blur_radius", LIQUID_BAR_BLUR_DEFAULT_PX)
            prefs.contains("ios_bar_blur_radius") -> prefs.getInt("ios_bar_blur_radius", LIQUID_BAR_BLUR_DEFAULT_PX)
            else -> LIQUID_BAR_BLUR_DEFAULT_PX
        }
        return raw.coerceIn(0, LIQUID_BAR_BLUR_MAX_PX)
    }
    fun setLiquidBarBlurRadius(radius: Int) {
        prefs.edit()
            .putInt("liquid_bar_blur_radius", radius.coerceIn(0, LIQUID_BAR_BLUR_MAX_PX))
            .remove("ios_bar_blur_radius")
            .apply()
    }
    fun ledgerReaderApp(accessibilityEnabled: Boolean = false): LedgerReaderApp =
        resolveInitialLedgerReaderApp(
            storedId = if (prefs.contains("ledger_reader_app")) prefs.getString("ledger_reader_app", null) else null,
            webDavBalanceEnabled = webDavBalanceEnabled(),
            hasWebDavReadCredentials = webDavUrl().isNotBlank() || webDavAccount().isNotBlank() ||
                encryptedWebDavPassword().isNotBlank(),
            accessibilityEnabled = accessibilityEnabled,
        )

    fun setLedgerReaderApp(app: LedgerReaderApp) {
        prefs.edit().putString("ledger_reader_app", app.id).apply()
    }

    fun starroadAutoSync(): Boolean = prefs.getBoolean("starroad_auto_sync", false)
    fun setStarroadAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean("starroad_auto_sync", enabled).apply()
    }

    fun webDavBalanceEnabled(): Boolean = prefs.getBoolean("webdav_balance_enabled", false)
    fun setWebDavBalanceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("webdav_balance_enabled", enabled).apply()
    }
    fun webDavUrl(): String = prefs.getString("webdav_url", "").orEmpty()
    fun webDavAccount(): String = prefs.getString("webdav_account", "").orEmpty()
    fun encryptedWebDavPassword(): String = prefs.getString("webdav_password", "").orEmpty()
    /** Connected means saved credentials plus at least one confirmed balance import. */
    fun webDavConnected(): Boolean = prefs.getBoolean("webdav_connected", false) &&
        webDavAccount().isNotBlank() && encryptedWebDavPassword().isNotBlank()
    fun markWebDavDisconnected() {
        prefs.edit().putBoolean("webdav_connected", false).apply()
    }
    /**
     * Saves credentials. [credentialsChanged] is decided by the caller because the stored
     * password is encrypted with a random IV, so comparing ciphertext would always report a
     * change even when the plaintext is identical.
     */
    fun saveWebDavSettings(url: String, account: String, encryptedPassword: String, credentialsChanged: Boolean) {
        val editor = prefs.edit().putString("webdav_url", url.trim())
            .putString("webdav_account", account.trim())
            .putString("webdav_password", encryptedPassword)
        if (credentialsChanged) editor.putBoolean("webdav_connected", false)
        editor.apply()
    }
    fun webDavBackupEnabled(): Boolean = prefs.getBoolean("webdav_backup_enabled", false)
    fun setWebDavBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("webdav_backup_enabled", enabled).apply()
    }
    fun webDavBackupUrl(): String = prefs.getString("webdav_backup_url", "").orEmpty()
    fun webDavBackupAccount(): String = prefs.getString("webdav_backup_account", "").orEmpty()
    fun encryptedWebDavBackupPassword(): String = prefs.getString("webdav_backup_password", "").orEmpty()
    fun encryptedWebDavBackupSecret(): String = prefs.getString("webdav_backup_secret", "").orEmpty()
    fun webDavBackupConfigured(): Boolean =
        webDavBackupUrl().isNotBlank() && webDavBackupAccount().isNotBlank() &&
            encryptedWebDavBackupPassword().isNotBlank()
    fun saveWebDavBackupSettings(url: String, account: String, encryptedPassword: String, encryptedSecret: String) {
        val endpointChanged = webDavBackupUrl() != url.trim() || webDavBackupAccount() != account.trim()
        val editor = prefs.edit()
            .putString("webdav_backup_url", url.trim())
            .putString("webdav_backup_account", account.trim())
            .putString("webdav_backup_password", encryptedPassword)
            .putString("webdav_backup_secret", encryptedSecret)
        if (endpointChanged) {
            // A different server/account has its own backup history; never compare against the
            // previous endpoint's last upload or filename.
            editor.remove("quick_sync_remote_name").remove("quick_sync_revision")
                .remove("webdav_backup_last_at")
                .remove("quick_sync_pending_name").remove("quick_sync_pending_revision")
                .remove("quick_sync_pending_size")
        }
        editor.apply()
    }
    fun webDavBackupIntervalHours(): Int =
        prefs.getInt("webdav_backup_interval_hours", DEFAULT_BACKUP_INTERVAL_HOURS)
            .coerceIn(1, MAX_BACKUP_INTERVAL_HOURS)
    fun setWebDavBackupIntervalHours(hours: Int) {
        prefs.edit().putInt("webdav_backup_interval_hours", hours.coerceIn(1, MAX_BACKUP_INTERVAL_HOURS)).apply()
    }
    fun webDavBackupKeep(): Int =
        prefs.getInt("webdav_backup_keep", DEFAULT_BACKUP_KEEP).coerceIn(1, MAX_BACKUP_KEEP)
    fun setWebDavBackupKeep(count: Int) {
        prefs.edit().putInt("webdav_backup_keep", count.coerceIn(1, MAX_BACKUP_KEEP)).apply()
    }
    fun webDavBackupWifiOnly(): Boolean = prefs.getBoolean("webdav_backup_wifi_only", false)
    fun setWebDavBackupWifiOnly(wifiOnly: Boolean) {
        prefs.edit().putBoolean("webdav_backup_wifi_only", wifiOnly).apply()
    }
    fun quickSyncEnabled(): Boolean = prefs.getBoolean("quick_sync_enabled", false)
    fun setQuickSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("quick_sync_enabled", enabled).apply()
    }
    fun quickSyncKnownRemoteName(): String = prefs.getString("quick_sync_remote_name", "").orEmpty()
    internal fun quickSyncPending(): PendingSync? {
        val name = prefs.getString("quick_sync_pending_name", "").orEmpty()
        if (name.isBlank()) return null
        return PendingSync(
            name = name,
            revision = prefs.getLong("quick_sync_pending_revision", 0L),
            size = prefs.getLong("quick_sync_pending_size", 0L),
        )
    }
    fun recordPendingSync(name: String, revision: Long, size: Long) {
        prefs.edit().putString("quick_sync_pending_name", name)
            .putLong("quick_sync_pending_revision", revision)
            .putLong("quick_sync_pending_size", size).apply()
    }
    fun clearPendingSync() {
        prefs.edit().remove("quick_sync_pending_name").remove("quick_sync_pending_revision")
            .remove("quick_sync_pending_size").apply()
    }
    fun lastLocalChangeAt(): Long = prefs.getLong(LocalDataClock.KEY_LAST_CHANGE, 0L)
    fun webDavBackupLastAt(): Long = prefs.getLong("webdav_backup_last_at", 0L)
    fun syncedChangeAt(): Long = prefs.getLong("quick_sync_revision", webDavBackupLastAt())
    fun backupEndpoint() = webDavBackupUrl().trimEnd('/') to webDavBackupAccount()

    fun recordSync(name: String, revision: Long, at: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("webdav_backup_last_at", at).putString("quick_sync_remote_name", name)
            .putLong("quick_sync_revision", revision)
            .remove("quick_sync_pending_name").remove("quick_sync_pending_revision")
            .remove("quick_sync_pending_size")
            .remove("webdav_backup_error_key").remove("webdav_backup_error_arg").apply()
    }
    fun webDavBackupLastFailure(): WebDavBackupFailure? {
        val key = prefs.getString("webdav_backup_error_key", "").orEmpty()
        return key.takeIf { it.isNotBlank() }?.let {
            WebDavBackupFailure(it, prefs.getString("webdav_backup_error_arg", null))
        }
    }
    fun setWebDavBackupFailure(key: String, arg: String? = null) {
        prefs.edit()
            .putString("webdav_backup_error_key", key)
            .apply { if (arg == null) remove("webdav_backup_error_arg") else putString("webdav_backup_error_arg", arg) }
            .apply()
    }
    fun clearWebDavBackupFailure() {
        prefs.edit().remove("webdav_backup_error_key").remove("webdav_backup_error_arg").apply()
    }
    fun webDavBackupDue(now: Long = System.currentTimeMillis()): Boolean =
        webDavBackupEnabled() && webDavBackupConfigured() &&
            (webDavBackupLastAt() <= 0L || now - webDavBackupLastAt() >=
                webDavBackupIntervalHours() * 60L * 60L * 1000L)

    fun localBackupEnabled(): Boolean = prefs.getBoolean("local_backup_enabled", false)
    fun setLocalBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("local_backup_enabled", enabled).apply()
    }
    fun localBackupTreeUri(): String = prefs.getString("local_backup_tree_uri", "").orEmpty()
    fun setLocalBackupTreeUri(uri: String) {
        prefs.edit().putString("local_backup_tree_uri", uri).apply()
    }
    fun localBackupFolderName(): String = prefs.getString("local_backup_folder_name", "").orEmpty()
    fun setLocalBackupFolderName(name: String) {
        prefs.edit().putString("local_backup_folder_name", name).apply()
    }
    fun localBackupIntervalHours(): Int =
        prefs.getInt("local_backup_interval_hours", DEFAULT_BACKUP_INTERVAL_HOURS)
            .coerceIn(1, MAX_BACKUP_INTERVAL_HOURS)
    fun setLocalBackupIntervalHours(hours: Int) {
        prefs.edit().putInt("local_backup_interval_hours", hours.coerceIn(1, MAX_BACKUP_INTERVAL_HOURS)).apply()
    }
    fun localBackupKeep(): Int =
        prefs.getInt("local_backup_keep", DEFAULT_BACKUP_KEEP).coerceIn(1, MAX_BACKUP_KEEP)
    fun setLocalBackupKeep(count: Int) {
        prefs.edit().putInt("local_backup_keep", count.coerceIn(1, MAX_BACKUP_KEEP)).apply()
    }
    fun localBackupWifiOnly(): Boolean = prefs.getBoolean("local_backup_wifi_only", false)
    fun setLocalBackupWifiOnly(wifiOnly: Boolean) {
        prefs.edit().putBoolean("local_backup_wifi_only", wifiOnly).apply()
    }
    fun localBackupLastAt(): Long = prefs.getLong("local_backup_last_at", 0L)
    fun setLocalBackupLastAt(at: Long) {
        prefs.edit().putLong("local_backup_last_at", at).apply()
    }
    fun localBackupLastFailure(): WebDavBackupFailure? {
        val key = prefs.getString("local_backup_error_key", "").orEmpty()
        return key.takeIf { it.isNotBlank() }?.let {
            WebDavBackupFailure(it, prefs.getString("local_backup_error_arg", null))
        }
    }
    fun setLocalBackupFailure(key: String, arg: String? = null) {
        prefs.edit()
            .putString("local_backup_error_key", key)
            .apply { if (arg == null) remove("local_backup_error_arg") else putString("local_backup_error_arg", arg) }
            .apply()
    }
    fun clearLocalBackupFailure() {
        prefs.edit().remove("local_backup_error_key").remove("local_backup_error_arg").apply()
    }
    fun localBackupDue(now: Long = System.currentTimeMillis()): Boolean =
        localBackupEnabled() && localBackupTreeUri().isNotBlank() &&
            (localBackupLastAt() <= 0L || now - localBackupLastAt() >=
                localBackupIntervalHours() * 60L * 60L * 1000L)

    fun backupOptions(): BackupOptions = BackupOptions(
        cardImages = prefs.getBoolean("backup_option_card_images", true),
        appLock = prefs.getBoolean("backup_option_app_lock", true),
        webDavConfig = prefs.getBoolean("backup_option_webdav", true),
        accountReadConfig = prefs.getBoolean("backup_option_account_read", true),
        customFonts = prefs.getBoolean("backup_option_custom_fonts", false),
    )
    fun saveBackupOptions(options: BackupOptions) {
        prefs.edit()
            .putBoolean("backup_option_card_images", options.cardImages)
            .putBoolean("backup_option_app_lock", options.appLock)
            .putBoolean("backup_option_webdav", options.webDavConfig)
            .putBoolean("backup_option_account_read", options.accountReadConfig)
            .putBoolean("backup_option_custom_fonts", options.customFonts)
            .apply()
    }

    fun hitokoto(): String? = prefs.getString("hitokoto", null)
    fun hitokotoAuthor(): String? = prefs.getString("hitokoto_author", null)
    fun hitokotoSource(): String? = prefs.getString("hitokoto_source", null)
    fun hitokotoTranslation(): String? = prefs.getString("hitokoto_translation", null)
    fun savedQuote(): SentenceQuote? = hitokoto()?.let {
        SentenceQuote(it, hitokotoAuthor(), hitokotoSource(), hitokotoTranslation())
    }
    fun saveQuote(value: SentenceQuote) {
        prefs.edit()
            .putString("hitokoto", value.text)
            .putString("hitokoto_author", value.author)
            .putString("hitokoto_source", value.source)
            .putString("hitokoto_translation", value.translation)
            .apply()
    }

    /** Saved quotes, newest first. [addFavoriteQuote] rejects a duplicate body. */
    fun favoriteQuotes(): List<FavoriteQuote> = synchronized(FavoriteLock) {
        readArray("favorites").let { array ->
            (0 until array.length()).mapNotNull { i ->
                runCatching { array.getJSONObject(i) }.getOrNull()?.let(::favoriteQuoteFrom)
            }
        }.sortedByDescending { it.savedAt }
    }

    /** Returns false when the same sentence is already saved. */
    fun addFavoriteQuote(quote: FavoriteQuote): Boolean = synchronized(FavoriteLock) {
        val text = quote.text.trim()
        val current = favoriteQuotes()
        if (text.isEmpty() || current.any { it.text == text }) {
            false
        } else {
            val saved = quote.copy(text = text, savedAt = quote.savedAt.takeIf { it > 0L }
                ?: System.currentTimeMillis())
            prefs.edit().putString("favorites", favoriteQuotesJson(listOf(saved) + current).toString())
                .apply()
            true
        }
    }

    fun removeFavoriteQuote(text: String) = synchronized(FavoriteLock) {
        val updated = favoriteQuotes().filterNot { it.text == text.trim() }
        prefs.edit().putString("favorites", favoriteQuotesJson(updated).toString()).apply()
    }

    fun clearFavoriteQuotes() = synchronized(FavoriteLock) {
        prefs.edit().putString("favorites", "[]").apply()
    }

    fun quoteStyle(): QuoteStyle {
        val fontSize = prefs.getFloat("quote_font_size", QuoteStyle.DEFAULT_FONT_SIZE_SP)
        return QuoteStyle(
            fontSizeSp = fontSize,
            letterSpacingSp = prefs.getFloat("quote_letter_spacing", QuoteStyle.DEFAULT_LETTER_SPACING_SP),
            lineHeightScale = prefs.getFloat("quote_line_height", QuoteStyle.DEFAULT_LINE_HEIGHT_SCALE),
            attributionFontSizeSp = prefs.getFloat("quote_attribution_font_size",
                QuoteStyle.defaultAttributionFontSize(fontSize)),
            indentFirstLine = prefs.getBoolean("quote_indent_first_line", false),
            showAuthor = prefs.getBoolean("quote_show_author", false),
            showSource = prefs.getBoolean("quote_show_source", false),
            italicAttribution = prefs.getBoolean("quote_italic_attribution", false),
        ).normalized()
    }
    fun saveQuoteStyle(value: QuoteStyle) {
        val style = value.normalized()
        prefs.edit()
            .putFloat("quote_font_size", style.fontSizeSp)
            .putFloat("quote_letter_spacing", style.letterSpacingSp)
            .putFloat("quote_line_height", style.lineHeightScale)
            .putFloat("quote_attribution_font_size", style.attributionFontSizeSp)
            .putBoolean("quote_indent_first_line", style.indentFirstLine)
            .putBoolean("quote_show_author", style.showAuthor)
            .putBoolean("quote_show_source", style.showSource)
            .putBoolean("quote_italic_attribution", style.italicAttribution)
            .apply()
    }

    /**
     * Quote (一言) choice. Null means the user has not chosen yet, so the effective default
     * follows the UI language (on for Chinese, off elsewhere). A stored value is the user's
     * explicit choice and is preserved when the language changes.
     */
    fun quoteEnabled(): Boolean? =
        if (prefs.contains("quote_enabled")) prefs.getBoolean("quote_enabled", true) else null
    fun saveQuoteEnabled(value: Boolean) {
        prefs.edit().putBoolean("quote_enabled", value).apply()
    }

    fun quoteInteraction(): QuoteInteraction = QuoteInteraction(
        refreshOnLaunch = prefs.getBoolean("quote_refresh_on_launch", true),
        tapToRefresh = prefs.getBoolean("quote_tap_to_refresh", true),
    )
    fun saveQuoteInteraction(value: QuoteInteraction) {
        prefs.edit()
            .putBoolean("quote_refresh_on_launch", value.refreshOnLaunch)
            .putBoolean("quote_tap_to_refresh", value.tapToRefresh)
            .apply()
    }

    fun quotePlacement(): QuotePlacement = QuotePlacement(
        showOnHome = prefs.getBoolean("quote_show_on_home", true),
        showOnSettingsTop = prefs.getBoolean("quote_show_on_settings_top", false),
    ).normalized()
    fun saveQuotePlacement(value: QuotePlacement) {
        val normalized = value.normalized()
        prefs.edit()
            .putBoolean("quote_show_on_home", normalized.showOnHome)
            .putBoolean("quote_show_on_settings_top", normalized.showOnSettingsTop)
            .apply()
    }

    /** Older installs stored one service; that choice becomes the initial single selection. */
    fun quoteServices(): QuoteServiceSelection {
        if (!prefs.contains("quote_services_all") && !prefs.contains("quote_services")) {
            val stored = prefs.getInt("quote_service", QuoteService.HITOKOTO.storedValue)
            val legacy = QuoteService.entries.firstOrNull { it.storedValue == stored } ?: QuoteService.HITOKOTO
            return QuoteServiceSelection(all = false, selected = setOf(legacy))
        }
        val all = prefs.getBoolean("quote_services_all", true)
        val selected = prefs.getStringSet("quote_services", emptySet()).orEmpty()
            .mapNotNull { name -> QuoteService.entries.firstOrNull { it.name == name } }
            .toSet()
        return QuoteServiceSelection(all = all, selected = selected).normalized()
    }
    fun saveQuoteServices(value: QuoteServiceSelection) {
        val normalized = value.normalized()
        prefs.edit()
            .putBoolean("quote_services_all", normalized.all)
            .putStringSet("quote_services", normalized.selected.map { it.name }.toSet())
            // Keep the legacy integer current so an older build still opens on a usable service.
            .putInt("quote_service", normalized.services().first().storedValue)
            .apply()
    }

    /** Null means the Behind the Quotes language follows the app language. */
    fun quoteLanguage(): QuoteLanguage? =
        prefs.getString("quote_language", null)?.let { name ->
            QuoteLanguage.entries.firstOrNull { it.name == name }
        }
    fun saveQuoteLanguage(value: QuoteLanguage) {
        prefs.edit().putString("quote_language", value.name).apply()
    }

    fun quoteSentenceTypes(): QuoteSentenceTypes = QuoteSentenceTypes(
        all = prefs.getBoolean("quote_sentence_types_all", true),
        selected = prefs.getStringSet("quote_sentence_types", emptySet()).orEmpty().toSet(),
    ).normalized()
    fun saveQuoteSentenceTypes(value: QuoteSentenceTypes) {
        val normalized = value.normalized()
        prefs.edit()
            .putBoolean("quote_sentence_types_all", normalized.all)
            .putStringSet("quote_sentence_types", normalized.selected)
            .apply()
    }

    /** UI language index: an index into [AppLanguage.entries]. */
    fun language(): Int {
        if (prefs.contains("language_v2")) return prefs.getInt("language_v2", 0).coerceIn(0, AppLanguage.entries.lastIndex)
        // Builds before the follow-system option stored 0..2 directly; shift those by one so an
        // explicit choice survives the update instead of silently becoming "follow system".
        val legacy = if (prefs.contains("language")) prefs.getInt("language", 1) else -1
        return if (legacy in 0..2) legacy + 1 else 0
    }
    fun saveLanguage(value: Int) {
        require(value in AppLanguage.entries.indices)
        prefs.edit().putInt("language_v2", value).apply()
    }

    /**
     * The app lock never stores the PIN itself: [AppLock.hashPin] keeps a salted digest, so a
     * copy of `savings_v1` (including a WebDAV backup) cannot reveal it. [AppLockSettings.hasPin]
     * comes from the stored digest rather than a separate flag, so the two can never disagree.
     */
    fun appLockSettings(): AppLockSettings {
        val pin = prefs.getString("app_lock_pin", "").orEmpty()
        return AppLockSettings(
            enabled = prefs.getBoolean("app_lock_enabled", false),
            autoLockSeconds = AppLock.normalizeAutoLockSeconds(
                prefs.getInt("app_lock_auto_lock", AppLock.DEFAULT_AUTO_LOCK_SECONDS),
            ),
            lockOnScreenOff = prefs.getBoolean("app_lock_screen_off", true),
            allowScreenshots = prefs.getBoolean("app_lock_allow_screenshots", true),
            persistUnlocked = prefs.getBoolean("app_lock_persist", false),
            lockAfterReboot = prefs.getBoolean("app_lock_lock_after_reboot", true),
            biometricEnabled = prefs.getBoolean("app_lock_biometric", false),
            biometricRequireConfirmation = prefs.getBoolean("app_lock_biometric_confirm", false),
            biometricTimeoutSeconds = AppLock.normalizeBiometricTimeoutSeconds(
                prefs.getLong("app_lock_biometric_timeout", AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS),
            ),
            autoUnlockBiometric = prefs.getBoolean("app_lock_auto_biometric", true),
            hasPin = pin.isNotBlank(),
            pinLength = prefs.getInt("app_lock_pin_length", 0),
        )
    }

    fun setAppLockEnabled(
        enabled: Boolean,
        bootCount: Int = -1,
        markPinVerified: Boolean = false,
    ): Boolean = synchronized(StoreLock) {
        if (!enabled) return@synchronized clearAppLockPin()
        if (prefs.getString("app_lock_pin", "").isNullOrBlank()) return@synchronized false
        val editor = prefs.edit().putBoolean("app_lock_enabled", true)
        if (markPinVerified) {
            editor.putLong("app_lock_pin_last_at", System.currentTimeMillis())
        }
        editor.remove("app_lock_background_at")
            // The old device-credential method is gone; drop the obsolete choice.
            .remove("app_lock_mode")
        if (prefs.getBoolean("app_lock_persist", false)) {
            editor.putBoolean("app_lock_unlocked_persist", true)
                .putLong("app_lock_persist_elapsed", SystemClock.elapsedRealtime())
                .putInt("app_lock_persist_boot_count", bootCount)
        } else {
            editor.remove("app_lock_unlocked_persist")
                .remove("app_lock_persist_elapsed")
                .remove("app_lock_persist_boot_count")
        }
        editor.commit()
    }

    fun setAppLockAutoLockSeconds(seconds: Int) {
        prefs.edit().putInt("app_lock_auto_lock", AppLock.normalizeAutoLockSeconds(seconds)).apply()
    }

    fun setAppLockLockOnScreenOff(lock: Boolean) {
        prefs.edit().putBoolean("app_lock_screen_off", lock).apply()
    }

    fun setAppLockAllowScreenshots(allow: Boolean) {
        prefs.edit().putBoolean("app_lock_allow_screenshots", allow).apply()
    }

    fun setAppLockPersistUnlocked(persist: Boolean) {
        val editor = prefs.edit().putBoolean("app_lock_persist", persist)
        if (!persist) {
            editor.remove("app_lock_unlocked_persist")
                .remove("app_lock_persist_elapsed")
                .remove("app_lock_persist_boot_count")
        }
        editor.apply()
    }

    fun setAppLockLockAfterReboot(lock: Boolean) {
        prefs.edit().putBoolean("app_lock_lock_after_reboot", lock).apply()
    }

    fun setAppLockBiometricEnabled(enabled: Boolean) {
        val editor = prefs.edit().putBoolean("app_lock_biometric", enabled)
        if (!enabled) editor.remove("app_lock_biometric_last")
        editor.apply()
    }

    fun setAppLockBiometricRequireConfirmation(require: Boolean) {
        prefs.edit().putBoolean("app_lock_biometric_confirm", require).apply()
    }

    fun setAppLockBiometricTimeoutSeconds(seconds: Long) {
        prefs.edit().putLong(
            "app_lock_biometric_timeout",
            AppLock.normalizeBiometricTimeoutSeconds(seconds),
        ).apply()
    }

    fun setAppLockAutoUnlockBiometric(enabled: Boolean) {
        prefs.edit().putBoolean("app_lock_auto_biometric", enabled).apply()
    }

    /** True when the user chose to keep the unlocked state across process death. */
    fun appLockPersistedUnlock(): Boolean = prefs.getBoolean("app_lock_unlocked_persist", false)

    /** Elapsed-realtime stamp from the last persisted unlock; a smaller clock means a reboot. */
    fun appLockPersistElapsedAt(): Long = prefs.getLong("app_lock_persist_elapsed", 0L)

    /** Recorded `Settings.Global.BOOT_COUNT` from the last persisted unlock, or -1 if unknown. */
    fun appLockPersistBootCount(): Int = prefs.getInt("app_lock_persist_boot_count", -1)

    /** Wall-clock time the app was last sent to the background while unlocked. */
    fun appLockBackgroundAt(): Long = prefs.getLong("app_lock_background_at", 0L)

    /**
     * Records a successful unlock. Only when `persistUnlocked` is on does the unlocked state
     * survive process death; otherwise the flag is cleared so the next cold start locks again.
     */
    fun markAppLockUnlocked(bootCount: Int = -1) {
        val editor = prefs.edit().remove("app_lock_background_at")
        if (prefs.getBoolean("app_lock_persist", false)) {
            editor.putBoolean("app_lock_unlocked_persist", true)
                .putLong("app_lock_persist_elapsed", SystemClock.elapsedRealtime())
                .putInt("app_lock_persist_boot_count", bootCount)
        } else {
            editor.remove("app_lock_unlocked_persist")
                .remove("app_lock_persist_elapsed")
                .remove("app_lock_persist_boot_count")
        }
        editor.apply()
    }

    fun setAppLockBackgroundAt(at: Long) {
        prefs.edit().putLong("app_lock_background_at", at).apply()
    }

    fun clearAppLockPersistedUnlock() {
        prefs.edit()
            .remove("app_lock_unlocked_persist")
            .remove("app_lock_persist_elapsed")
            .remove("app_lock_persist_boot_count")
            .remove("app_lock_background_at")
            .apply()
    }

    /** Last time the user entered the PIN successfully, used by the biometric timeout. */
    fun appLockPinLastUnlockAt(): Long = prefs.getLong("app_lock_pin_last_at", 0L)

    fun markAppLockPinUnlocked(at: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("app_lock_pin_last_at", at).apply()
    }

    /**
     * Computes a PBKDF2-HMAC-SHA256 digest for [pin] on the caller's thread so dialogs can keep
     * the 120,000-iteration derivation off the main thread before calling [saveAppLockPinDigest].
     */
    fun computeAppLockPinDigest(pin: String): String {
        require(AppLock.normalizePassword(pin) != null)
        return AppLock.hashPin(pin, pepper = PinPepper.get())
    }

    /**
     * Atomically commits a precomputed password digest and optionally enables the lock in one
     * synchronous preference commit.
     */
    fun saveAppLockPinDigest(
        digest: String,
        length: Int,
        enableLock: Boolean = false,
        bootCount: Int = -1,
        now: Long = System.currentTimeMillis(),
    ): Boolean = synchronized(StoreLock) {
        require(digest.isNotBlank() && length in AppLock.MIN_PASSWORD_LENGTH..AppLock.MAX_PASSWORD_LENGTH)
        val editor = prefs.edit()
            .putString("app_lock_pin", digest)
            .putInt("app_lock_pin_length", length)
            .putLong("app_lock_pin_last_at", now)
            .remove("app_lock_pin_fails")
            .remove("app_lock_pin_locked_until")
            .remove("app_lock_biometric_last")
        if (enableLock) {
            editor.putBoolean("app_lock_enabled", true)
                .remove("app_lock_background_at")
                .remove("app_lock_mode")
            if (prefs.getBoolean("app_lock_persist", false)) {
                editor.putBoolean("app_lock_unlocked_persist", true)
                    .putLong("app_lock_persist_elapsed", SystemClock.elapsedRealtime())
                    .putInt("app_lock_persist_boot_count", bootCount)
            } else {
                editor.remove("app_lock_unlocked_persist")
                    .remove("app_lock_persist_elapsed")
                    .remove("app_lock_persist_boot_count")
            }
        }
        editor.commit()
    }

    /**
     * Stores a digest for [pin]; the caller must validate it with [AppLock.normalizeNewPin] first.
     * New PINs are peppered with the device-bound Keystore secret when one is available.
     */
    fun setAppLockPin(pin: String): Boolean =
        saveAppLockPinDigest(computeAppLockPinDigest(pin), pin.length)

    /**
     * Verifies [pin] against the stored digest, upgrading a legacy unpeppered digest to the
     * peppered format on the first successful check once the Keystore can provide a pepper.
     */
    private fun verifyStoredPin(pin: String): Boolean {
        val stored = prefs.getString("app_lock_pin", "").orEmpty()
        val pepper = PinPepper.get()
        if (!AppLock.verifyPin(pin, stored, pepper)) return false
        if (pepper != null && AppLock.needsPepper(stored)) {
            prefs.edit().putString("app_lock_pin", AppLock.hashPin(pin, pepper = pepper)).apply()
        }
        return true
    }

    /**
     * Verifies the PIN and throttles repeated failures: the counter and the cooldown deadline
     * live in prefs so rotating or restarting the app cannot reset them.
     */
    fun verifyAppLockPin(pin: String): Boolean = synchronized(StoreLock) {
        val now = System.currentTimeMillis()
        if (now < prefs.getLong("app_lock_pin_locked_until", 0L)) return@synchronized false
        val ok = verifyStoredPin(pin)
        if (ok) {
            prefs.edit().remove("app_lock_pin_fails").remove("app_lock_pin_locked_until")
                .putLong("app_lock_pin_last_at", now)
                .remove("app_lock_biometric_last").apply()
        } else {
            val fails = prefs.getInt("app_lock_pin_fails", 0) + 1
            val editor = prefs.edit().putInt("app_lock_pin_fails", fails)
            val lockout = AppLock.pinLockoutMillis(fails)
            if (lockout > 0L) editor.putLong("app_lock_pin_locked_until", now + lockout)
            editor.apply()
        }
        ok
    }

    /**
     * Checks the stored PIN for the change flow without touching the failure counter or cooldown:
     * the caller is already past the lock, so a typo here must not throttle the lock screen itself.
     */
    fun checkAppLockPin(pin: String): Boolean = verifyStoredPin(pin)

    /** Consecutive wrong PINs so far, so the lock screen can warn before the cooldown starts. */
    fun appLockPinFailedAttempts(): Int = prefs.getInt("app_lock_pin_fails", 0)

    /** Milliseconds left before the next PIN attempt is accepted; 0 when attempts are free. */
    fun appLockPinRetryAfterMillis(): Long =
        (prefs.getLong("app_lock_pin_locked_until", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    /**
     * Clears the stored password, resets biometrics, and turns app lock off together so an off
     * switch never leaves an unused password behind.
     */
    fun clearAppLockPin(): Boolean = synchronized(StoreLock) {
        prefs.edit().remove("app_lock_pin").remove("app_lock_pin_length")
            .remove("app_lock_pin_fails").remove("app_lock_pin_locked_until")
            .remove("app_lock_pin_last_at").remove("app_lock_biometric_last")
            .remove("app_lock_unlocked_persist").remove("app_lock_persist_elapsed")
            .remove("app_lock_persist_boot_count")
            .remove("app_lock_background_at").remove("app_lock_mode")
            .putBoolean("app_lock_biometric", false)
            .putBoolean("app_lock_enabled", false).commit()
    }

    /** Raw stored PIN digest; only ever written to an encrypted-by-choice backup archive. */
    fun appLockPinHash(): String = prefs.getString("app_lock_pin", "").orEmpty()

    fun notificationSettings(): NotificationSettings = NotificationSettings(
        goalMilestones = prefs.getBoolean("notify_goal_milestones", false),
        monthlyReminder = prefs.getBoolean("notify_monthly_reminder", false),
        monthlyDay = prefs.getInt("notify_monthly_day", 1).coerceIn(1, 31),
        updateNotifications = prefs.getBoolean("notify_app_updates", false),
    )

    fun saveNotificationSettings(value: NotificationSettings) {
        require(value.monthlyDay in 1..31)
        prefs.edit()
            .putBoolean("notify_goal_milestones", value.goalMilestones)
            .putBoolean("notify_monthly_reminder", value.monthlyReminder)
            .putInt("notify_monthly_day", value.monthlyDay)
            .putBoolean("notify_app_updates", value.updateNotifications)
            .apply()
    }

    fun appearance(): Appearance {
        // Files can vanish (a wipe, a reinstall, a restore from another device), so a dangling
        // custom choice reads as 跟随系统 instead of promising a font the UI cannot load. The serif
        // choice is kept as stored: [reconcileSerifDownload] decides what an interrupted download
        // means, and the settings row needs the choice to offer the resume.
        val storedFont = prefs.getInt("font_choice", AppFonts.FOLLOW_SYSTEM).coerceIn(0, 2)
        val customFile = AppFonts.customFile(appContext)
        val fontChoice = when (storedFont) {
            AppFonts.CUSTOM -> if (customFile.isFile) storedFont else AppFonts.FOLLOW_SYSTEM
            else -> storedFont
        }
        val storedWeight = AppFonts.normalizeWeight(prefs.getInt("font_weight", AppFonts.DEFAULT_WEIGHT))
        // Clamp the stored value onto the chosen font's real ladder. A single-face custom font has
        // no weight to adjust at all, so older builds could leave a stale value behind; fold that
        // back to the stock weight once and disable the slider.
        val weightRange = AppFonts.weightRange(appContext, fontChoice)
        val effectiveWeight = when {
            fontChoice == AppFonts.CUSTOM && weightRange == null -> AppFonts.DEFAULT_WEIGHT
            weightRange != null -> storedWeight.coerceIn(weightRange)
            else -> storedWeight
        }
        if (effectiveWeight != storedWeight) {
            prefs.edit().putInt("font_weight", effectiveWeight).apply()
        }
        val blurEnabled = blurSupported && prefs.getBoolean("blur_enabled", true)
        val hasAccentKeys = prefs.contains("theme_monet_enabled") || prefs.contains("theme_key_color")
        val legacyAccent = prefs.getInt(
            "accent_choice",
            if (prefs.contains("accent_index")) prefs.getInt("accent_index", 0) + 2 else 0,
        ).coerceIn(0, 5)
        val (monetEnabled, keyColorIndex) = if (hasAccentKeys) {
            prefs.getBoolean("theme_monet_enabled", false) to
                prefs.getInt("theme_key_color", 0).coerceIn(0, KEY_COLOR_COUNT)
        } else {
            migrateLegacyAccent(legacyAccent)
        }
        return Appearance(
            prefs.getInt("theme_mode", 0).coerceIn(0, 2),
            accentIndex = 0,
            prefs.getString("featured_goal", "").orEmpty(),
            prefs.getInt("palette_style", 0).coerceIn(0, PALETTE_STYLE_MAX),
            prefs.getInt("color_spec", 1).coerceIn(0, 1),
            blurEnabled,
            prefs.getBoolean("pure_black_background", false),
            prefs.getBoolean("floating_nav_bar", false),
            prefs.getInt("floating_nav_bar_style", 0).coerceIn(0, 2),
            predictiveBackEnabled(),
            prefs.getInt("banner_decimals", 0).coerceIn(0, 5),
            prefs.getBoolean("banner_all_goals", false),
            prefs.getBoolean("collapse_card_actions", false),
            predictiveBackFix = prefs.getBoolean("predictive_back_fix", false),
            fontChoice = fontChoice,
            fontScope = prefs.getInt("font_scope", AppFonts.SCOPE_ALL).coerceIn(0, 3),
            fontWeight = effectiveWeight,
            boldSingleWeightQuote = prefs.getBoolean("bold_single_weight_quote", false),
            swipeBackEnabled = prefs.getBoolean("swipe_back_enabled", true),
            pagerInterceptionMode = prefs.getInt("pager_interception_mode", 1).coerceIn(0, 1),
            uiScale = normalizeUiScale(prefs.getFloat("ui_scale", UI_SCALE_DEFAULT)),
            navBadgeEnabled = prefs.getBoolean("nav_badge_enabled", true),
            monetEnabled = monetEnabled,
            keyColorIndex = keyColorIndex,
        )
    }
    fun saveAppearance(value: Appearance) {
        require(value.themeMode in 0..2 && value.accentIndex in 0..5 &&
            value.keyColorIndex in 0..KEY_COLOR_COUNT &&
            value.paletteStyle in 0..PALETTE_STYLE_MAX && value.colorSpec in 0..1 && value.floatingNavBarStyle in 0..2 &&
            value.pagerInterceptionMode in 0..1 && value.uiScale.isFinite() &&
            value.uiScale in UI_SCALE_MIN..UI_SCALE_MAX &&
            value.bannerDecimals in 0..5 &&
            value.fontWeight in AppFonts.MIN_WEIGHT..AppFonts.MAX_WEIGHT)
        // The choice is stored as picked, even while its download is still running; appearance()
        // decides whether the files are really there when the UI reads it back.
        val fontChoice = value.fontChoice.coerceIn(0, 2)
        // Switching to a shorter font must not leave a weight on the slider that the face cannot
        // draw; store the closest value the new choice supports.
        val weightRange = AppFonts.weightRange(appContext, fontChoice)
        val weight = when {
            fontChoice == AppFonts.CUSTOM && weightRange == null -> AppFonts.DEFAULT_WEIGHT
            weightRange != null -> value.fontWeight.coerceIn(weightRange)
            else -> value.fontWeight
        }
        prefs.edit().putInt("theme_mode", value.themeMode)
            .putInt("accent_choice", 0)
            .putBoolean("theme_monet_enabled", value.monetEnabled)
            .putInt("theme_key_color", value.keyColorIndex.coerceIn(0, KEY_COLOR_COUNT))
            .putString("featured_goal", value.featuredGoalId)
            .putInt("palette_style", value.paletteStyle)
            .putInt("color_spec", value.colorSpec)
            .putBoolean("blur_enabled", value.blurEnabled && blurSupported)
            .putBoolean("pure_black_background", value.pureBlackBackground)
            .putBoolean("floating_nav_bar", value.floatingNavBar)
            .putInt("floating_nav_bar_style", value.floatingNavBarStyle)
            .putBoolean("collapse_card_actions", value.collapseCardActions)
            .putBoolean("predictive_back_enabled", value.predictiveBackEnabled)
            .putBoolean("predictive_back_fix", value.predictiveBackFix)
            .putInt("banner_decimals", value.bannerDecimals)
            .putBoolean("banner_all_goals", value.bannerAllGoals)
            .putInt("font_choice", fontChoice)
            .putInt("font_scope", value.fontScope.coerceIn(0, 3))
            .putInt("font_weight", weight)
            .putBoolean("bold_single_weight_quote", value.boldSingleWeightQuote)
            .putBoolean("swipe_back_enabled", value.swipeBackEnabled)
            .putInt("pager_interception_mode", value.pagerInterceptionMode)
            .putFloat("ui_scale", normalizeUiScale(value.uiScale))
            .putBoolean("nav_badge_enabled", value.navBadgeEnabled).apply()
    }

    /**
     * Settles a serif choice whose download never finished (the process was killed, the service was
     * stopped, the file was wiped).
     *
     * The first launch keeps the choice so 自定义字体 can say 下载未完成 and restart the download;
     * a second launch with no file means the user did not want to finish it, so the choice falls
     * back to 跟随系统 instead of lingering as a choice the UI cannot honour.
     */
    fun reconcileSerifDownload() {
        // Half-written files belong to a run that died; the next attempt starts over anyway.
        AppFonts.clearPartials(appContext)
        // Early builds stored the release font with a broken loca flag; fix it before the UI reads
        // the font, otherwise the whole app paints empty boxes.
        AppFonts.repairSerif(appContext)
        if (FontDownloads.state.value is FontDownloads.State.Running) return
        val pending = prefs.getInt("font_choice", AppFonts.FOLLOW_SYSTEM) == AppFonts.DOWNLOADED_SERIF &&
            !AppFonts.serifDownloaded(appContext)
        // Kept under the old key so an upgrade does not repeat the one-time resume prompt.
        val offered = prefs.getBoolean("noto_resume_offered", false)
        when {
            !pending -> if (offered) {
                prefs.edit().putBoolean("noto_resume_offered", false).apply()
            }
            offered -> prefs.edit()
                .putInt("font_choice", AppFonts.FOLLOW_SYSTEM)
                .putBoolean("noto_resume_offered", false)
                .apply()
            else -> prefs.edit().putBoolean("noto_resume_offered", true).apply()
        }
    }

    /**
     * The notification's 取消 drops a serif choice the download never finished, exactly like the
     * dialog's own cancel: the row must not keep claiming a font whose file is not on the device.
     * The activity reloads the appearance on resume, so the stored value is enough here.
     */
    fun cancelPendingSerifDownload() {
        if (prefs.getInt("font_choice", AppFonts.FOLLOW_SYSTEM) != AppFonts.DOWNLOADED_SERIF) return
        prefs.edit().putInt("font_choice", AppFonts.FOLLOW_SYSTEM).apply()
    }

    fun exportBackup(): BackupData = synchronized(StoreLock) {
        val goals = goals()
        val appearance = appearance().let { value ->
            if (goals.any { it.id == value.featuredGoalId }) value else value.copy(featuredGoalId = "")
        }
        val accounts = accounts()
        val notifications = notificationSettings()
        val version = if (accounts.any { it.currency != CNY } || goals.any { it.currency != CNY }) 2 else 1
        return BackupData(version = version, exportedAt = System.currentTimeMillis(), accounts = accounts, goals = goals,
            appearance = appearance, hitokoto = hitokoto(), language = language(),
            hitokotoAuthor = hitokotoAuthor(), hitokotoSource = hitokotoSource(),
            hitokotoTranslation = hitokotoTranslation(), quoteStyle = quoteStyle(),
            quoteInteraction = quoteInteraction(),
            quotePlacement = quotePlacement(),
            quoteServices = quoteServices(),
            quoteLanguage = quoteLanguage(),
            quoteSentenceTypes = quoteSentenceTypes(),
            quoteEnabled = quoteEnabled(), developerMode = developerModeEnabled(),
            ledgerReaderApp = ledgerReaderApp().id,
            webDavBalanceEnabled = webDavBalanceEnabled(),
            starroadAutoSync = starroadAutoSync(),
            liquidBarBlurRadius = liquidBarBlurRadius(),
            favorites = favoriteQuotes(), notifyGoalMilestones = notifications.goalMilestones,
            notifyMonthlyReminder = notifications.monthlyReminder,
            notifyMonthlyDay = notifications.monthlyDay,
            notifyAppUpdates = notifications.updateNotifications).validate()
    }

    fun importBackup(backup: BackupData) = importBackup(backup, null, null)

    internal fun importBackup(
        backup: BackupData, cloud: WebDavCredentialsBackup?, read: WebDavCredentialsBackup?,
    ) = synchronized(StoreLock) {
        backup.validate()
        val value = backup.appearance.migratedAccent()
        val now = System.currentTimeMillis()
        val restoredAccounts = backup.accounts.mapIndexed { i, account ->
            val dated = if (account.createdAt == 0L) account.copy(createdAt = i.toLong() + 1) else account
            dated.copy(history = AccountHistory.reconcile(null, dated, now))
        }
        val restoredGoals = BannerAggregate.migrate(backup.goals.mapIndexed { i, goal ->
            if (goal.createdAt == 0L) goal.copy(createdAt = i.toLong() + 1) else goal
        }, restoredAccounts, System.currentTimeMillis())
        // The migration must keep every snapshot inside the per-account bound; data written
        // outside it could never pass export validation again.
        require(restoredGoals.all { goal ->
            goal.links.all { it.baseline in -Money.MAX_CENTS..Money.MAX_CENTS }
        }) { tr("backup.error_goal_or_account") }
        // Commit the complete replacement once, only after every field has passed validation.
        val editor = prefs.edit()
            .putString("accounts", accountsJson(restoredAccounts).toString())
            .putString("goals", JSONArray().apply { restoredGoals.forEach { put(goalJson(it)) } }.toString())
            .putInt("theme_mode", value.themeMode).putInt("accent_choice", 0)
            .putBoolean("theme_monet_enabled", value.monetEnabled)
            .putInt("theme_key_color", value.keyColorIndex.coerceIn(0, KEY_COLOR_COUNT))
            .putString("featured_goal", value.featuredGoalId)
            .putInt("palette_style", value.paletteStyle)
            .putInt("color_spec", value.colorSpec).putBoolean("blur_enabled", value.blurEnabled && blurSupported)
            .putBoolean("pure_black_background", value.pureBlackBackground)
            .putBoolean("floating_nav_bar", value.floatingNavBar)
            .putInt("floating_nav_bar_style", value.floatingNavBarStyle)
            .putBoolean("predictive_back_enabled", value.predictiveBackEnabled)
            .putBoolean("predictive_back_fix", value.predictiveBackFix)
            .putInt("banner_decimals", value.bannerDecimals)
            .putBoolean("banner_all_goals", value.bannerAllGoals)
            .putBoolean("collapse_card_actions", value.collapseCardActions)
            .putInt("font_choice", value.fontChoice.coerceIn(0, 2))
            .putInt("font_scope", value.fontScope.coerceIn(0, 3))
            .putInt("font_weight", value.fontWeight)
            .putBoolean("bold_single_weight_quote", value.boldSingleWeightQuote)
            .putBoolean("swipe_back_enabled", value.swipeBackEnabled)
            .putInt("pager_interception_mode", value.pagerInterceptionMode)
            .putFloat("ui_scale", normalizeUiScale(value.uiScale))
            .putBoolean("nav_badge_enabled", value.navBadgeEnabled)
            .putBoolean("goal_links_v2", true)
            .putInt("language_v2", backup.language)
            .remove("goal_sort").remove("vault_sort").remove("account_sort")
            .remove("capture").remove("candidate")
        // WebDAV credentials and connection state stay on this device.
        backup.developerMode?.let { editor.putBoolean("developer_mode", it) }
        val importedReaderApp = backup.ledgerReaderApp
        if (importedReaderApp != null) {
            editor.putString("ledger_reader_app", LedgerReaderApp.fromId(importedReaderApp).id)
        } else if (backup.webDavBalanceEnabled == true || read != null) {
            editor.putString("ledger_reader_app", LedgerReaderApp.XIAOXING.id)
        }
        backup.starroadAutoSync?.let { editor.putBoolean("starroad_auto_sync", it) }
        backup.webDavBalanceEnabled?.let { editor.putBoolean("webdav_balance_enabled", it) }
        if (backup.developerMode ?: developerModeEnabled()) {
            backup.liquidBarBlurRadius?.let { editor.putInt("liquid_bar_blur_radius", it) }
        } else {
            developerOptionKeys.forEach { editor.remove(it) }
        }
        backup.notifyGoalMilestones?.let { editor.putBoolean("notify_goal_milestones", it) }
        backup.notifyMonthlyReminder?.let { editor.putBoolean("notify_monthly_reminder", it) }
        backup.notifyMonthlyDay?.let { editor.putInt("notify_monthly_day", it) }
        backup.notifyAppUpdates?.let { editor.putBoolean("notify_app_updates", it) }
        backup.favorites?.let { saved ->
            editor.putString("favorites", favoriteQuotesJson(saved.sortedByDescending { it.savedAt }).toString())
        }
        backup.quoteStyle?.let { style ->
            editor.putFloat("quote_font_size", style.fontSizeSp)
                .putFloat("quote_letter_spacing", style.letterSpacingSp)
                .putFloat("quote_line_height", style.lineHeightScale)
                .putFloat("quote_attribution_font_size", style.attributionFontSizeSp)
                .putBoolean("quote_indent_first_line", style.indentFirstLine)
                .putBoolean("quote_show_author", style.showAuthor)
                .putBoolean("quote_show_source", style.showSource)
                .putBoolean("quote_italic_attribution", style.italicAttribution)
        }
        backup.quoteInteraction?.let { interaction ->
            editor.putBoolean("quote_refresh_on_launch", interaction.refreshOnLaunch)
                .putBoolean("quote_tap_to_refresh", interaction.tapToRefresh)
        }
        backup.quotePlacement?.let { placement ->
            val normalized = placement.normalized()
            editor.putBoolean("quote_show_on_home", normalized.showOnHome)
                .putBoolean("quote_show_on_settings_top", normalized.showOnSettingsTop)
        }
        backup.quoteServices?.let { selection ->
            val normalized = selection.normalized()
            editor.putBoolean("quote_services_all", normalized.all)
                .putStringSet("quote_services", normalized.selected.map { it.name }.toSet())
                .putInt("quote_service", normalized.services().first().storedValue)
        } ?: backup.quoteService?.let { service ->
            // Older backups carry one service; restore it as a single selection.
            editor.putBoolean("quote_services_all", false)
                .putStringSet("quote_services", setOf(service.name))
                .putInt("quote_service", service.storedValue)
        }
        backup.quoteLanguage?.let { language ->
            editor.putString("quote_language", language.name)
        }
        backup.quoteSentenceTypes?.let { types ->
            val normalized = types.normalized()
            editor.putBoolean("quote_sentence_types_all", normalized.all)
                .putStringSet("quote_sentence_types", normalized.selected)
        }
        if (backup.quoteEnabled == null) editor.remove("quote_enabled")
        else editor.putBoolean("quote_enabled", backup.quoteEnabled)
        if (backup.hitokoto == null) {
            editor.remove("hitokoto").remove("hitokoto_author").remove("hitokoto_source")
                .remove("hitokoto_translation")
        } else {
            editor.putString("hitokoto", backup.hitokoto)
            if (backup.hitokotoAuthor == null) editor.remove("hitokoto_author")
            else editor.putString("hitokoto_author", backup.hitokotoAuthor)
            if (backup.hitokotoSource == null) editor.remove("hitokoto_source")
            else editor.putString("hitokoto_source", backup.hitokotoSource)
            if (backup.hitokotoTranslation == null) editor.remove("hitokoto_translation")
            else editor.putString("hitokoto_translation", backup.hitokotoTranslation)
        }
        // PIN and device lock policy belong exclusively to the current installation.
        cloud?.let {
            if (webDavBackupUrl() != it.url || webDavBackupAccount() != it.account) {
                editor.remove("quick_sync_remote_name").remove("quick_sync_revision")
                    .remove("webdav_backup_last_at")
                    .remove("quick_sync_pending_name").remove("quick_sync_pending_revision")
                    .remove("quick_sync_pending_size")
            }
            editor.putString("webdav_backup_url", it.url).putString("webdav_backup_account", it.account)
                .putString("webdav_backup_password", it.password).putString("webdav_backup_secret", it.secret.orEmpty())
        }
        read?.let {
            editor.putString("webdav_url", it.url).putString("webdav_account", it.account)
                .putString("webdav_password", it.password).putBoolean("webdav_connected", false)
        }
        check(editor.commit()) { tr("backup.error_import_save") }
        // The replacement can remove wishes; drop their milestone flags so a later import of the
        // same id starts from a clean record.
        GoalMilestones.retain(appContext, restoredGoals.mapTo(HashSet()) { it.id })
        invalidateAccounts()
        invalidateGoals()
    }

    fun accounts(): List<BankAccount> = synchronized(StoreLock) {
        accountsCache ?: parseAccounts().also { accountsCache = it }
    }
    private fun parseAccounts(): List<BankAccount> = parseArray("accounts") { o, i ->
        val currency = o.optString("currency", CNY)
        val balance = o.getLong("balance")
        // An unknown currency code would crash every formatter that reads the account, and an
        // out-of-range balance could never be exported again; treat both as a bad entry.
        require(currency in SavingsCurrencies)
        require(balance in -Money.MAX_CENTS..Money.MAX_CENTS)
        BankAccount(o.getString("id"), o.getString("name"), balance,
            o.getLong("updatedAt"), o.optString("source", "account.source_manual"), o.optLong("createdAt", i.toLong() + 1),
            currency, o.optString("note", ""), historyFrom(o),
            o.optString("cardImage", ""), tagsFrom(o))
    }
    fun goals(): List<SavingGoal> = synchronized(StoreLock) {
        goalsCache ?: parseGoals().also { goalsCache = it }
    }
    private fun parseGoals(): List<SavingGoal> = parseArray("goals") { o, i ->
        val ids = o.optJSONArray("accountIds") ?: JSONArray()
        val accountIds = (0 until ids.length()).map { ids.getString(it) }.toSet()
        val currency = o.optString("currency", CNY)
        val target = o.getLong("target")
        val baseline = o.optLong("baseline")
        require(currency in SavingsCurrencies)
        require(target in 0..Money.MAX_CENTS)
        require(baseline in -(50 * Money.MAX_CENTS)..(50 * Money.MAX_CENTS))
        SavingGoal(o.getString("id"), o.getString("title"), target, accountIds,
            runCatching { GoalMode.valueOf(o.optString("mode", "BALANCE")) }
                .getOrDefault(GoalMode.BALANCE), baseline,
            o.optString("deadline"), o.optInt("colorIndex"), o.optLong("createdAt", i.toLong() + 1),
            linksFrom(o, accountIds), o.optBoolean("archived", false), o.optLong("archivedAt", 0L),
            o.optJSONObject("deletedLinkedAccounts")?.let { names ->
                names.keys().asSequence().associateWith { names.getString(it) }
            }.orEmpty(), currency, o.optString("note", ""),
            trendFrom(o), tagsFrom(o), o.optBoolean("excludeFromTotal", false))
    }
    fun saveAccount(account: BankAccount) = synchronized(StoreLock) {
        require(account.currency in SavingsCurrencies)
        require(account.name.isNotBlank() && account.name.length <= 40)
        require(account.note.length <= 500)
        require(isSupportedCardImageUrl(account.cardImageUrl)) { tr("account.error_card_image") }
        require(account.balance in -Money.MAX_CENTS..Money.MAX_CENTS)
        val existing = accounts()
        require(existing.none { it.id == account.id && it.currency != account.currency })
        require(existing.none { it.id != account.id && it.name == account.name }) { tr("account.error_name_exists") }
        require(existing.any { it.id == account.id } || existing.size < MAX_ACCOUNTS) { tr("account.error_max_accounts") }
        // Tags are editable text, so storage keeps the canonical trimmed and de-duplicated form.
        val normalized = account.copy(tags = AccountTags.normalize(account.tags))
        writeAccounts(existing.map { if (it.id == account.id) normalized.copy(createdAt = it.createdAt) else it }
            .let { if (existing.any { it.id == account.id }) it else it + normalized.copy(createdAt = System.currentTimeMillis()) })
    }
    internal fun applyWebDavPlan(plan: WebDavImportPlan, updatedAt: Long) =
        applyBalanceImportPlan(plan, updatedAt, sourceKey = "account.source_webdav", markWebDavConnected = true)

    internal fun applyBalanceImportPlan(
        plan: WebDavImportPlan,
        updatedAt: Long,
        sourceKey: String,
        markWebDavConnected: Boolean = false,
    ) = synchronized(StoreLock) {
        val updated = plan.updatedAccounts(accounts(), updatedAt, sourceKey = sourceKey)
        writeAccounts(updated)
        if (markWebDavConnected) {
            prefs.edit().putBoolean("webdav_connected", true).apply()
        }
    }
    /**
     * Moves a wish into the vault and freezes its saved-amount curve before any account can be
     * detached. Archiving used to be a plain [saveGoal] copy, which left the vault trend reading
     * live account history and therefore changing when a linked account was deleted.
     */
    fun archiveGoal(goal: SavingGoal, rates: ExchangeRates = ExchangeRates()) = synchronized(StoreLock) {
        val archivedAt = System.currentTimeMillis()
        val trend = SavingsStats.snapshotGoalTrend(goal, accounts(), rates, archivedAt).orEmpty()
        saveGoal(goal.copy(archived = true, archivedAt = archivedAt, archivedTrend = trend))
    }
    fun saveGoal(goal: SavingGoal) = synchronized(StoreLock) {
        require(goal.currency in SavingsCurrencies)
        require(goal.title.isNotBlank() && goal.title.length <= 40)
        require(goal.note.length <= 500)
        require(goal.target in 0..Money.MAX_CENTS)
        // One parse of the account list serves the whole check; asking accounts() per linked id
        // re-parsed the stored JSON once for every account the wish uses.
        val knownIds = accounts().mapTo(HashSet()) { it.id }
        require(goal.accountIds.all { it in knownIds })
        val existing = goals()
        require(existing.any { it.id == goal.id } || existing.size < 100) { tr("goal.error_max_goals") }
        // Account-level snapshots are only meaningful for "start from now"; drop anything stale so
        // a wish can never carry a link for an account it no longer uses.
        val normalized = goal.copy(
            links = if (goal.mode == GoalMode.GROWTH)
                goal.links.filter { it.accountId in goal.accountIds }
            else emptyList(),
            // Tags are editable text, so storage keeps the canonical trimmed and de-duplicated form.
            tags = GoalTags.normalize(goal.tags),
        )
        put("goals", JSONArray().apply {
            existing.map { if (it.id == goal.id) normalized.copy(createdAt = it.createdAt) else it }
                .let { if (existing.any { it.id == goal.id }) it else it + normalized.copy(createdAt = System.currentTimeMillis()) }
                .forEach { put(goalJson(it)) }
        }.toString())
        invalidateGoals()
    }
    /**
     * One-time upgrade from a goal-wide baseline to per-account snapshots.
     */
    fun migrateGoalLinks(now: Long = System.currentTimeMillis()): Unit = synchronized(StoreLock) {
        val migrateBaselines = !prefs.getBoolean("goal_links_v2", false)
        val migrateMissingAccounts = !prefs.getBoolean("goal_missing_accounts_migrated", false)
        if (!migrateBaselines && !migrateMissingAccounts) return
        val current = goals()
        val accounts = accounts()
        val accountIds = accounts.map { it.id }.toSet()
        val missing = current.flatMap { it.accountIds }.toSet() - accountIds
        val names = deletedAccountNames(missing)
        val repaired = current.map {
            migrateMissingGoalAccounts(it, accountIds, names, tr("vault.restore_missing_unknown"))
        }
        val migrated = BannerAggregate.migrate(repaired, accounts, now)
        val editor = prefs.edit().putBoolean("goal_links_v2", true)
            .putBoolean("goal_missing_accounts_migrated", true)
            .remove("deleted_account_names")
        if (migrated != current) {
            editor.putString("goals", JSONArray().apply { migrated.forEach { put(goalJson(it)) } }.toString())
        }
        editor.apply()
        if (migrated != current) invalidateGoals()
    }
    /**
     * Seeds a first balance sample for accounts written before history existed. Idempotent: the
     * stored list is only rewritten when a point is actually added or pruned.
     */
    fun migrateAccountHistory(now: Long = System.currentTimeMillis()) = synchronized(StoreLock) {
        val current = accounts()
        val migrated = current.map { account ->
            account.copy(history = AccountHistory.reconcile(null, account, now))
        }
        if (migrated != current) {
            put("accounts", accountsJson(migrated).toString())
            invalidateAccounts()
        }
    }
    /**
     * One-time correction for the read-mode selector leaving developer options.
     *
     * WebDAV reading used to need developer mode as well, so a stored `true` next to a disabled
     * developer mode never read anything. Freeze the choice that was actually in effect so those
     * installs stay on accessibility, while installs really reading over WebDAV keep doing so.
     * Runs once: a later WebDAV choice made without developer mode must survive.
     */
    fun migrateBalanceReadMode(): Unit = synchronized(StoreLock) {
        if (prefs.getBoolean("balance_read_mode_migrated", false)) return
        val stored = webDavBalanceEnabled()
        val effective = migratedWebDavBalance(developerModeEnabled(), stored)
        val editor = prefs.edit().putBoolean("balance_read_mode_migrated", true)
        if (effective != stored) editor.putBoolean("webdav_balance_enabled", effective)
        editor.apply()
    }
    internal fun sortSettings(list: SortList): SortSettings {
        val settings = readSortSettings(list)
        // Older builds stored the vault-only achievement criterion as the home criterion.
        return when {
            list == SortList.GOALS && settings.criterion == 6 -> SortSettings()
            list == SortList.VAULT && !prefs.contains(list.key) -> {
                readSortSettings(SortList.GOALS).takeIf { it.criterion == 6 } ?: settings
            }
            else -> settings
        }
    }

    private fun readSortSettings(list: SortList): SortSettings = runCatching {
        val json = JSONObject(prefs.getString(list.key, "{}") ?: "{}")
        val order = json.optJSONArray("manualOrder")
        SortSettings(json.optInt("criterion", -1), json.optBoolean("descending"),
            order?.let { array -> List(array.length()) { array.getString(it) } })
    }.getOrDefault(SortSettings())

    internal fun reorderGoals(ids: List<String>, settings: SortSettings, list: SortList) = synchronized(StoreLock) {
        require(list != SortList.ACCOUNTS)
        val current = goals()
        val archived = list == SortList.VAULT
        val ordered = reorderGoalSlice(current, ids, archived)
        val editor = prefs.edit()
        // Capture the legacy vault setting before a home sort overwrites its old key.
        if (!archived && !prefs.contains(SortList.VAULT.key)) {
            editor.writeSortSettings(SortList.VAULT, sortSettings(SortList.VAULT))
        }
        editor.putString("goals", JSONArray().apply {
            ordered.forEach { put(goalJson(it)) }
        }.toString()).writeSortSettings(list, settings).apply()
        invalidateGoals()
    }
    fun reorderAccounts(ids: List<String>, settings: SortSettings) = synchronized(StoreLock) {
        val current = accounts()
        require(ids.size == current.size && ids.toSet().size == ids.size && ids.toSet() == current.map { it.id }.toSet())
        val byId = current.associateBy { it.id }
        writeAccounts(ids.map { byId.getValue(it) })
        prefs.edit().writeSortSettings(SortList.ACCOUNTS, settings).apply()
    }

    private fun SharedPreferences.Editor.writeSortSettings(list: SortList, settings: SortSettings) =
        putString(list.key, JSONObject()
            .put("criterion", settings.criterion)
            .put("descending", settings.descending)
            .put("manualOrder", settings.manualOrder?.let { JSONArray(it) }).toString())
    fun deleteGoal(id: String) = synchronized(StoreLock) {
        val remaining = goals().filterNot { it.id == id }
        val editor = prefs.edit()
            .putString("goals", JSONArray().apply { remaining.forEach { put(goalJson(it)) } }.toString())
        // A dangling featured id would leave the home banner falling back to the first goal,
        // while settings still highlighted a missing entry.
        if (prefs.getString("featured_goal", "") == id) editor.putString("featured_goal", "")
        // A wish id is never reused while the old wish exists, but imports and re-creation can
        // bring the same id back. Forget its milestone flags so it can notify again.
        GoalMilestones.forget(appContext, id)
        editor.apply()
        invalidateGoals()
    }
    fun deleteAccount(id: String, rates: ExchangeRates = ExchangeRates()): Unit = synchronized(StoreLock) {
        // No wish blocks a deletion: the confirmation warns that the wish loses this account, and
        // the account is detached here from every wish that links it — vaulted ones included — so
        // nothing keeps counting a balance that no longer exists.
        val accounts = accounts()
        val account = accounts.firstOrNull { it.id == id } ?: return
        val all = goals()
        val affected = all.filter { id in it.accountIds }
        // Archives written before [SavingGoal.archivedTrend] existed still read live history.
        // Freeze them right before the account disappears, while its history is still available.
        val backfilled = affected.filter { it.archived && it.archivedTrend.isEmpty() }.associate { goal ->
            val at = goal.archivedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            goal.id to SavingsStats.snapshotGoalTrend(goal, accounts, rates, at).orEmpty()
        }
        val remaining = accounts.filterNot { it.id == id }
        val editor = prefs.edit().putString("accounts", accountsJson(remaining).toString())
        if (affected.isNotEmpty()) {
            val detached = detachAccountFromGoals(affected, account).associateBy { it.id }
            editor.putString("goals", JSONArray().apply {
                all.forEach { goal ->
                    val next = detached[goal.id] ?: goal
                    put(goalJson(next.copy(archivedTrend = backfilled[next.id] ?: next.archivedTrend)))
                }
            }.toString())
        }
        if (candidate()?.accountId == id) editor.remove("candidate")
        if (request()?.accountId == id) editor.remove("capture")
        editor.apply()
        invalidateAccounts()
        if (affected.isNotEmpty()) invalidateGoals()
        // The card face belongs to the account: drop the downloaded file when no remaining account
        // still points at the same link.
        val face = account.cardImageUrl
        if (face.isNotBlank() && remaining.none { it.cardImageUrl == face }) {
            AccountCardImages.delete(appContext, face)
        }
    }
    /**
     * Account id to name recorded when an older build deleted an account that a vaulted wish still
     * linked. Current deletions store names directly on the affected wishes.
     */
    private fun deletedAccountNamesJson(): JSONObject =
        runCatching { JSONObject(prefs.getString("deleted_account_names", "{}") ?: "{}") }
            .getOrElse { JSONObject() }
    fun deletedAccountNames(ids: Collection<String>): Map<String, String> {
        val names = deletedAccountNamesJson()
        return ids.mapNotNull { id ->
            names.optString(id, "").takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
    }
    fun forgetDeletedAccountNames(ids: Collection<String>): Unit = synchronized(StoreLock) {
        if (ids.isEmpty()) return
        val names = deletedAccountNamesJson()
        ids.forEach { names.remove(it) }
        prefs.edit().putString("deleted_account_names", names.toString()).apply()
    }
    fun request(): CaptureRequest? = runCatching {
        prefs.getString("capture", null)?.let {
            JSONObject(it).let { o -> CaptureRequest(o.getString("accountId"), o.getLong("expiresAt"), o.optString("currency", CNY)) }
        }
    }.getOrNull()
    fun startCapture(id: String) {
        val account = accounts().first { it.id == id }
        require(account.currency == CNY) { tr("currency.manual_only") }
        prefs.edit().remove("candidate").putString("capture", JSONObject()
            .put("accountId", id).put("currency", account.currency)
            .put("expiresAt", System.currentTimeMillis() + 120_000).toString()).apply()
    }
    fun cancelCapture() { prefs.edit().remove("capture").apply() }
    fun candidate(): BalanceCandidate? = runCatching {
        prefs.getString("candidate", null)?.let {
            JSONObject(it).let { o -> BalanceCandidate(o.getString("accountId"), o.getLong("balance"), o.getLong("capturedAt"), o.optString("currency", CNY)) }
        }
    }.getOrNull()
    fun stage(candidate: BalanceCandidate) {
        prefs.edit().putString("candidate", JSONObject().put("accountId", candidate.accountId)
            .put("balance", candidate.balance).put("capturedAt", candidate.capturedAt).put("currency", candidate.currency).toString())
            .remove("capture").apply()
    }
    fun clearCandidate() { prefs.edit().remove("candidate").apply() }
    fun acceptCandidate(): Unit = synchronized(StoreLock) {
        val candidate = candidate() ?: return
        require(candidate.balance in -Money.MAX_CENTS..Money.MAX_CENTS)
        val current = accounts()
        val account = current.firstOrNull { it.id == candidate.accountId } ?: error(tr("account.error_deleted"))
        require(account.currency == candidate.currency) { tr("currency.manual_only") }
        val updated = current.map {
            if (it.id == account.id) it.copy(balance = candidate.balance, updatedAt = candidate.capturedAt,
                source = "account.source_xiaoxing") else it
        }
        writeAccounts(updated)
        prefs.edit().remove("candidate").apply()
    }
    private fun readArray(key: String): JSONArray {
        val raw = prefs.getString(key, "[]") ?: "[]"
        return runCatching { JSONArray(raw) }.getOrElse {
            // Keep the unreadable payload once so the next write cannot cement the loss silently.
            if (!prefs.contains("$key.corrupt")) prefs.edit().putString("$key.corrupt", raw).apply()
            JSONArray()
        }
    }

    /**
     * Parses every element of a stored array. An element that cannot be read or fails validation
     * is kept verbatim under "<key>.dropped" (once) instead of vanishing without a trace; the
     * valid elements still load, so one bad entry cannot take the whole list down.
     */
    private fun <T> parseArray(key: String, parse: (JSONObject, Int) -> T): List<T> {
        val array = readArray(key)
        val dropped = JSONArray()
        val parsed = (0 until array.length()).mapNotNull { i ->
            val element = runCatching { array.getJSONObject(i) }.getOrNull()
            val value = element?.let { runCatching { parse(it, i) }.getOrNull() }
            if (value == null) {
                dropped.put(element ?: runCatching { array.get(i) }.getOrNull() ?: JSONObject.NULL)
            }
            value
        }
        if (dropped.length() > 0 && !prefs.contains("$key.dropped")) {
            prefs.edit().putString("$key.dropped", dropped.toString()).apply()
        }
        return parsed
    }
    private fun put(key: String, value: String) { prefs.edit().putString(key, value).apply() }
    private fun writeAccounts(incoming: List<BankAccount>) {
        val now = System.currentTimeMillis()
        val previous = accounts().associateBy { it.id }
        val withHistory = incoming.map { account ->
            account.copy(history = AccountHistory.reconcile(previous[account.id], account, now))
        }
        put("accounts", accountsJson(withHistory).toString())
        invalidateAccounts()
    }
    private fun favoriteQuoteFrom(o: JSONObject): FavoriteQuote? {
        val text = o.optString("text", "").trim()
        if (text.isEmpty()) return null
        fun optional(key: String): String? =
            if (o.isNull(key)) null else o.optString(key, "").trim().takeIf { it.isNotEmpty() }
        return FavoriteQuote(text, optional("author"), optional("source"), optional("translation"),
            o.optLong("savedAt"))
    }
    private fun favoriteQuotesJson(quotes: List<FavoriteQuote>) = JSONArray().apply {
        quotes.forEach { quote ->
            put(JSONObject().put("text", quote.text).put("author", quote.author ?: JSONObject.NULL)
                .put("source", quote.source ?: JSONObject.NULL)
                .put("translation", quote.translation ?: JSONObject.NULL).put("savedAt", quote.savedAt))
        }
    }
    private fun accountsJson(accounts: List<BankAccount>) = JSONArray().apply {
        accounts.forEach { put(JSONObject().put("id", it.id).put("name", it.name)
            .put("balance", it.balance).put("updatedAt", it.updatedAt).put("source", it.source)
            .put("createdAt", it.createdAt).put("currency", it.currency).put("note", it.note)
            .put("cardImage", it.cardImageUrl).put("tags", JSONArray(it.tags))
            .put("history", JSONArray().apply { it.history.forEach { point ->
                put(JSONObject().put("at", point.at).put("balance", point.balance))
            } })) }
    }

    private fun historyFrom(o: JSONObject): List<BalancePoint> = pointsFrom(o, "history")
    // A frozen trend is a sum over up to 50 accounts converted into the wish currency, so it can
    // legitimately exceed one account's bound; only guard against absurd overflow values.
    private fun trendFrom(o: JSONObject): List<BalancePoint> = pointsFrom(o, "archivedTrend", Long.MAX_VALUE / 4)
    /** Absent in goals written before tags existed; those simply have no tags. */
    private fun tagsFrom(o: JSONObject): List<String> {
        val array = o.optJSONArray("tags") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            runCatching { array.getString(index) }.getOrNull()
        }.let(GoalTags::normalize)
    }
    private fun pointsFrom(o: JSONObject, key: String, maxBalance: Long = Money.MAX_CENTS): List<BalancePoint> {
        val array = o.optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                array.getJSONObject(i).let { BalancePoint(it.getLong("at"), it.getLong("balance")) }
            }.getOrNull()
        }.filter { it.at >= 0 && it.balance in -maxBalance..maxBalance }
    }
    private fun goalJson(goal: SavingGoal) = JSONObject().put("id", goal.id).put("title", goal.title)
        .put("target", goal.target).put("accountIds", JSONArray(goal.accountIds.toList()))
        .put("mode", goal.mode.name).put("baseline", goal.baseline).put("deadline", goal.deadline)
        .put("colorIndex", goal.colorIndex).put("createdAt", goal.createdAt).put("archived", goal.archived).put("archivedAt", goal.archivedAt)
        .put("deletedLinkedAccounts", JSONObject(goal.deletedLinkedAccounts)).put("currency", goal.currency)
        .put("note", goal.note)
        .put("archivedTrend", JSONArray().apply { goal.archivedTrend.forEach { point ->
            put(JSONObject().put("at", point.at).put("balance", point.balance))
        } })
        .put("links", JSONArray().apply { goal.links.forEach { link ->
            put(JSONObject().put("accountId", link.accountId).put("mode", link.mode.name)
                .put("baseline", link.baseline).put("baselineAt", link.baselineAt))
        } })
        .put("tags", JSONArray(goal.tags)).put("excludeFromTotal", goal.excludeFromTotal)

    private fun linksFrom(o: JSONObject, accountIds: Set<String>): List<GoalAccountLink> {
        val array = o.optJSONArray("links") ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                array.getJSONObject(i).let { link ->
                    GoalAccountLink(link.getString("accountId"),
                        runCatching { GoalMode.valueOf(link.optString("mode", "GROWTH")) }
                            .getOrDefault(GoalMode.GROWTH),
                        link.optLong("baseline"), link.optLong("baselineAt"))
                }
            }.getOrNull()
        }.filter { it.accountId in accountIds && it.baseline in -Money.MAX_CENTS..Money.MAX_CENTS }
            .distinctBy { it.accountId }
    }
}

/**
 * The read-mode choice that was really in effect before the selector left developer options: the
 * old runtime gate. Kept as a pure function so the upgrade rule stays testable without a Context.
 */
internal fun migratedWebDavBalance(developerMode: Boolean, webDavBalance: Boolean): Boolean =
    developerMode && webDavBalance
