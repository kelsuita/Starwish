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
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding

@Composable
internal fun BackupPage(
    busy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        ArrowPreference(title = tr("backup.export"), summary = tr("backup.export_summary"),
            enabled = !busy, onClick = onExport)
        ArrowPreference(title = tr("backup.import"), summary = tr("settings.import_export_summary_short"),
            enabled = !busy, onClick = onImport)
    }
    if (busy) Note(tr("backup.processing"))
    SmallTitle(tr("common.notice"), insideMargin = SectionTitlePadding)
    Panel {
        Note(tr("backup.plain_json_note"))
        Note(tr("backup.excludes_note"))
    }
}
