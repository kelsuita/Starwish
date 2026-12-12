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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.ExchangeRates
import com.kelsuita.starswish.data.GoalPlanCalculator
import com.kelsuita.starswish.data.GoalPlanStatus
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.SavingsStats
import com.kelsuita.starswish.data.StatsPeriod
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AnimatedProgressBar
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.TrendChart
import com.kelsuita.starswish.ui.achievedDate
import com.kelsuita.starswish.ui.dateLabel
import com.kelsuita.starswish.ui.formatBannerPercent
import com.kelsuita.starswish.ui.primaryTextButtonColors
import com.kelsuita.starswish.ui.progressAccent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDate

/** Creation stamps older than this are the 1970 placeholder written by legacy imports. */
private const val KnownCreationTime = 946_684_800_000L

/**
 * The full read-only detail page for one wish. It is the landing page of a milestone
 * notification and of the stats list; every edit still goes through the shared editor dialog.
 */
@Composable
internal fun ColumnScope.GoalDetailPage(
    goal: SavingGoal,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    decimals: Int,
    onEdit: () -> Unit,
    onUpdateBalance: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val hasTarget = goal.target > 0L
    val shownSaved = if (goal.archived && hasTarget) goal.target else goal.convertedSaved(accounts, rates)
    val planSaved = shownSaved ?: 0L
    val rawProgress = when {
        goal.archived -> 1f
        !hasTarget || shownSaved == null -> 0f
        else -> (shownSaved.toDouble() / goal.target).toFloat().coerceIn(0f, 1f)
    }
    val progress = animateFloatAsState(rawProgress, tween(650), label = "detail-progress")
    val completed = !hasTarget || (shownSaved != null && shownSaved >= goal.target)
    val linked = accounts.filter { it.id in goal.accountIds }
    val today = LocalDate.now()
    val deadlineDate = remember(goal.deadline) {
        runCatching { LocalDate.parse(goal.deadline) }.getOrNull()
    }
    val plan = remember(goal, planSaved, deadlineDate, today) {
        if (!hasTarget || shownSaved == null) null
        else GoalPlanCalculator.compute(
            target = goal.target,
            saved = planSaved,
            deadline = deadlineDate,
            createdAt = goal.createdAt,
            today = today,
        )
    }

    CardSection(title = tr("goal.detail_overview")) {
        Panel {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        tr("goal.detail_deadline"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        if (deadlineDate != null) dateLabel(deadlineDate) else tr("goal.detail_no_deadline"),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
                StatusPill(tr(if (completed) "goal.completed" else "goal.in_progress"))
            }
            if (goal.archived && goal.archivedAt > 0L) {
                HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tr("goal.detail_archived"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        achievedDate(goal.archivedAt),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
            }
        }
    }

    CardSection(title = tr("goal.detail_progress")) {
        Panel {
            Text(
                tr("goal.detail_amount"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (hasTarget) {
                Text(
                    shownSaved?.let { "${Money.display(it, goal.currency)} / ${Money.display(goal.target, goal.currency)}" }
                        ?: Money.display(goal.target, goal.currency),
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
                AnimatedProgressBar(progress, progressAccent(), MiuixTheme.colorScheme.secondaryContainer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatBannerPercent(rawProgress, decimals),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        when {
                            shownSaved == null -> tr("currency.unavailable")
                            completed -> tr("goal.detail_reached")
                            else -> tr(
                                "goal.detail_remaining",
                            ) + " " + Money.display(goal.target - shownSaved, goal.currency)
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (completed) progressAccent() else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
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

    CardSection(title = tr("goal.detail_plan")) {
        Panel {
            when {
                !hasTarget -> Note(tr("goal.detail_no_target"))
                shownSaved == null -> Note(tr("currency.unavailable"))
                deadlineDate == null -> Note(tr("goal.detail_plan_none"))
                plan == null -> Note(tr("goal.detail_plan_none"))
                else -> {
                    plan.status?.let { status ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr("goal.detail_status"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            StatusPill(planStatusLabel(status))
                        }
                    }
                    if (plan.overdueDays > 0L) {
                        PlanRow(tr("goal.detail_overdue", plan.overdueDays), Money.display(plan.remaining, goal.currency))
                    } else if (plan.daysLeft != null) {
                        PlanRow(
                            tr("goal.detail_days_left"),
                            if (plan.daysLeft == 0L) tr("goal.detail_due_today")
                            else tr("goal.detail_days_value", plan.daysLeft),
                        )
                    }
                    plan.perDay?.let { PlanRow(tr("goal.detail_per_day"), Money.display(it, goal.currency)) }
                    plan.perMonth?.let { PlanRow(tr("goal.detail_per_month"), Money.display(it, goal.currency)) }
                    if (plan.remaining > 0L) {
                        PlanRow(tr("goal.detail_remaining"), Money.display(plan.remaining, goal.currency))
                    }
                    if (plan.overdueDays > 0L) {
                        Text(
                            tr("goal.detail_overdue_body", Money.display(plan.remaining, goal.currency)),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

    CardSection(title = tr("goal.detail_trend")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var periodIndex by rememberSaveable(goal.id) {
                mutableIntStateOf(StatsPeriod.MONTH.ordinal)
            }
            TabRow(
                tabs = StatsPeriodLabels.map { tr(it) },
                selectedTabIndex = periodIndex,
                onTabSelected = { periodIndex = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Panel {
                if (!hasTarget || linked.isEmpty()) {
                    Note(tr("goal.detail_trend_empty"))
                } else {
                    val period = StatsPeriod.entries[periodIndex.coerceIn(StatsPeriod.entries.indices)]
                    val report = remember(goal, accounts, rates, period) {
                        SavingsStats.goalReport(goal, accounts, rates, period)
                    }
                    TrendChart(
                        points = report.points,
                        description = tr("goal.detail_trend_description"),
                        height = 140.dp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            dateLabel(report.startAt),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            dateLabel(report.endAt),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (report.rateMissing) Note(tr("stats.rate_missing"))
                }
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

    if (goal.archived) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(
                text = tr("vault.remove_title"),
                onClick = onRestore,
                modifier = Modifier.weight(1f),
                colors = primaryTextButtonColors(),
            )
            TextButton(
                text = tr("common.delete"),
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        if (hasTarget) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = tr("account.update_balance"),
                    onClick = onUpdateBalance,
                    modifier = Modifier.weight(1f),
                    colors = primaryTextButtonColors(),
                    enabled = linked.isNotEmpty(),
                )
                if (completed) {
                    TextButton(
                        text = tr("goal.bittersweet"),
                        onClick = onArchive,
                        modifier = Modifier.weight(1f),
                        colors = primaryTextButtonColors(),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(
                text = tr("common.edit"),
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = tr("common.delete"),
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun planStatusLabel(status: GoalPlanStatus): String = tr(
    when (status) {
        GoalPlanStatus.AHEAD -> "goal.detail_plan_ahead"
        GoalPlanStatus.ON_TRACK -> "goal.detail_plan_on_track"
        GoalPlanStatus.BEHIND -> "goal.detail_plan_behind"
        GoalPlanStatus.OVERDUE -> "goal.detail_overdue_short"
        GoalPlanStatus.ACHIEVED -> "goal.detail_plan_achieved"
    },
)

@Composable
private fun PlanRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
        )
        Text(
            value,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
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