package com.kelsuita.starswish

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.ExchangeRates
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.SavingsStats
import com.kelsuita.starswish.data.StatsPeriod
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SegmentedPeriodRow
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.TrendChart
import com.kelsuita.starswish.ui.dateLabel
import com.kelsuita.starswish.ui.formatBannerPercent
import com.kelsuita.starswish.ui.primaryTextButtonColors
import com.kelsuita.starswish.ui.progressAccent
import com.kelsuita.starswish.ui.timeLabel
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * The detail page for one account, built from the same three card shapes as the wish detail page:
 * a summary card (name, source, balance, updated time, memo, read action), a native-currency
 * balance trend, and the wishes this account feeds.
 *
 * Edit and delete stay in the top-bar menu, as on the wish page.
 */
@Composable
internal fun ColumnScope.AccountDetailPage(
    account: BankAccount,
    goals: List<SavingGoal>,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    decimals: Int,
    onReadBalance: () -> Unit,
    onSaveNote: (String) -> Unit,
    onOpenGoal: (String) -> Unit,
) {
    var noteDialog by remember { mutableStateOf(false) }
    val linked = remember(goals, account.id) { goals.filter { account.id in it.accountIds } }

    DetailAccountCard(
        account = account,
        onReadBalance = onReadBalance,
        onEditNote = { noteDialog = true },
    )

    AccountTrendCard(account = account)

    CardSection(title = tr("account.detail_goals")) {
        if (linked.isEmpty()) {
            Panel { Note(tr("account.detail_no_goals")) }
        } else {
            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                linked.forEach { goal ->
                    val archived = goal.archived
                    val saved = if (archived && goal.target > 0L) goal.target
                    else goal.convertedSaved(accounts, rates)
                    val progress = when {
                        archived -> 1f
                        saved == null || goal.target <= 0L -> 0f
                        else -> (saved.toDouble() / goal.target).toFloat().coerceIn(0f, 1f)
                    }
                    ArrowPreference(
                        title = goal.title,
                        summary = saved?.let { Money.display(it, goal.currency) }
                            ?: tr("currency.unavailable"),
                        endActions = {
                            if (goal.target > 0L) {
                                Text(
                                    text = formatBannerPercent(progress, decimals),
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (archived) MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    else progressAccent(),
                                )
                            }
                        },
                        onClick = { onOpenGoal(goal.id) },
                    )
                }
            }
        }
    }

    AccountNoteDialog(
        show = noteDialog,
        initial = account.note,
        onDismiss = { noteDialog = false },
        onSave = { note ->
            onSaveNote(note)
            noteDialog = false
        },
    )
}

@Composable
private fun DetailAccountCard(
    account: BankAccount,
    onReadBalance: () -> Unit,
    onEditNote: () -> Unit,
) {
    Panel(topPadding = 12.dp) {
        BasicComponent(
            startAction = { IconTile("bank") },
            endActions = {
                // The source already reads under the name; the pill only has to flag a foreign
                // currency, which changes how the number below should be read.
                if (account.currency != "CNY") StatusPill(account.currency)
            },
            insideMargin = PaddingValues(0.dp),
        ) {
            Text(
                text = account.name,
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                text = tr(account.source),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        Text(
            text = Money.display(account.balance, account.currency),
            style = MiuixTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = tr("account.updated_at", timeLabel(account.updatedAt)),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (account.note.isNotBlank()) {
            Text(
                text = account.note,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        // Same full-width primary action as 更新余额 on a wish card, plus a quieter note action:
        // the memo is the only field this page edits in place.
        TextButton(
            text = tr("accessibility.read_balance"),
            onClick = onReadBalance,
            modifier = Modifier.fillMaxWidth(),
            colors = primaryTextButtonColors(),
        )
        TextButton(
            text = if (account.note.isBlank()) tr("account.add_note") else tr("account.edit_note"),
            onClick = onEditNote,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AccountTrendCard(account: BankAccount) {
    CardSection(title = tr("account.detail_trend")) {
        Panel {
            var periodIndex by rememberSaveable(account.id) {
                mutableIntStateOf(StatsPeriod.MONTH.ordinal)
            }
            val period = StatsPeriod.entries[periodIndex.coerceIn(StatsPeriod.entries.indices)]
            val report = remember(account, period) {
                SavingsStats.accountReport(account, period)
            }
            SegmentedPeriodRow(
                tabs = StatsPeriodLabels.map { tr(it) },
                selectedIndex = periodIndex,
                onSelect = { periodIndex = it },
                insideCard = true,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TrendChart(
                    points = report.points,
                    description = tr("account.detail_trend_description"),
                    currency = account.currency,
                    height = 148.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = dateLabel(report.startAt),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        text = dateLabel(report.endAt),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (report.change != 0L) {
                Text(
                    text = tr(
                        if (report.change > 0L) "account.trend_change_up" else "account.trend_change_down",
                        Money.display(abs(report.change), account.currency),
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (report.change > 0L) progressAccent() else MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AccountNoteDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    // DialogHost keeps the sheet composed until Miuix finishes its hide animation, so a tap on the
    // scrim fades the dialog out instead of removing it in one frame.
    DialogHost(show) { finished ->
        val state = remember { TextFieldState(initial) }
        AppDialog(
            show = show,
            title = tr("account.note_title"),
            onDismiss = onDismiss,
            onDismissFinished = finished,
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                    DialogAction(
                        text = tr("common.save"),
                        onClick = { onSave(state.text.toString().trim()) },
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        ) {
            GlassTextField(
                state = state,
                inputTransformation = InputTransformation.maxLengthTrim(500),
                label = tr("account.note_placeholder"),
                lineLimits = TextFieldLineLimits.MultiLine(),
            )
        }
    }
}
