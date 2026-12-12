package com.kelsuita.starswish

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.kelsuita.starswish.data.GoalPlan
import com.kelsuita.starswish.data.GoalPlanCalculator
import com.kelsuita.starswish.data.GoalPlanStatus
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.SavingsStats
import com.kelsuita.starswish.data.StatsPeriod
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AnimatedPercentText
import com.kelsuita.starswish.ui.AnimatedProgressBar
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.MetricTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SegmentedPeriodRow
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.TrendChart
import com.kelsuita.starswish.ui.achievedDate
import com.kelsuita.starswish.ui.dateLabel
import com.kelsuita.starswish.ui.metricTileBackground
import com.kelsuita.starswish.ui.primaryTextButtonColors
import com.kelsuita.starswish.ui.progressAccent
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDate

/** Creation stamps older than this are the 1970 placeholder written by legacy imports. */
private const val KnownCreationTime = 946_684_800_000L

/**
 * The full detail page for one wish, structured into four cohesive Miuix cards:
 * 1) Hero progress card (deadline/timeline header, balance progress bar, note, primary actions),
 * 2) Deadline plan metrics card (2-column tonal tiles),
 * 3) Unified progress trend card, and
 * 4) Linked accounts card.
 *
 * Edit and delete live in the top-bar menu rather than floating at the bottom of the scroll view.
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

    // Card 1: Hero progress, timeline metadata, memo note, and primary actions.
    DetailHeroCard(
        goal = goal,
        hasTarget = hasTarget,
        shownSaved = shownSaved,
        rawProgress = rawProgress,
        progress = progress,
        completed = completed,
        decimals = decimals,
        deadlineDate = deadlineDate,
        hasLinkedAccounts = linked.isNotEmpty(),
        onUpdateBalance = onUpdateBalance,
        onArchive = onArchive,
        onRestore = onRestore,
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

    // Card 4: Linked accounts card matching the rest of Starwish's BasicComponent rows.
    CardSection(title = tr("goal.linked_accounts")) {
        if (linked.isEmpty()) {
            Panel { Note(tr("goal.no_linked_accounts")) }
        } else {
            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                linked.forEach { account ->
                    BasicComponent(
                        title = account.name,
                        summary = account.note.takeIf { it.isNotBlank() } ?: tr(account.source),
                        startAction = {
                            Box(Modifier.padding(end = 4.dp)) { IconTile("bank") }
                        },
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
private fun DetailHeroCard(
    goal: SavingGoal,
    hasTarget: Boolean,
    shownSaved: Long?,
    rawProgress: Float,
    progress: androidx.compose.runtime.State<Float>,
    completed: Boolean,
    decimals: Int,
    deadlineDate: LocalDate?,
    hasLinkedAccounts: Boolean,
    onUpdateBalance: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    val primaryHeader = when {
        goal.archived && goal.archivedAt > 0L -> tr("goal.achieved_on", achievedDate(goal.archivedAt))
        deadlineDate != null -> tr("goal.deadline_on", dateLabel(deadlineDate))
        else -> tr("goal.detail_no_deadline")
    }
    val secondaryHeader = buildList {
        if (goal.createdAt >= KnownCreationTime) {
            add("${tr("goal.detail_created")} ${achievedDate(goal.createdAt)}")
        }
        if (goal.archived && deadlineDate != null) {
            add("${tr("goal.detail_deadline")} ${dateLabel(deadlineDate)}")
        }
    }.joinToString(" · ").takeIf { it.isNotEmpty() }

    val statusText = when {
        completed || goal.archived -> tr("goal.completed")
        shownSaved == null && hasTarget -> tr("currency.unavailable")
        else -> tr("goal.in_progress")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BasicComponent(
                startAction = { IconTile("star") },
                endActions = { StatusPill(statusText) },
                insideMargin = PaddingValues(0.dp),
            ) {
                Text(
                    text = primaryHeader,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
                if (secondaryHeader != null) {
                    Text(
                        text = secondaryHeader,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (hasTarget) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = shownSaved?.let { Money.display(it, goal.currency) }
                                    ?: tr("currency.unavailable"),
                                style = MiuixTheme.textStyles.title1,
                                fontWeight = FontWeight.Bold,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                            if (shownSaved != null) {
                                Text(
                                    text = " / ${Money.display(goal.target, goal.currency)}",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    modifier = Modifier.alignByBaseline().padding(start = 2.dp),
                                )
                            }
                        }
                        if (shownSaved != null) {
                            AnimatedPercentText(
                                progress = progress,
                                decimals = decimals,
                                completed = false,
                                style = MiuixTheme.textStyles.title3,
                                color = progressAccent(),
                            )
                        }
                    }
                    AnimatedProgressBar(
                        progress = progress,
                        foreground = progressAccent(),
                        background = MiuixTheme.colorScheme.secondaryContainer,
                        height = 6.dp,
                    )
                    Text(
                        text = when {
                            shownSaved == null -> tr("currency.unavailable")
                            completed -> tr("goal.detail_reached")
                            else -> "${tr("goal.detail_remaining")} ${Money.display(goal.target - shownSaved, goal.currency)}"
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (completed) progressAccent() else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                if (shownSaved != null && hasLinkedAccounts) {
                    Text(
                        text = Money.display(shownSaved, goal.currency),
                        style = MiuixTheme.textStyles.title1,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
                Note(tr("goal.detail_no_target"))
            }

            if (goal.note.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .squircleSurface(color = metricTileBackground(), cornerRadius = 12.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = goal.note,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
            }

            when {
                goal.archived -> TextButton(
                    text = tr("vault.remove_title"),
                    onClick = onRestore,
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryTextButtonColors(),
                )
                hasTarget && completed -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (hasLinkedAccounts) {
                        TextButton(
                            text = tr("account.update_balance"),
                            onClick = onUpdateBalance,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        text = tr("goal.bittersweet"),
                        onClick = onArchive,
                        modifier = Modifier.weight(1f),
                        colors = primaryTextButtonColors(),
                    )
                }
                hasLinkedAccounts -> TextButton(
                    text = tr("account.update_balance"),
                    onClick = onUpdateBalance,
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryTextButtonColors(),
                )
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
