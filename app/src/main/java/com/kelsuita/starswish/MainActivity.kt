package com.kelsuita.starswish

import com.kelsuita.starswish.data.withMonet
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kelsuita.starswish.data.AppForeground
import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.AppFonts
import com.kelsuita.starswish.data.AppLock
import com.kelsuita.starswish.data.AppLockSettings
import com.kelsuita.starswish.data.AppUpdates
import com.kelsuita.starswish.data.GoalMilestones
import com.kelsuita.starswish.data.KEY_COLOR_COUNT
import com.kelsuita.starswish.data.KEY_COLOR_VALUES
import com.kelsuita.starswish.data.NotificationReminders
import com.kelsuita.starswish.data.UpdateNotifications
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.data.FontDownloads
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.sync.WebDavBackupScheduler
import com.kelsuita.starswish.sync.XiaoxingAccessibilityService
import com.kelsuita.starswish.ui.LocalBannerFont
import com.kelsuita.starswish.ui.LocalBaseTextStyles
import com.kelsuita.starswish.ui.LocalCmfPalette
import com.kelsuita.starswish.ui.LocalQuoteFont
import com.kelsuita.starswish.ui.LocalStockPalette
import com.kelsuita.starswish.ui.withFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

// Miuix only applies the palette style and colour spec when Monet is given a key colour; without
// one it returns the platform palette as-is. Read the wallpaper seed the platform palette is built
// from so those two settings work for Monet too. Null means the device has no wallpaper palette
// (Android 8-11), where Monet falls back to the stock Miuix colours.
@SuppressLint("InlinedApi")
private fun monetSeedColor(context: Context): Color? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching {
        val json = Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages")
        val hex = json?.let { JSONObject(it).optString("android.theme.customization.system_palette") }.orEmpty()
        if (hex.isNotBlank()) {
            return Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
        }
    }
    return Color(context.resources.getColor(android.R.color.system_accent1_500, context.theme))
}
class MainActivity : ComponentActivity() {
    private var revision by mutableIntStateOf(0)
    // Bumped once per foreground return so the Monet seed is re-read after a wallpaper change
    // without re-reading it on every store mutation.
    private var resumeTick by mutableIntStateOf(0)
    private var confirmBalanceRequested by mutableStateOf(false)
    // The app lock is drawn over the app rather than replacing it; [lockSettings] is re-read on
    // every resume so enabling or changing it needs no restart.
    private var appLocked by mutableStateOf(false)
    private var lockSettings by mutableStateOf(AppLockSettings())
    private var deviceSecure by mutableStateOf(false)
    // When the app was last paused, so an auto-lock threshold can be applied on return.
    private var pausedAt = 0L
    // Locking the moment the display goes off must not wait for the auto-lock delay. The store is
    // re-read here because the switches can be flipped between two resumes.
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_SCREEN_OFF) return
            val store = SavingsStore(this@MainActivity)
            val settings = store.appLockSettings()
            if (!settings.enabled || !settings.lockOnScreenOff) return
            store.clearAppLockPersistedUnlock()
            lockSettings = settings
            appLocked = true
            pausedAt = 0L
        }
    }
    // Set by the finished-download notification; cleared once the theme page is open.
    private var themeRequested by mutableStateOf(false)
    // Set by a milestone notification; the wish detail page opens once the goals are loaded.
    private var openGoalRequested by mutableStateOf<String?>(null)
    // Set by the monthly reminder; a base tab index (0..3) is opened through the pager.
    private var openTabRequested by mutableStateOf<Int?>(null)
    // A notice for the app's snackbar host, handed over once (e.g. the lock auto-disabled).
    private var pendingNotice by mutableStateOf<String?>(null)
    override fun onDestroy() {
        unregisterReceiver(screenOffReceiver)
        super.onDestroy()
    }
    override fun onResume() {
        super.onResume()
        AppForeground.resumed = true
        // The process can stay alive for days, so the daily catch-up is checked whenever the
        // app comes back to the foreground, not only when a new process starts.
        WebDavBackupScheduler.ensure(this, SavingsStore(this))
        refreshAppLock()
        revision++
        resumeTick++
    }
    override fun onPause() {
        AppForeground.resumed = false
        // A configuration change (rotation, ui mode, font scale) recreates the activity without
        // leaving the app. Recording a pause there would make an "immediately" auto-lock fire on
        // the restored instance; a real backgrounding still stamps pausedAt for refreshAppLock.
        if (!isChangingConfigurations) {
            val now = System.currentTimeMillis()
            pausedAt = now
            val store = SavingsStore(this)
            val settings = store.appLockSettings()
            if (settings.enabled && settings.persistUnlocked && !appLocked) {
                store.setAppLockBackgroundAt(now)
            }
        }
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // A recreation (rotation, theme change) must keep the current lock state instead of
        // re-locking; the background timestamp lets the auto-lock threshold still apply.
        outState.putBoolean(STATE_APP_LOCKED, appLocked)
        outState.putLong(STATE_PAUSED_AT, pausedAt)
    }
    /** Re-reads the lock options and applies the auto-lock threshold for the time spent away. */
    private fun refreshAppLock(initial: Boolean = false) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        deviceSecure = keyguard?.isDeviceSecure == true
        val store = SavingsStore(this)
        val settings = store.appLockSettings()
        lockSettings = settings
        when {
            !settings.enabled -> {
                if (appLocked) store.clearAppLockPersistedUnlock()
                appLocked = false
            }
            !AppLock.usable(settings) -> {
                // A PIN is the only way in; an enabled lock without one could never be passed.
                store.setAppLockEnabled(false)
                store.clearAppLockPersistedUnlock()
                lockSettings = settings.copy(enabled = false)
                appLocked = false
                pendingNotice = tr("app_lock.disabled_no_pin")
            }
            initial -> {
                // A cold start only stays unlocked when the user opted into persisting the
                // unlocked state and neither the reboot switch nor the timeout has expired.
                val persisted = settings.persistUnlocked && store.appLockPersistedUnlock()
                val nowElapsed = android.os.SystemClock.elapsedRealtime()
                val rebooted = persisted && settings.lockAfterReboot && AppLock.rebootedSinceUnlock(
                    storedBootCount = store.appLockPersistBootCount(),
                    currentBootCount = currentBootCount(),
                    storedElapsedMs = store.appLockPersistElapsedAt(),
                    currentElapsedMs = nowElapsed,
                )
                val backgroundAt = store.appLockBackgroundAt()
                val awayTooLong = persisted && backgroundAt > 0L && AppLock.shouldLock(
                    enabled = true,
                    autoLockSeconds = settings.autoLockSeconds,
                    backgroundedForMillis = System.currentTimeMillis() - backgroundAt,
                )
                if (!persisted || rebooted || awayTooLong) {
                    appLocked = true
                    store.clearAppLockPersistedUnlock()
                } else {
                    appLocked = false
                    store.setAppLockBackgroundAt(0L)
                }
            }
            else -> {
                if (!appLocked && pausedAt > 0L && AppLock.shouldLock(
                    enabled = true,
                    autoLockSeconds = settings.autoLockSeconds,
                    backgroundedForMillis = System.currentTimeMillis() - pausedAt,
                )) {
                    appLocked = true
                    store.clearAppLockPersistedUnlock()
                }
            }
        }
        pausedAt = 0L
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        confirmBalanceRequested = intent.action == ACTION_CONFIRM_BALANCE
        themeRequested = intent.getBooleanExtra(FontDownloads.EXTRA_OPEN_THEME, false)
        openGoalRequested = intent.getStringExtra(EXTRA_GOAL_ID)
        openTabRequested = intent.getIntExtra(EXTRA_OPEN_TAB, -1).takeIf { it in 0..3 }
        handleUpdateIntent(intent)
        revision++
    }
    // The update notifications either reopen the update dialog or go straight to the installer.
    private fun handleUpdateIntent(intent: Intent) {
        if (intent.getBooleanExtra(AppUpdates.EXTRA_INSTALL_UPDATE, false)) {
            intent.removeExtra(AppUpdates.EXTRA_INSTALL_UPDATE)
            when (AppUpdates.install(this)) {
                AppUpdates.InstallResult.NeedsPermission ->
                    pendingNotice = tr("about.update_allow_install")
                AppUpdates.InstallResult.Missing ->
                    pendingNotice = tr("about.update_file_missing")
                else -> Unit
            }
        } else if (intent.getBooleanExtra(AppUpdates.EXTRA_OPEN_UPDATE, false)) {
            intent.removeExtra(AppUpdates.EXTRA_OPEN_UPDATE)
            AppUpdates.reopenDialog()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The framework pauses and stops the activity before it delivers ACTION_SCREEN_OFF, so a
        // receiver bound to the started state was already gone when the broadcast arrived. Hold it
        // for the activity's whole lifetime instead (paired with onDestroy) so screen-off still
        // locks while the app is in the background.
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        confirmBalanceRequested = intent.action == ACTION_CONFIRM_BALANCE
        themeRequested = intent.getBooleanExtra(FontDownloads.EXTRA_OPEN_THEME, false)
        openGoalRequested = intent.getStringExtra(EXTRA_GOAL_ID)
        openTabRequested = intent.getIntExtra(EXTRA_OPEN_TAB, -1).takeIf { it in 0..3 }
        enableEdgeToEdge()
        val store = SavingsStore(this)
        GoalMilestones.ensureChannels(this)
        NotificationReminders.sync(this, store.notificationSettings())
        // The language lives outside the appearance snapshot: every screen reads it through
        // Languages.tr while composing, so updating it here repaints without a restart.
        Languages.set(AppLanguage.entries[store.language()])
        UpdateNotifications.ensureChannel(this)
        if (savedInstanceState == null) handleUpdateIntent(intent)
        // Upgrade goal links before the banner or cards read the stored wishes. This stays on the
        // main thread on purpose: the UI must not read goals before the migration finishes, and
        // after the first launch the two flag reads make it a no-op.
        store.migrateGoalLinks()
        // Give legacy accounts their first balance sample before the statistics page can read them.
        store.migrateAccountHistory()
        // The read-mode selector is no longer behind developer options; settle a stored WebDAV choice
        // that developer mode was suppressing before any screen reads it.
        store.migrateBalanceReadMode()
        if (savedInstanceState != null) {
            appLocked = savedInstanceState.getBoolean(STATE_APP_LOCKED, false)
            pausedAt = savedInstanceState.getLong(STATE_PAUSED_AT, 0L)
        }
        refreshAppLock(initial = savedInstanceState == null)
        // Older builds downloaded four static Noto files; the serif option now uses one VF file, so
        // free the old copies on the first launch after the upgrade.
        AppFonts.cleanupLegacyNoto(this)
        // A font download cut short by a killed process leaves the choice pointing at a file
        // that is not there; settle that before any screen reads the appearance.
        store.reconcileSerifDownload()
        setContent {
            val appearance = remember(revision) { store.appearance() }
            // Scale every dp and sp in the app together; fontScale stays the user's system setting.
            val systemDensity = LocalDensity.current
            val uiDensity = remember(systemDensity, appearance.uiScale) {
                Density(systemDensity.density * appearance.uiScale, systemDensity.fontScale)
            }
            val dark = when (appearance.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            // Demo-style accent: the Monet switch selects dynamic colours; with Default key colour
            // the platform wallpaper drives the palette, otherwise the chosen Key Color seeds it.
            val monetSeed = remember(resumeTick) { monetSeedColor(this@MainActivity) }
            val seedIndex = appearance.withMonet(appearance.monetEnabled, monetSeed != null).keyColorIndex
            val keyColor = if (appearance.monetEnabled && seedIndex in 1..KEY_COLOR_COUNT) {
                Color(KEY_COLOR_VALUES[seedIndex - 1])
            } else null
            val paletteStyle = ThemePaletteStyle.entries[appearance.paletteStyle]
            val colorSpec = ThemeColorSpec.entries[appearance.colorSpec]
            val controller = remember(keyColor, dark, paletteStyle, colorSpec, appearance.monetEnabled, appearance.keyColorIndex) {
                ThemeController(
                    colorSchemeMode = when {
                        !appearance.monetEnabled -> if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light
                        keyColor != null -> if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
                        else -> ColorSchemeMode.MonetSystem
                    },
                    keyColor = keyColor,
                    paletteStyle = paletteStyle,
                    colorSpec = colorSpec,
                    isDark = dark,
                )
            }
            SideEffect {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            // Balances stay out of captures while the gate is up, and always when the user turned
            // screenshots off. Screenshot protection is independent of whether the App lock is
            // enabled. With screenshots allowed, only the recents thumbnail is hidden while the
            // lock is enabled (API 33+), so sharing a screenshot of a wish keeps working.
            val captureSettings = remember(revision, appLocked) {
                store.appLockSettings().also { lockSettings = it }
            }
            SideEffect {
                val blockCapture = appLocked || !captureSettings.allowScreenshots
                if (blockCapture) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!(captureSettings.enabled || !captureSettings.allowScreenshots))
                }
            }
            // The chosen font is loaded from storage once and cached; 全部生效 hands it to every
            // Miuix style, 一言生效 / 横幅标题生效 only to that text through the two locals.
            val chosenFont = remember(appearance.fontChoice, appearance.fontWeight, revision) {
                if (appearance.fontChoice == AppFonts.FOLLOW_SYSTEM) null
                else AppFonts.load(this@MainActivity, appearance.fontChoice, appearance.fontWeight)
            }
            val baseStyles = MiuixTheme.textStyles
            // The quote scope is available in every language, so the stored scope is used as-is.
            val fontScope = appearance.fontScope
            val appStyles = remember(chosenFont, fontScope, baseStyles) {
                if (chosenFont != null && fontScope == AppFonts.SCOPE_ALL) baseStyles.withFontFamily(chosenFont)
                else baseStyles
            }
            // The partial scopes name one text each instead of swapping every style; with both
            // ticked the family reaches the banner title and the 一言 card only.
            val bannerFont = if (AppFonts.bannerScoped(fontScope)) chosenFont else null
            val quoteFont = if (AppFonts.quoteScoped(fontScope)) chosenFont else null
            MiuixTheme(controller = controller, textStyles = appStyles) {
                val backInterceptor = remember { BackInterceptor() }
                CompositionLocalProvider(
                    LocalDensity provides uiDensity,
                    LocalContentColor provides MiuixTheme.colorScheme.onBackground,
                    LocalStockPalette provides !appearance.monetEnabled,
                    // The palette style is ignored by the stock scheme and by Monet when no seed
                    // is available; in those cases the CMF chip colours must not leak in either.
                    LocalCmfPalette provides (keyColor != null && paletteStyle == ThemePaletteStyle.Cmf),
                    LocalBannerFont provides bannerFont,
                    LocalQuoteFont provides quoteFont,
                    LocalBaseTextStyles provides baseStyles,
                    LocalBackInterceptor provides backInterceptor,
                ) {
                    // The lock screen is drawn over the app: SavingsApp keeps its state and the
                    // opaque gate (plus FLAG_SECURE below) hides the balances until it passes.
                    Box(Modifier.fillMaxSize()) {
                    SavingsApp(store, revision, { revision++ }, appearance, dark, monetSeed, ::isReaderEnabled, ::openReaderSettings, ::openXiaoxing,
                        confirmBalanceRequested, { confirmBalanceRequested = false; intent.action = null },
                        themeRequested, {
                            themeRequested = false
                            intent.removeExtra(FontDownloads.EXTRA_OPEN_THEME)
                        },
                        openGoalRequested, {
                            openGoalRequested = null
                            intent.removeExtra(EXTRA_GOAL_ID)
                        },
                        openTabRequested, {
                            openTabRequested = null
                            intent.removeExtra(EXTRA_OPEN_TAB)
                        },
                        pendingNotice, { pendingNotice = null }, appLocked, {
                            val s = SavingsStore(this@MainActivity)
                            s.clearAppLockPersistedUnlock()
                            lockSettings = s.appLockSettings()
                            pausedAt = 0L
                            appLocked = true
                        })
                    // The gate fades out over the app instead of vanishing in one frame; it stays
                    // composed through the tail, so back must stop exiting the activity by then.
                    AnimatedVisibility(
                        visible = appLocked,
                        enter = fadeIn(tween(260)),
                        exit = fadeOut(tween(260)),
                    ) {
                        AppLockGate(
                            settings = captureSettings,
                            deviceSecure = deviceSecure,
                            interactive = appLocked,
                            onVerifyPin = { pin -> store.verifyAppLockPin(pin) },
                            pinRetryAfterMillis = { store.appLockPinRetryAfterMillis() },
                            pinFailedAttempts = { store.appLockPinFailedAttempts() },
                            biometricAllowed = {
                                captureSettings.biometricEnabled &&
                                    !AppLock.biometricExpired(
                                        store.appLockPinLastUnlockAt(),
                                        System.currentTimeMillis(),
                                        captureSettings.biometricTimeoutSeconds,
                                    )
                            },
                            onUnlocked = { _ ->
                                // PIN verification already stamped app_lock_pin_last_at in
                                // verifyAppLockPin; biometric unlocks must not push that anchor forward.
                                store.markAppLockUnlocked(currentBootCount())
                                appLocked = false
                                pausedAt = 0L
                                revision++
                            },
                            onResetPin = { pin ->
                                val bootCount = currentBootCount()
                                val saved = withContext(Dispatchers.Default) {
                                    val digest = store.computeAppLockPinDigest(pin)
                                    withContext(Dispatchers.IO) {
                                        store.saveAppLockPinDigest(
                                            digest = digest,
                                            length = pin.length,
                                            enableLock = true,
                                            bootCount = bootCount,
                                        )
                                    }
                                }
                                if (saved) {
                                    lockSettings = store.appLockSettings()
                                    appLocked = false
                                    pausedAt = 0L
                                    revision++
                                }
                                saved
                            },
                            onExit = { finish() },
                        )
                    }
                    }
                }
            }
        }
    }
    private fun currentBootCount(): Int =
        runCatching { Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1) }.getOrDefault(-1)

    private fun isReaderEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val component = ComponentName(this, XiaoxingAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }
    private fun openReaderSettings() { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    private fun openXiaoxing(): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(XiaoxingAccessibilityService.XIAOXING_PACKAGE)
        return if (intent != null) {
            runCatching { startActivity(intent); true }.getOrDefault(false)
        } else false
    }
    companion object {
        const val ACTION_CONFIRM_BALANCE = "com.kelsuita.starswish.action.CONFIRM_BALANCE"
        const val ACTION_OPEN_GOAL = "com.kelsuita.starswish.action.OPEN_GOAL"
        const val ACTION_OPEN_TAB = "com.kelsuita.starswish.action.OPEN_TAB"
        const val EXTRA_GOAL_ID = "goal_id"
        const val EXTRA_OPEN_TAB = "open_tab"
        private const val STATE_APP_LOCKED = "app_locked"
        private const val STATE_PAUSED_AT = "paused_at"
    }
}
