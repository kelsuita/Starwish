package com.kelsuita.starswish

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BackupData
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.sync.WebDavBackup
import com.kelsuita.starswish.sync.WebDavBackupCrypto
import com.kelsuita.starswish.sync.WebDavBackupScheduler
import com.kelsuita.starswish.sync.WebDavBackupService
import com.kelsuita.starswish.sync.WebDavSettings
import com.kelsuita.starswish.sync.backupFailure
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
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
    onRestoreBackup: (BackupData) -> Unit,
    onNotice: (String) -> Unit,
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
    val passwordInput = rememberTextFieldState("")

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

    fun backupNow() {
        if (busy || !requireConfiguration()) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { WebDavBackupService(store).backup() }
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
            }
        }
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
                val data = withContext(Dispatchers.IO) { WebDavBackupService(store).restore(backup, secretText) }
                remoteVisible = false
                passwordVisible = false
                passwordInput.edit { replace(0, length, "") }
                onRestoreBackup(data)
            } catch (error: CancellationException) {
                throw error
            } catch (error: WebDavBackupCrypto.CryptoException) {
                if (secretText == null) {
                    // The backup was made with an older password: ask for it instead of
                    // pretending the whole restore failed.
                    passwordTarget = backup
                    remoteVisible = false
                    passwordVisible = true
                    passwordInput.edit { replace(0, length, "") }
                } else {
                    passwordError = tr("backup.webdav_decrypt_failed")
                }
            } catch (error: Exception) {
                onNotice(webDavErrorText(error))
            } finally {
                busy = false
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
        if (typedSecret.isNotEmpty() && typedSecret.length < WebDavBackupCrypto.MIN_SECRET_LENGTH) {
            configError = tr("backup.webdav_invalid_secret", WebDavBackupCrypto.MIN_SECRET_LENGTH)
            return
        }
        if (typedPassword.isEmpty() && store.encryptedWebDavBackupPassword().isBlank()) {
            configError = tr("backup.webdav_password_required")
            return
        }
        if (typedSecret.isEmpty() && store.encryptedWebDavBackupSecret().isBlank()) {
            configError = tr("backup.webdav_secret_required")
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
                // configuration or hand broken credentials to the daily backup worker.
                WebDavBackupService(store).testConnection(url, account, encryptedPassword)
                withContext(Dispatchers.IO) {
                    store.saveWebDavBackupSettings(url, account, encryptedPassword, encryptedSecret)
                }
                store.clearWebDavBackupFailure()
                refresh()
                configVisible = false
                passwordState.edit { replace(0, length, "") }
                secretState.edit { replace(0, length, "") }
                WebDavBackupScheduler.ensure(context, store)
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
        onNotice(tr(if (enabled) "backup.webdav_auto_enabled" else "backup.webdav_auto_disabled"))
    }

    // Read on every composition instead of caching: the daily worker may finish while this page
    // is open, and the status card should not keep the value it saw before that.
    val lastAt = store.webDavBackupLastAt()
    val lastFailure = store.webDavBackupLastFailure()
    val autoEnabled = store.webDavBackupEnabled()
    val configuredNow = store.webDavBackupConfigured()
    val now = System.currentTimeMillis()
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
                        if (lastAt > 0 && now - lastAt < 24L * 60 * 60 * 1000) {
                            tr("backup.webdav_status_next", formatWebDavBackupTime(lastAt + 24L * 60 * 60 * 1000))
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
                summary = tr("backup.webdav_backup_now_summary"),
                enabled = !busy,
                onClick = ::backupNow,
            )
            ArrowPreference(
                title = tr("backup.webdav_restore"),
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
                summary = if (autoEnabled) tr("backup.webdav_auto_summary_on")
                else tr("backup.webdav_auto_summary_off"),
                checked = autoEnabled,
                onCheckedChange = ::setAutoBackup,
            )
        }
    }

    CardSection(title = tr("backup.webdav_settings_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("backup.webdav_settings"),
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
                text = tr("backup.webdav_secret_note"),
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

    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = passwordVisible,
        title = tr("backup.webdav_decrypt_title"),
        startAction = { BackupSheetAction(iconClose, tr("common.cancel")) { if (!busy) passwordVisible = false } },
        endAction = {
            BackupSheetAction(iconOk, tr("common.confirm"), enabled = !busy) {
                val target = passwordTarget ?: return@BackupSheetAction
                val secret = passwordInput.text.toString()
                if (secret.isBlank()) {
                    passwordError = tr("backup.webdav_secret_required")
                    return@BackupSheetAction
                }
                restore(target, secret)
            }
        },
        onDismissRequest = { if (!busy) passwordVisible = false },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().padding(innerPadding).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = tr("backup.webdav_decrypt_note"),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    GlassTextField(
                        state = passwordInput,
                        label = tr("backup.webdav_secret"),
                        outputTransformation = { replace(0, length, "•".repeat(length)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
            }
            if (passwordError.isNotEmpty()) {
                Text(
                    text = passwordError,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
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
}

@Composable
private fun BackupSheetAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .semantics { if (!enabled) disabled() },
    ) {
        Icon(icon, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface)
    }
}
