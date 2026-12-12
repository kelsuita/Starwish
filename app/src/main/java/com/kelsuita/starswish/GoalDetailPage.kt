package com.kelsuita.starswish

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.ExchangeRates
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AnimatedProgressBar
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.achievedDate
import com.kelsuita.starswish.ui.dateLabel
import com.kelsuita.starswish.ui.formatBannerPercent
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.progressAccent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Creation stamps older than this are the 1970 placeholder written by legacy imports. */
private const val KnownCreationTime = 946_684_800_000L

/**
 * A compact read-only detail page for one wish. It is the landing page of a milestone
 * notification; editing still goes through the shared editor dialog.
 */
@Composable
internal fun ColumnScope.GoalDetailPage(
    goal: SavingGoal,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    decimals: Int,
    onEdit: () -> Unit,
) {
    val hasTarget = goal.target > 0L
    val saved = if (goal.archived && hasTarget) goal.target else goal.convertedSaved(accounts, rates)
    val rawProgress = when {
        goal.archived -> 1f
        !hasTarget || saved == null -> 0f
        else -> (saved.toDouble() / goal.target).toFloat().coerceIn(0f, 1f)
    }
    val progress = animateFloatAsState(rawProgress, tween(650), label = "detail-progress")
    val completed = !hasTarget || (saved != null && saved >= goal.target)
    val linked = accounts.filter { it.id in goal.accountIds }

    CardSection(title = tr("goal.detail_progress")) {
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("goal.detail_amount"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                StatusPill(tr(if (completed) "goal.completed" else "goal.in_progress"))
            }
            if (hasTarget) {
                Text(
                    saved?.let { "${Money.display(it, goal.currency)} / ${Money.display(goal.target, goal.currency)}" }
                        ?: Money.display(goal.target, goal.currency),
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
                AnimatedProgressBar(progress, progressAccent(), MiuixTheme.colorScheme.secondaryContainer)
                Text(
                    formatBannerPercent(rawProgress, decimals),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                Note(tr("goal.detail_no_target"))
            }
            if (goal.note.isNotBlank()) {
                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                Text(
                    tr("goal.detail_note"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    goal.note,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
            }
        }
    }

    CardSection(title = tr("goal.linked_accounts")) {
        Panel {
            if (linked.isEmpty()) {
                Note(tr("goal.no_linked_accounts"))
            } else {
                linked.forEachIndexed { index, account ->
                    if (index > 0) HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                account.name,
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                            if (account.note.isNotBlank()) {
                                Text(
                                    account.note,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        Text(
                            Money.display(account.balance, account.currency),
                            style = MiuixTheme.textStyles.title4,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurfaceContainer,
                        )
                    }
                }
            }
        }
    }

    CardSection(title = tr("goal.detail_timeline")) {
        Panel {
            if (goal.createdAt >= KnownCreationTime) {
                TimelineRow(tr("goal.detail_created"), achievedDate(goal.createdAt))
            }
            if (goal.deadline.isNotBlank()) {
                TimelineRow(tr("goal.detail_deadline"), dateLabel(goal.deadline))
            }
            if (goal.archived && goal.archivedAt > 0L) {
                TimelineRow(tr("goal.detail_archived"), achievedDate(goal.archivedAt))
            }
        }
    }

    if (!goal.archived) {
        Button(onClick = onEdit, modifier = Modifier.fillMaxWidth(), colors = primaryButtonColors()) {
            Text(tr("goal.edit_wish"))
        }
    }
}

@Composable
private fun TimelineRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
        )
        Text(
            value,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}