package com.kelsuita.starswish

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BackupArchive
import com.kelsuita.starswish.data.BackupOptions
import com.kelsuita.starswish.data.BackupPayload
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.sync.WebDavBackup
import com.kelsuita.starswish.sync.WebDavBackupLock
import com.kelsuita.starswish.sync.WebDavBackupScheduler
import com.kelsuita.starswish.sync.WebDavBackupService
import com.kelsuita.starswish.sync.WebDavSettings
import com.kelsuita.starswish.sync.backupFailure
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import com.kelsuita.starswish.ui.preferenceFlashTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal fun formatWebDavBackupTime(at: Long): String {
    val pack = Languages.current.pack
    val locale = if (pack.isEmpty()) Locale.getDefault() else Locale.forLanguageTag(pack)
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(at))
}

private fun webDavErrorText(error: Exception): String {
    val (key, arg) = backupFailure(error)
    return if (arg == null) tr(key) else tr(key, arg)
}

@Composable
internal fun ColumnScope.WebDavBackupPage(
    store: SavingsStore,
    onRestoreBackup: (BackupPayload, WebDavBackup) -> Unit,
    onNotice: (String) -> Unit,
    onSettingsChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = LocalModalBackdrop.current
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    var configVisible by remember { mutableStateOf(false) }
    var configError by remember { mutableStateOf("") }
    val urlState = rememberTextFieldState(store.webDavBackupUrl())
    val accountState = rememberTextFieldState(store.webDavBackupAccount())
    val passwordState = rememberTextFieldState("")
    val secretState = rememberTextFieldState("")

    var remoteVisible by remember { mutableStateOf(false) }
    var remoteLoading by remember { mutableStateOf(false) }
    var remoteError by remember { mutableStateOf("") }
    var remoteBackups by remember { mutableStateOf(emptyList<WebDavBackup>()) }

    var passwordVisible by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf("") }
    var passwordTarget by remember { mutableStateOf<WebDavBackup?>(null) }

    var backupOptionsVisible by remember { mutableStateOf(false) }
    var pendingBackupOptions by remember { mutableStateOf<BackupOptions?>(null) }
    var backupPasswordVisible by remember { mutableStateOf(false) }
    var backupPasswordError by remember { mutableStateOf("") }
    var quickSyncNoticeVisible by remember { mutableStateOf(false) }

    fun refresh() {
        revision++
    }

    fun configured(): Boolean = store.webDavBackupConfigured()

    fun openConfig() {
        configError = ""
        urlState.edit { replace(0, length, store.webDavBackupUrl()) }
        accountState.edit { replace(0, length, store.webDavBackupAccount()) }
        passwordState.edit { replace(0, length, "") }
        secretState.edit { replace(0, length, "") }
        configVisible = true
    }

    fun requireConfiguration(): Boolean {
        if (configured()) return true
        onNotice(tr("backup.webdav_error_not_configured"))
        openConfig()
        return false
    }

    fun startBackup(options: BackupOptions, password: String?) {
        if (busy || !requireConfiguration()) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    WebDavBackupLock.withLock {
                        WebDavBackupService(store).backup(
                            now = System.currentTimeMillis(),
                            password = password?.takeIf { it.isNotEmpty() },
                            options = options,
                        )
                    }
                }
                onNotice(tr("backup.webdav_backup_done"))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val (key, arg) = backupFailure(error)
                store.setWebDavBackupFailure(key, arg)
                onNotice(webDavErrorText(error))
            } finally {
                busy = false
                refresh()
                onSettingsChanged()
            }
        }
    }

    fun requestBackupNow() {
        if (busy || !requireConfiguration()) return
        backupOptionsVisible = true
    }

    fun loadRemote() {
        // One listing at a time: repeated taps must not race two list() calls whose results
        // could land out of order.
        if (remoteLoading) return
        remoteLoading = true
        remoteError = ""
        scope.launch {
            try {
                remoteBackups = withContext(Dispatchers.IO) { WebDavBackupService(store).list() }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                remoteBackups = emptyList()
                remoteError = webDavErrorText(error)
            } finally {
                remoteLoading = false
            }
        }
    }

    fun openRemote() {
        if (!requireConfiguration()) return
        remoteVisible = true
        loadRemote()
    }

    fun restore(backup: WebDavBackup, secretText: String?) {
        if (busy) return
        busy = true
        passwordError = ""
        scope.launch {
            try {
                val payload = withContext(Dispatchers.IO) {
                    WebDavBackupLock.withLock {
                        WebDavBackupService(store).restore(backup, secretText)
                    }
                }
                remoteVisible = false
                passwordVisible = false
                passwordTarget = null
                onRestoreBackup(payload, backup)
            } catch (error: CancellationException) {
                throw error
            } catch (_: BackupArchive.BackupPasswordRequiredException) {
                if (secretText == null) {
                    passwordTarget = backup
                    remoteVisible = false
                    passwordVisible = true
                    passwordError = ""
                } else {
                    passwordError = tr("backup.webdav_decrypt_failed")
                }
            } catch (_: BackupArchive.BackupPasswordException) {
                if (secretText == null) {
                    passwordTarget = backup
                    remoteVisible = false
                    passwordVisible = true
                    passwordError = ""
                } else {
                    passwordError = tr("backup.webdav_decrypt_failed")
                }
            } catch (error: Exception) {
                onNotice(webDavErrorText(error))
            } finally {
                busy = false
                refresh()
            }
        }
    }

    fun saveAndTest() {
        if (busy) return
        val url = urlState.text.toString().trim().ifBlank { WebDavSettings.DEFAULT_URL }
        val account = accountState.text.toString().trim()
        if (account.isBlank()) {
            configError = tr("backup.webdav_account_required")
            return
        }
        val typedPassword = passwordState.text.toString()
        val typedSecret = secretState.text.toString()
        if (typedPassword.isEmpty() && store.encryptedWebDavBackupPassword().isBlank()) {
            configError = tr("backup.webdav_password_required")
            return
        }
        busy = true
        configError = ""
        scope.launch {
            try {
                val (encryptedPassword, encryptedSecret) = withContext(Dispatchers.IO) {
                    val password = if (typedPassword.isNotEmpty()) {
                        WebDavSettings.encryptPassword(typedPassword)
                    } else {
                        store.encryptedWebDavBackupPassword()
                    }
                    val secret = if (typedSecret.isNotEmpty()) {
                        WebDavSettings.encryptPassword(typedSecret)
                    } else {
                        store.encryptedWebDavBackupSecret()
                    }
                    password to secret
                }
                // Test first, persist only on success: a typo must not replace a working
                // configuration or hand broken credentials to the automatic backup worker.
                WebDavBackupService(store).testConnection(url, account, encryptedPassword)
                withContext(Dispatchers.IO) {
                    WebDavBackupLock.withLock {
                        store.saveWebDavBackupSettings(url, account, encryptedPassword, encryptedSecret)
                    }
                }
                store.clearWebDavBackupFailure()
                refresh()
                configVisible = false
                passwordState.edit { replace(0, length, "") }
                secretState.edit { replace(0, length, "") }
                WebDavBackupScheduler.ensure(context, store)
                onSettingsChanged()
                onNotice(tr("backup.webdav_connected"))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                configError = webDavErrorText(error)
            } finally {
                busy = false
            }
        }
    }

    fun setAutoBackup(enabled: Boolean) {
        if (enabled && !requireConfiguration()) return
        store.setWebDavBackupEnabled(enabled)
        if (enabled) WebDavBackupScheduler.ensure(context, store) else WebDavBackupScheduler.cancel(context)
        refresh()
        onSettingsChanged()
        onNotice(tr(if (enabled) "backup.webdav_auto_enabled" else "backup.webdav_auto_disabled"))
    }

    fun requestQuickSync(enabled: Boolean) {
        if (enabled) {
            if (!requireConfiguration()) return
            quickSyncNoticeVisible = true
        } else {
            store.setQuickSyncEnabled(false)
            refresh()
            onSettingsChanged()
            onNotice(tr("backup.quick_sync_disabled"))
        }
    }

    fun confirmQuickSync() {
        store.setQuickSyncEnabled(true)
        quickSyncNoticeVisible = false
        refresh()
        onSettingsChanged()
        onNotice(tr("backup.quick_sync_enabled"))
    }

    // Read on every composition instead of caching: the worker may finish while this page is
    // open, and the status card should not keep the value it saw before that.
    val lastAt = store.webDavBackupLastAt()
    val lastFailure = store.webDavBackupLastFailure()
    val autoEnabled = store.webDavBackupEnabled()
    val configuredNow = store.webDavBackupConfigured()
    val intervalHours = store.webDavBackupIntervalHours()
    val keepCount = store.webDavBackupKeep()
    val wifiOnly = store.webDavBackupWifiOnly()
    val quickSyncEnabled = store.quickSyncEnabled()
    val now = System.currentTimeMillis()
    val intervalMs = intervalHours * 60L * 60L * 1000L
    val hourOptions = (listOf(1, 3, 6, 12, 24, 72) + intervalHours).distinct().sorted()
    val keepOptions = (listOf(10, 30, 50, 100) + keepCount).distinct().sorted()
    val failureText = lastFailure?.let { failure ->
        if (failure.arg == null) tr(failure.key) else tr(failure.key, failure.arg)
    }

    key(revision) {
        CardSection(title = tr("backup.webdav_status_title")) {
            Panel {
                Text(
                    text = tr(
                        "backup.webdav_status_last",
                        if (lastAt > 0) formatWebDavBackupTime(lastAt) else tr("backup.webdav_status_never"),
                    ),
                    style = MiuixTheme.textStyles.body1,
                )
                Text(
                    text = if (autoEnabled) {
                        if (lastAt > 0 && now - lastAt < intervalMs) {
                            tr("backup.webdav_status_next", formatWebDavBackupTime(lastAt + intervalMs))
                        } else {
                            tr("backup.webdav_status_next_today")
                        }
                    } else {
                        tr("backup.webdav_status_auto_off")
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (failureText != null) {
                    Text(
                        text = tr("backup.webdav_status_failed", failureText),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    CardSection(title = tr("backup.webdav_actions_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("backup.webdav_backup_now"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.webdav_backup_now")),
                summary = tr("backup.webdav_backup_now_summary"),
                enabled = !busy,
                onClick = ::requestBackupNow,
            )
            ArrowPreference(
                title = tr("backup.webdav_restore"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.webdav_restore")),
                summary = tr("backup.webdav_restore_summary"),
                enabled = !busy,
                onClick = ::openRemote,
            )
        }
    }

    CardSection(title = tr("backup.webdav_auto_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("backup.webdav_auto_switch"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.webdav_auto_switch")),
                summary = if (autoEnabled) {
                    tr("backup.webdav_auto_summary_on_hours", tr("backup.hours_value", intervalHours))
                } else {
                    tr("backup.webdav_auto_summary_off")
                },
                checked = autoEnabled,
                onCheckedChange = ::setAutoBackup,
            )
            GlassDropdownPreference(
                backdrop = backdrop,
                title = tr("backup.auto_interval_title"),
                modifier = Modifier.preferenceFlashTarget("webdav:${tr("backup.auto_interval_title")}"),
                summary = tr("backup.auto_interval_summary", tr("backup.hours_value", intervalHours)),
                items = hourOptions.map { tr("backup.hours_value", it) },
                selectedIndex = hourOptions.indexOf(intervalHours).coerceAtLeast(0),
                onSelectedIndexChange = { index ->
                    hourOptions.getOrNull(index)?.let { hours ->
                        store.setWebDavBackupIntervalHours(hours)
                        refresh()
                        WebDavBackupScheduler.ensure(context, store)
                        onSettingsChanged()
                    }
                },
            )
            GlassDropdownPreference(
                backdrop = backdrop,
                title = tr("backup.auto_retention_title"),
                modifier = Modifier.preferenceFlashTarget("webdav:${tr("backup.auto_retention_title")}"),
                summary = tr("backup.auto_retention_summary", keepCount),
                items = keepOptions.map { tr("backup.retention_value", it) },
                selectedIndex = keepOptions.indexOf(keepCount).coerceAtLeast(0),
                onSelectedIndexChange = { index ->
                    keepOptions.getOrNull(index)?.let { count ->
                        store.setWebDavBackupKeep(count)
                        refresh()
                        onSettingsChanged()
                    }
                },
            )
            SwitchPreference(
                title = tr("backup.auto_wifi_only"),
                modifier = Modifier.preferenceFlashTarget("webdav:${tr("backup.auto_wifi_only")}"),
                summary = tr("backup.webdav_auto_wifi_only_summary"),
                checked = wifiOnly,
                onCheckedChange = { value ->
                    store.setWebDavBackupWifiOnly(value)
                    refresh()
                    WebDavBackupScheduler.ensure(context, store)
                    onSettingsChanged()
                },
            )
        }
    }

    CardSection(title = tr("backup.quick_sync_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("backup.quick_sync_switch"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.quick_sync_switch")),
                summary = if (quickSyncEnabled) tr("backup.quick_sync_summary_on")
                else tr("backup.quick_sync_summary_off"),
                checked = quickSyncEnabled,
                onCheckedChange = ::requestQuickSync,
            )
        }
    }

    CardSection(title = tr("backup.webdav_settings_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("backup.webdav_settings"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.webdav_settings")),
                summary = if (configuredNow) {
                    val host = Uri.parse(store.webDavBackupUrl()).host.orEmpty()
                    tr("backup.webdav_settings_summary_configured", host.ifBlank { store.webDavBackupUrl() })
                } else {
                    tr("backup.webdav_settings_summary_missing")
                },
                onClick = ::openConfig,
            )
        }
    }

    BackupOptionsSheet(
        visible = backupOptionsVisible,
        initial = store.backupOptions(),
        busy = busy,
        confirmLabel = tr("common.next"),
        onDismiss = { if (!busy) backupOptionsVisible = false },
        onConfirm = { options ->
            store.saveBackupOptions(options)
            pendingBackupOptions = options
            backupOptionsVisible = false
            backupPasswordError = ""
            backupPasswordVisible = true
        },
    )

    BackupPasswordSheet(
        visible = backupPasswordVisible,
        title = tr("backup.export_password_title"),
        note = tr("backup.export_password_note_auto"),
        confirmLabel = tr("backup.webdav_backup_now"),
        allowEmpty = true,
        busy = busy,
        error = backupPasswordError,
        onDismiss = { if (!busy) backupPasswordVisible = false },
        onConfirm = { password ->
            val options = pendingBackupOptions ?: store.backupOptions()
            backupPasswordVisible = false
            startBackup(options, password.takeIf { it.isNotEmpty() })
        },
    )

    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = configVisible,
        title = tr("backup.webdav_sheet_title"),
        startAction = { BackupSheetAction(iconClose, tr("common.cancel")) { if (!busy) configVisible = false } },
        endAction = { BackupSheetAction(iconOk, tr("common.confirm"), enabled = !busy) { saveAndTest() } },
        onDismissRequest = { if (!busy) configVisible = false },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallTitle(text = tr("backup.webdav_connection"), insideMargin = SectionTitlePadding)
            GlassCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassTextField(
                        state = urlState,
                        label = tr("webdav.url"),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    GlassTextField(
                        state = accountState,
                        label = tr("webdav.account"),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    GlassTextField(
                        state = passwordState,
                        label = tr("webdav.password"),
                        inputTransformation = InputTransformation { },
                        outputTransformation = { replace(0, length, "•".repeat(length)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                    GlassTextField(
                        state = secretState,
                        label = tr("backup.webdav_secret"),
                        inputTransformation = InputTransformation { },
                        outputTransformation = { replace(0, length, "•".repeat(length)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
            }
            Text(
                text = tr("backup.webdav_secret_note_zip"),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (store.encryptedWebDavBackupPassword().isNotBlank() || store.encryptedWebDavBackupSecret().isNotBlank()) {
                Text(
                    text = tr("backup.webdav_keep_secret"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (configError.isNotEmpty()) {
                Text(
                    text = configError,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (busy) {
                Text(
                    text = tr("backup.webdav_testing"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = remoteVisible,
        title = tr("backup.webdav_restore_title"),
        startAction = { BackupSheetAction(iconClose, tr("common.cancel")) { remoteVisible = false } },
        onDismissRequest = { remoteVisible = false },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = tr("backup.webdav_restore_note"),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            when {
                remoteLoading -> Text(
                    text = tr("backup.webdav_restore_loading"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                remoteError.isNotEmpty() -> Text(
                    text = remoteError,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
                remoteBackups.isEmpty() -> Text(
                    text = tr("backup.webdav_restore_empty"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                else -> GlassCard(Modifier.fillMaxWidth()) {
                    remoteBackups.forEach { backup ->
                        ArrowPreference(
                            title = formatWebDavBackupTime(backup.modified),
                            summary = Formatter.formatShortFileSize(context, backup.length),
                            enabled = !busy,
                            onClick = { restore(backup, null) },
                        )
                    }
                }
            }
            if (busy) {
                Text(
                    text = tr("backup.webdav_restore_running"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    BackupPasswordSheet(
        visible = passwordVisible,
        title = tr("backup.webdav_decrypt_title"),
        note = tr("backup.password_note_read"),
        confirmLabel = tr("common.confirm"),
        busy = busy,
        error = passwordError,
        onDismiss = { if (!busy) { passwordVisible = false; passwordTarget = null } },
        onConfirm = { password ->
            val target = passwordTarget ?: return@BackupPasswordSheet
            restore(target, password)
        },
    )

    DialogHost(quickSyncNoticeVisible) { finished ->
        AppDialog(
            show = quickSyncNoticeVisible,
            title = tr("backup.quick_sync_notice_title"),
            onDismiss = { quickSyncNoticeVisible = false },
            onDismissFinished = { finished() },
            actionSpacing = 24.dp,
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(
                        text = tr("common.cancel"),
                        onClick = { quickSyncNoticeVisible = false },
                        modifier = Modifier.weight(1f),
                    )
                    DialogAction(
                        text = tr("common.confirm"),
                        onClick = ::confirmQuickSync,
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    )
                }
            },
        ) {
            Note(tr("backup.quick_sync_notice_body"))
            Note(tr("backup.quick_sync_notice_detail"))
        }
    }
}
