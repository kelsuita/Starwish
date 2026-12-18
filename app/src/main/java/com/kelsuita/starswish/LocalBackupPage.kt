package com.kelsuita.starswish

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BackupArchive
import com.kelsuita.starswish.data.BackupOptions
import com.kelsuita.starswish.data.BackupPayload
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.sync.LocalBackupFile
import com.kelsuita.starswish.sync.LocalBackupService
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.preferenceFlashTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ColumnScope.LocalBackupPage(
    store: SavingsStore,
    onImportPayload: (BackupPayload) -> Unit,
    onNotice: (String) -> Unit,
    onSettingsChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = LocalModalBackdrop.current
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    fun refresh() { revision++ }

    val treeUri = LocalBackupService.treeUri(store.localBackupTreeUri())
    val configured = treeUri != null
    val folderLabel = remember(treeUri, revision) {
        treeUri?.let { LocalBackupService.folderName(context, it) }?.takeIf { it.isNotBlank() }
            ?: store.localBackupFolderName()
    }
    val lastAt = store.localBackupLastAt()
    val lastFailure = store.localBackupLastFailure()
    val autoEnabled = store.localBackupEnabled()
    val intervalHours = store.localBackupIntervalHours()
    val keepCount = store.localBackupKeep()
    val wifiOnly = store.localBackupWifiOnly()
    val now = System.currentTimeMillis()

    // Manual backup flow: content options -> optional password -> write file.
    var optionsVisible by remember { mutableStateOf(false) }
    var pendingOptions by remember { mutableStateOf<BackupOptions?>(null) }
    var backupPasswordVisible by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf("") }

    // Restore list and single-file deletion.
    var listVisible by remember { mutableStateOf(false) }
    var listLoading by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf("") }
    var files by remember { mutableStateOf(emptyList<LocalBackupFile>()) }
    var passwordTarget by remember { mutableStateOf<LocalBackupFile?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<LocalBackupFile?>(null) }
    var deleteVisible by remember { mutableStateOf(false) }
    var enableAutoAfterPick by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            if (!LocalBackupService.takePersistablePermission(context, uri)) {
                enableAutoAfterPick = false
                onNotice(tr("backup.local_backup_permission"))
                return@rememberLauncherForActivityResult
            }
            if (store.localBackupTreeUri() != uri.toString()) {
                store.setLocalBackupLastAt(0L)
                store.clearLocalBackupFailure()
            }
            store.setLocalBackupTreeUri(uri.toString())
            store.setLocalBackupFolderName(LocalBackupService.folderName(context, uri).orEmpty())
            val enableAuto = enableAutoAfterPick
            enableAutoAfterPick = false
            if (enableAuto) store.setLocalBackupEnabled(true)
            refresh()
            onSettingsChanged()
            onNotice(tr(if (enableAuto) "backup.local_auto_enabled" else "backup.local_folder_selected"))
        } else {
            enableAutoAfterPick = false
        }
    }

    fun pickFolder() {
        folderPicker.launch(LocalBackupService.defaultFolderUri())
    }

    fun backupNow(options: BackupOptions, password: String?) {
        val uri = LocalBackupService.treeUri(store.localBackupTreeUri())
        if (uri == null) {
            pickFolder()
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    LocalBackupService.backupNow(context, store, uri, options, password)
                }
                onNotice(tr("backup.local_backup_done"))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val (key, arg) = LocalBackupService.localBackupFailure(error)
                store.setLocalBackupFailure(key, arg)
                onNotice(if (arg == null) tr(key) else tr(key, arg))
            } finally {
                busy = false
                refresh()
            }
        }
    }

    fun loadFiles() {
        val uri = LocalBackupService.treeUri(store.localBackupTreeUri()) ?: return
        if (listLoading) return
        listLoading = true
        listError = ""
        scope.launch {
            try {
                files = withContext(Dispatchers.IO) { LocalBackupService.list(context, uri) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                files = emptyList()
                listError = error.message ?: tr("common.operation_failed")
            } finally {
                listLoading = false
            }
        }
    }

    fun openList() {
        if (LocalBackupService.treeUri(store.localBackupTreeUri()) == null) {
            onNotice(tr("backup.local_pick_folder_first"))
            pickFolder()
            return
        }
        listVisible = true
        loadFiles()
    }

    fun restoreFile(file: LocalBackupFile, password: String?) {
        if (busy) return
        busy = true
        passwordError = ""
        scope.launch {
            try {
                val payload = withContext(Dispatchers.IO) {
                    LocalBackupService.read(context, file.uri, password)
                }
                listVisible = false
                passwordVisible = false
                passwordTarget = null
                onImportPayload(payload)
            } catch (error: CancellationException) {
                throw error
            } catch (_: BackupArchive.BackupPasswordRequiredException) {
                passwordTarget = file
                listVisible = false
                passwordError = ""
                passwordVisible = true
            } catch (_: BackupArchive.BackupPasswordException) {
                if (password == null) {
                    passwordTarget = file
                    listVisible = false
                    passwordError = ""
                    passwordVisible = true
                } else {
                    passwordError = tr("backup.webdav_decrypt_failed")
                }
            } catch (error: Exception) {
                onNotice(tr("backup.import_failed", error.message ?: tr("backup.error_read")))
            } finally {
                busy = false
            }
        }
    }

    fun deleteFile(file: LocalBackupFile) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { LocalBackupService.delete(context, file) }
                deleteVisible = false
                onNotice(tr("backup.local_deleted"))
                refresh()
                loadFiles()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onNotice(error.message ?: tr("common.operation_failed"))
            } finally {
                busy = false
            }
        }
    }

    val failureText = lastFailure?.let { failure ->
        if (failure.arg == null) tr(failure.key) else tr(failure.key, failure.arg)
    }
    val intervalMs = intervalHours * 60L * 60L * 1000L
    val hourOptions = (listOf(1, 3, 6, 12, 24, 72) + intervalHours).distinct().sorted()
    val keepOptions = (listOf(10, 30, 50, 100) + keepCount).distinct().sorted()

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
                    text = if (autoEnabled && configured) {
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

    CardSection(title = tr("backup.local_folder_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("backup.local_folder"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.local_folder")),
                summary = if (configured) {
                    folderLabel.ifBlank { store.localBackupTreeUri() }
                } else {
                    tr("backup.local_folder_not_selected")
                },
                onClick = ::pickFolder,
            )
            ArrowPreference(
                title = tr("backup.local_backup_now"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.local_backup_now")),
                summary = tr("backup.local_backup_now_summary"),
                enabled = !busy,
                onClick = {
                    if (LocalBackupService.treeUri(store.localBackupTreeUri()) == null) {
                        onNotice(tr("backup.local_pick_folder_first"))
                        pickFolder()
                    } else {
                        optionsVisible = true
                    }
                },
            )
            ArrowPreference(
                title = tr("backup.local_restore"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.local_restore")),
                summary = tr("backup.local_restore_summary"),
                enabled = !busy,
                onClick = ::openList,
            )
        }
    }

    CardSection(title = tr("backup.webdav_auto_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("backup.local_auto_switch"),
                modifier = Modifier.preferenceFlashTarget(tr("backup.local_auto_switch")),
                summary = if (autoEnabled) tr("backup.local_auto_summary_on")
                else tr("backup.webdav_auto_summary_off"),
                checked = autoEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && LocalBackupService.treeUri(store.localBackupTreeUri()) == null) {
                        onNotice(tr("backup.local_pick_folder_first"))
                        enableAutoAfterPick = true
                        pickFolder()
                    } else {
                        store.setLocalBackupEnabled(enabled)
                        refresh()
                        onSettingsChanged()
                        onNotice(tr(if (enabled) "backup.local_auto_enabled" else "backup.webdav_auto_disabled"))
                    }
                },
            )
            GlassDropdownPreference(
                backdrop = backdrop,
                title = tr("backup.auto_interval_title"),
                modifier = Modifier.preferenceFlashTarget("local:${tr("backup.auto_interval_title")}"),
                summary = tr("backup.auto_interval_summary", tr("backup.hours_value", intervalHours)),
                items = hourOptions.map { tr("backup.hours_value", it) },
                selectedIndex = hourOptions.indexOf(intervalHours).coerceAtLeast(0),
                onSelectedIndexChange = { index ->
                    hourOptions.getOrNull(index)?.let {
                        store.setLocalBackupIntervalHours(it)
                        refresh()
                        onSettingsChanged()
                    }
                },
            )
            GlassDropdownPreference(
                backdrop = backdrop,
                title = tr("backup.auto_retention_title"),
                modifier = Modifier.preferenceFlashTarget("local:${tr("backup.auto_retention_title")}"),
                summary = tr("backup.auto_retention_summary", keepCount),
                items = keepOptions.map { tr("backup.retention_value", it) },
                selectedIndex = keepOptions.indexOf(keepCount).coerceAtLeast(0),
                onSelectedIndexChange = { index ->
                    keepOptions.getOrNull(index)?.let {
                        store.setLocalBackupKeep(it)
                        refresh()
                        onSettingsChanged()
                    }
                },
            )
            SwitchPreference(
                title = tr("backup.auto_wifi_only"),
                modifier = Modifier.preferenceFlashTarget("local:${tr("backup.auto_wifi_only")}"),
                summary = tr("backup.local_auto_wifi_only_summary"),
                checked = wifiOnly,
                onCheckedChange = {
                    store.setLocalBackupWifiOnly(it)
                    refresh()
                    onSettingsChanged()
                },
            )
        }
    }

    CardSection(title = tr("common.notice")) {
        Panel {
            Note(tr("backup.local_note"))
        }
    }

    BackupOptionsSheet(
        visible = optionsVisible,
        initial = store.backupOptions(),
        busy = busy,
        confirmLabel = tr("common.next"),
        onDismiss = { if (!busy) optionsVisible = false },
        onConfirm = { options ->
            store.saveBackupOptions(options)
            pendingOptions = options
            optionsVisible = false
            passwordError = ""
            backupPasswordVisible = true
        },
    )

    BackupPasswordSheet(
        visible = backupPasswordVisible,
        title = tr("backup.export_password_title"),
        note = tr("backup.export_password_note"),
        confirmLabel = tr("backup.local_backup_now"),
        allowEmpty = true,
        busy = busy,
        error = passwordError,
        onDismiss = { if (!busy) backupPasswordVisible = false },
        onConfirm = { password ->
            val options = pendingOptions ?: store.backupOptions()
            backupPasswordVisible = false
            backupNow(options, password.takeIf { it.isNotEmpty() })
        },
    )

    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = listVisible,
        title = tr("backup.local_restore_title"),
        startAction = { BackupSheetAction(iconClose, tr("common.cancel")) { if (!busy) listVisible = false } },
        onDismissRequest = { if (!busy) listVisible = false },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = tr("backup.local_restore_note"),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            when {
                listLoading -> Text(
                    text = tr("backup.webdav_restore_loading"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                listError.isNotEmpty() -> Text(
                    text = listError,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
                files.isEmpty() -> Text(
                    text = tr("backup.local_restore_empty"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                else -> GlassCard(Modifier.fillMaxWidth()) {
                    files.forEach { file ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val stamp = if (file.modified > 0) file.modified else null
                            ArrowPreference(
                                title = if (stamp != null) formatWebDavBackupTime(stamp) else file.name,
                                summary = Formatter.formatShortFileSize(context, file.size),
                                modifier = Modifier.weight(1f),
                                enabled = !busy,
                                onClick = { restoreFile(file, null) },
                            )
                            TextButton(
                                text = tr("common.delete"),
                                enabled = !busy,
                                onClick = {
                                    deleteTarget = file
                                    deleteVisible = true
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    textColor = MiuixTheme.colorScheme.error,
                                    disabledTextColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
                                ),
                            )
                        }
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
            restoreFile(target, password)
        },
    )

    DialogHost(deleteVisible) { finished ->
        val target = deleteTarget
        if (target != null) {
            AppDialog(
                show = deleteVisible,
                title = tr("backup.local_delete_title"),
                onDismiss = { if (!busy) deleteVisible = false },
                onDismissFinished = {
                    deleteTarget = null
                    finished()
                },
                actionSpacing = 24.dp,
                actions = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DialogAction(
                            text = tr("common.cancel"),
                            onClick = { deleteVisible = false },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        )
                        DialogAction(
                            text = tr("common.delete"),
                            onClick = { deleteFile(target) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Destructive,
                        )
                    }
                },
            ) {
                Note(tr("backup.local_delete_message"))
            }
        }
    }
}
