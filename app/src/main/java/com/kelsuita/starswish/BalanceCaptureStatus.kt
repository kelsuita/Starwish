package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.*
import com.kelsuita.starswish.ui.primaryTextButtonColors
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.timeLabel

@Composable
internal fun BalanceCaptureStatus(
    candidate: BalanceCandidate?,
    accounts: List<BankAccount>,
    request: CaptureRequest?,
    captureTotal: Int,
    queuedCount: Int,
    onIgnore: () -> Unit,
    onConfirm: () -> Unit,
    onCancelRead: () -> Unit,
) {
    val shown = candidate
    if (shown != null) {
        val account = accounts.firstOrNull { it.id == shown.accountId }
        Panel {
            StatusPill(tr("accessibility.waiting_confirm"))
            Text(account?.name ?: tr("account.error_already_deleted"), style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
            Text(Money.display(shown.balance, shown.currency), style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
            if (captureTotal > 1) Note(tr("accessibility.queue_progress",
                (captureTotal - queuedCount + 1).coerceAtLeast(1), captureTotal))
            Note(tr("accessibility.recognized_at", timeLabel(shown.capturedAt)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(text = tr("common.ignore"), onClick = onIgnore,
                    modifier = Modifier.weight(1f))
                TextButton(text = tr("accessibility.confirm_sync"), onClick = onConfirm,
                    enabled = account != null, modifier = Modifier.weight(1f),
                    colors = primaryTextButtonColors())
            }
        }
    }
    if (request != null && request.expiresAt > System.currentTimeMillis()) {
        Panel {
            Text(tr("accessibility.waiting_page"), style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
            if (captureTotal > 1) Note(tr("accessibility.queue_progress",
                (captureTotal - queuedCount + 1).coerceAtLeast(1), captureTotal))
            Note(tr("accessibility.read_steps_detail"))
            TextButton(text = tr("accessibility.cancel_read"),
                onClick = onCancelRead)
        }
    }
}
