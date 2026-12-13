package com.kelsuita.starswish

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.ExchangeRates
import com.kelsuita.starswish.data.GoalPlan
import com.kelsuita.starswish.data.GoalPlanCalculator
import com.kelsuita.starswish.data.GoalPlanStatus
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.SavingsStats
import com.kelsuita.starswish.data.StatsPeriod
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.DetailGoalCard
import com.kelsuita.starswish.ui.MetricTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.NoteDialog
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SegmentedPeriodRow
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.TrendChart
import com.kelsuita.starswish.ui.dateLabel
import com.kelsuita.starswish.ui.progressAccent
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import androidx.compose.foundation.layout.padding
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Today's date as observable state: a page left open across midnight must recompute its deadline
 * plan instead of keeping yesterday's remaining days.
 */
@Composable
private fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(today) {
        val now = LocalDateTime.now()
        val toMidnight = Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis()
        delay(toMidnight + 1_000)
        today = LocalDate.now()
    }
    return today
}

/**
 * The full detail page for one wish, structured into four cohesive Miuix cards:
 * 1) Wish summary card (aligned with external GoalCard, plus primary actions),
 * 2) Deadline plan metrics card (2-column tonal tiles),
 * 3) Unified progress trend card, and
 * 4) Linked accounts card.
 *
 * Edit and delete live in the top-bar menu rather than floating inside the summary card.
 */
@Composable
internal fun ColumnScope.GoalDetailPage(
    goal: SavingGoal,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    decimals: Int,
    onUpdateBalance: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onSaveNote: (String) -> Unit,
    onOpenAccount: (String) -> Unit,
) {
    val hasTarget = goal.target > 0L
    val shownSaved = if (goal.archived && hasTarget) goal.target else goal.convertedSaved(accounts, rates)
    val planSaved = shownSaved ?: 0L
    val linked = accounts.filter { it.id in goal.accountIds }
    val today = rememberToday()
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

    // Card 1: Wish summary matching the outer GoalCard with primary actions only.
    var noteDialog by remember { mutableStateOf(false) }
    DetailGoalCard(
        goal = goal,
        accounts = accounts,
        rates = rates,
        decimals = decimals,
        onUpdateBalance = onUpdateBalance,
        onArchive = onArchive,
        onRestore = onRestore,
        onEditNote = { noteDialog = true },
    )
    NoteDialog(
        show = noteDialog,
        title = tr("goal.note_title"),
        placeholder = tr("goal.note_placeholder"),
        initial = goal.note,
        onDismiss = { noteDialog = false },
        onSave = { note ->
            onSaveNote(note)
            noteDialog = false
        },
    )

    // Card 2: Deadline plan metrics (shown for active wishes with a target).
    if (!goal.archived && hasTarget) {
        DetailPlanCard(
            goal = goal,
            shownSaved = shownSaved,
            deadlineDate = deadlineDate,
            plan = plan,
        )
    }

    // Card 3: Unified progress trend (recessed contour tabs + chart inside one card).
    DetailTrendCard(
        goal = goal,
        accounts = accounts,
        rates = rates,
        hasTarget = hasTarget,
        hasLinkedAccounts = linked.isNotEmpty(),
    )

    // Card 4: Linked accounts card; navigable ArrowPreference rows like the statistics account list.
    CardSection(title = tr("goal.linked_accounts")) {
        if (linked.isEmpty()) {
            Panel { Note(tr("goal.no_linked_accounts")) }
        } else {
            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                linked.forEachIndexed { index, account ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MiuixTheme.colorScheme.dividerLine)
                    ArrowPreference(
                        title = account.name,
                        summary = account.note.takeIf { it.isNotBlank() } ?: tr(account.source),
                        onClick = { onOpenAccount(account.id) },
                        endActions = {
                            Text(
                                text = Money.display(account.balance, account.currency),
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailPlanCard(
    goal: SavingGoal,
    shownSaved: Long?,
    deadlineDate: LocalDate?,
    plan: GoalPlan?,
) {
    CardSection(title = tr("goal.detail_plan")) {
        Panel {
            when {
                shownSaved == null -> Note(tr("currency.unavailable"))
                deadlineDate == null || plan == null -> Note(tr("goal.detail_plan_none"))
                else -> {
                    plan.status?.let { status ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("goal.detail_status"),
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                            StatusPill(planStatusLabel(status))
                        }
                    }
                    when {
                        plan.overdueDays > 0L -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MetricTile(
                                    label = tr("goal.detail_overdue_short"),
                                    value = tr("goal.detail_days_value", plan.overdueDays),
                                    modifier = Modifier.weight(1f),
                                    valueColor = MiuixTheme.colorScheme.error,
                                )
                                MetricTile(
                                    label = tr("goal.detail_remaining"),
                                    value = Money.display(plan.remaining, goal.currency),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                text = tr("goal.detail_overdue_body", Money.display(plan.remaining, goal.currency)),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                        plan.remaining == 0L -> {
                            val daysLeft = plan.daysLeft ?: 0L
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MetricTile(
                                    label = tr("goal.detail_days_left"),
                                    value = if (daysLeft <= 0L) tr("goal.detail_due_today")
                                    else tr("goal.detail_days_value", daysLeft),
                                    modifier = Modifier.weight(1f),
                                )
                                MetricTile(
                                    label = tr("goal.detail_progress"),
                                    value = tr("goal.detail_reached"),
                                    modifier = Modifier.weight(1f),
                                    valueColor = progressAccent(),
                                )
                            }
                        }
                        else -> {
                            if (plan.perDay != null || plan.perMonth != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    plan.perDay?.let {
                                        MetricTile(
                                            label = tr("goal.detail_per_day"),
                                            value = Money.display(it, goal.currency),
                                            modifier = Modifier.weight(1f),
                                            valueColor = progressAccent(),
                                        )
                                    }
                                    plan.perMonth?.let {
                                        MetricTile(
                                            label = tr("goal.detail_per_month"),
                                            value = Money.display(it, goal.currency),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                plan.daysLeft?.let { days ->
                                    MetricTile(
                                        label = tr("goal.detail_days_left"),
                                        value = if (days == 0L) tr("goal.detail_due_today")
                                        else tr("goal.detail_days_value", days),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                MetricTile(
                                    label = tr("goal.detail_remaining"),
                                    value = Money.display(plan.remaining, goal.currency),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTrendCard(
    goal: SavingGoal,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    hasTarget: Boolean,
    hasLinkedAccounts: Boolean,
) {
    CardSection(title = tr("goal.detail_trend")) {
        Panel {
            if (!hasTarget || (!hasLinkedAccounts && goal.archivedTrend.isEmpty())) {
                Note(tr("goal.detail_trend_empty"))
            } else {
                var periodIndex by rememberSaveable(goal.id) {
                    mutableIntStateOf(StatsPeriod.MONTH.ordinal)
                }
                val period = StatsPeriod.entries[periodIndex.coerceIn(StatsPeriod.entries.indices)]
                val report = remember(goal, accounts, rates, period) {
                    SavingsStats.goalReport(goal, accounts, rates, period)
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
                        description = tr("goal.detail_trend_description"),
                        currency = goal.currency,
                        height = 148.dp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Crossfade(
                            targetState = dateLabel(report.startAt),
                            animationSpec = tween(260),
                            label = "detail-start-date",
                        ) { startDate ->
                            Text(
                                text = startDate,
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Text(
                            text = dateLabel(report.endAt),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                if (report.rateMissing) Note(tr("stats.rate_missing"))
            }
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
