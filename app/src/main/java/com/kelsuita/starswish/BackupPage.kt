package com.kelsuita.starswish

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
internal fun BackupPage(
    busy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        ArrowPreference(
            title = tr("backup.export"),
            modifier = Modifier.preferenceFlashTarget(tr("backup.export")),
            summary = tr("backup.export_summary"),
            enabled = !busy,
            onClick = onExport,
        )
        ArrowPreference(
            title = tr("backup.import"),
            modifier = Modifier.preferenceFlashTarget(tr("backup.import")),
            summary = tr("settings.import_export_summary_short"),
            enabled = !busy,
            onClick = onImport,
        )
    }
    if (busy) Note(tr("backup.processing"))
    CardSection(title = tr("common.notice")) {
        Panel {
            Note(tr("backup.plain_json_note"))
            Note(tr("backup.excludes_note"))
        }
    }
}
