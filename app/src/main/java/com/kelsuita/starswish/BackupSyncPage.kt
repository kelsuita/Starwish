package com.kelsuita.starswish

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.sync.LedgerReaderApp
import com.kelsuita.starswish.sync.LedgerReaderRegistry
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference

@Composable
internal fun ColumnScope.BackupSyncPage(
    readerApp: LedgerReaderApp,
    webDavMode: Boolean,
    webDavConnected: Boolean,
    starroadAutoSync: Boolean,
    webDavBackupConfigured: Boolean,
    webDavBackupLastAt: Long,
    localBackupConfigured: Boolean,
    localBackupLastAt: Long,
    onReaderAppChange: (LedgerReaderApp) -> Unit,
    onWebDavModeChange: (Boolean) -> Unit,
    onConfigureWebDav: () -> Unit,
    onStarroadAutoSyncChange: (Boolean) -> Unit,
    onOpenWebDavBackup: () -> Unit,
    onOpenLocalBackup: () -> Unit,
) {
    val modalBackdrop = LocalModalBackdrop.current
    val readerChoices = LedgerReaderRegistry.selectableApps
    CardSection(title = tr("settings.account_read_mode")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            GlassDropdownPreference(
                onSelectedIndexChange = { index ->
                    readerChoices.getOrNull(index)?.let(onReaderAppChange)
                },
                items = readerChoices.map { tr(it.labelKey) },
                selectedIndex = readerChoices.indexOf(readerApp).coerceAtLeast(0),
                title = tr("settings.read_app"),
                summary = when (readerApp) {
                    LedgerReaderApp.NONE -> tr("settings.read_app_none_summary")
                    LedgerReaderApp.XIAOXING -> tr("settings.read_app_xiaoxing_summary")
                    LedgerReaderApp.STARROAD -> tr("settings.read_app_starroad_summary")
                },
                backdrop = modalBackdrop,
                modifier = Modifier.fillMaxWidth().preferenceFlashTarget(tr("settings.read_app")),
            )
            AnimatedVisibility(
                visible = readerApp == LedgerReaderApp.XIAOXING,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // Balance reading keeps its own WebDAV credentials (webdav_*), independent of
                    // the backup WebDAV (webdav_backup_*) below.
                    GlassDropdownPreference(
                        onSelectedIndexChange = { index -> onWebDavModeChange(index == 1) },
                        items = listOf(tr("settings.read_mode_accessibility"), tr("settings.read_mode_webdav")),
                        selectedIndex = if (webDavMode) 1 else 0,
                        title = tr("settings.account_read_mode"),
                        summary = when {
                            !webDavMode -> tr("settings.account_read_mode_summary")
                            webDavConnected -> tr("settings.account_read_mode_connected")
                            else -> tr("settings.account_read_mode_not_connected")
                        },
                        backdrop = modalBackdrop,
                        modifier = Modifier.fillMaxWidth().preferenceFlashTarget(tr("settings.account_read_mode")),
                    )
                    AnimatedVisibility(
                        visible = webDavMode,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        ArrowPreference(
                            title = tr("settings.webdav_read_config"),
                            modifier = Modifier.preferenceFlashTarget(tr("settings.webdav_read_config")),
                            summary = tr("settings.webdav_read_config_summary"),
                            onClick = onConfigureWebDav,
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = readerApp == LedgerReaderApp.STARROAD,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    GlassDropdownPreference(
                        onSelectedIndexChange = { },
                        items = listOf(tr("settings.read_mode_starroad_provider")),
                        selectedIndex = 0,
                        title = tr("settings.account_read_mode"),
                        summary = tr("settings.account_read_mode_starroad_summary"),
                        backdrop = modalBackdrop,
                        modifier = Modifier.fillMaxWidth().preferenceFlashTarget(tr("settings.account_read_mode")),
                    )
                    SwitchPreference(
                        title = tr("settings.starroad_auto_sync"),
                        summary = tr("settings.starroad_auto_sync_summary"),
                        checked = starroadAutoSync,
                        onCheckedChange = onStarroadAutoSyncChange,
                        modifier = Modifier.preferenceFlashTarget(tr("settings.starroad_auto_sync")),
                    )
                }
            }
        }
    }
    CardSection(title = tr("settings.backup_sync")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("backup.webdav_title"),
                summary = when {
                    !webDavBackupConfigured -> tr("backup.sync_webdav_summary_not_configured")
                    webDavBackupLastAt > 0 -> tr("backup.sync_webdav_summary_last", formatWebDavBackupTime(webDavBackupLastAt))
                    else -> tr("backup.sync_webdav_summary_never")
                },
                onClick = onOpenWebDavBackup,
            )
            ArrowPreference(
                title = tr("backup.local_title"),
                summary = when {
                    !localBackupConfigured -> tr("backup.sync_local_summary_not_configured")
                    localBackupLastAt > 0 -> tr("backup.sync_local_summary_last", formatWebDavBackupTime(localBackupLastAt))
                    else -> tr("backup.sync_local_summary_never")
                },
                onClick = onOpenLocalBackup,
            )
        }
    }
}
