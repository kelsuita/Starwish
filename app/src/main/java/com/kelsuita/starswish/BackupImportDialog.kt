package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.ui.DialogAction
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import com.kelsuita.starswish.data.*
import java.util.Date
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.Note

@Composable
internal fun BackupImportDialog(
    visible: Boolean,
    backup: BackupData?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onConfirm: (BackupData) -> Unit,
) {
    DialogHost(visible) { finished ->
        backup?.let { backup ->
            AppDialog(
                show = visible,
                title = tr("backup.import_title"),
                onDismiss = { if (!busy) onDismiss() },
                onDismissFinished = { onDismissFinished(); finished() },
                actionSpacing = 24.dp,
                actions = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DialogAction(text = tr("common.cancel"), onClick = onDismiss,
                            enabled = !busy, modifier = Modifier.weight(1f))
                        DialogAction(text = tr("backup.confirm_import"), onClick = { onConfirm(backup) },
                            enabled = !busy, modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary)
                    }
                },
            ) {
                Note(tr("backup.confirm_summary", backup.accounts.size, backup.goals.size))
                if (!backup.favorites.isNullOrEmpty()) {
                    Note(tr("backup.confirm_favorites", backup.favorites.size))
                }
                if (backup.exportedAt > 0L) {
                    val date = java.text.DateFormat.getDateTimeInstance().format(Date(backup.exportedAt))
                    Note(tr("backup.created_at", date))
                }
            }
        }
    }
}
