package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.Card
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel

@Composable
internal fun BackupPage(
    busy: Boolean,
    webDavConfigured: Boolean,
    webDavLastAt: Long,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenWebDav: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        ArrowPreference(title = tr("backup.export"), summary = tr("backup.export_summary"),
            enabled = !busy, onClick = onExport)
        ArrowPreference(title = tr("backup.import"), summary = tr("settings.import_export_summary_short"),
            enabled = !busy, onClick = onImport)
    }
    if (busy) Note(tr("backup.processing"))
    CardSection(title = tr("backup.cloud_title")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("backup.webdav_title"),
                summary = webDavBackupSummary(webDavConfigured, webDavLastAt),
                enabled = !busy,
                onClick = onOpenWebDav,
            )
        }
    }
    CardSection(title = tr("common.notice")) {
        Panel {
            Note(tr("backup.plain_json_note"))
            Note(tr("backup.excludes_note"))
            Note(tr("backup.webdav_excludes_note"))
        }
    }
}

private fun webDavBackupSummary(configured: Boolean, lastAt: Long): String = when {
    !configured -> tr("backup.webdav_summary_not_configured")
    lastAt > 0 -> tr("backup.webdav_summary_last", formatWebDavBackupTime(lastAt))
    else -> tr("backup.webdav_summary_never")
}
