package com.kelsuita.starswish

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.CNY
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.StatsAccountDelta
import com.kelsuita.starswish.data.StatsGoalDelta
import com.kelsuita.starswish.data.StatsReport
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.MetricTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SegmentedPeriodRow
import com.kelsuita.starswish.ui.StandaloneCardItem
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.TagFilterRow
import com.kelsuita.starswish.ui.TrendChart
import com.kelsuita.starswish.ui.dateLabel
import com.kelsuita.starswish.ui.formatBannerPercent
import com.kelsuita.starswish.ui.fullWidthItem
import com.kelsuita.starswish.ui.progressAccent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

internal val StatsPeriodLabels = listOf(
    "stats.week",
    "stats.month",
    "stats.quarter",
    "stats.year",
)

/** All of feature 1 lives on this page; no other screen reads balance history. */
internal fun LazyGridScope.statisticsPageItems(
    report: StatsReport,
    periodIndex: Int,
    onPeriodSelected: (Int) -> Unit,
    bannerDecimals: Int,
    accountTags: List<String>,
    selectedAccountTag: String?,
    onSelectAccountTag: (String?) -> Unit,
    accountsInTag: Set<String>?,
    goalTags: List<String>,
    selectedGoalTag: String?,
    onSelectGoalTag: (String?) -> Unit,
    goalsInTag: Set<String>?,
    onOpenGoal: (String) -> Unit,
    onOpenAccount: (String) -> Unit,
) {
    fullWidthItem(key = "stats_period") {
        SegmentedPeriodRow(
            tabs = StatsPeriodLabels.map { tr(it) },
            selectedIndex = periodIndex,
            onSelect = onPeriodSelected,
        )
    }
    fullWidthItem(key = "stats_overview") {
        StandaloneCardItem { StatsOverview(report) }
    }
    fullWidthItem(key = "stats_accounts") {
        CardSection(title = tr("stats.accounts")) {
            // Each section owns its filter: account tags narrow the account list only, wish tags
            // narrow the wish list only, so the two selections never interfere.
            if (accountTags.isNotEmpty()) {
                TagFilterRow(tags = accountTags, selected = selectedAccountTag, onSelect = onSelectAccountTag,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            val accounts = accountsInTag?.let { ids -> report.accounts.filter { it.id in ids } } ?: report.accounts
            if (accounts.isEmpty()) {
                Panel {
                    Note(if (report.accounts.isEmpty()) tr("stats.no_accounts")
                    else tr("account.tag_filter_empty", selectedAccountTag.orEmpty()))
                }
            } else {
                StatsAccountCard(accounts, onOpenAccount)
            }
        }
    }
    fullWidthItem(key = "stats_goals") {
        CardSection(title = tr("stats.goals")) {
            if (goalTags.isNotEmpty()) {
                TagFilterRow(tags = goalTags, selected = selectedGoalTag, onSelect = onSelectGoalTag,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            val goals = goalsInTag?.let { ids -> report.goals.filter { it.id in ids } } ?: report.goals
            if (goals.isEmpty()) {
                Panel {
                    Note(if (report.goals.isEmpty()) tr("stats.no_goals")
                    else tr("tag.filter_empty", selectedGoalTag.orEmpty()))
                }
            } else {
                StatsGoalCard(goals, bannerDecimals, onOpenGoal)
            }
        }
    }
}

@Composable
private fun StatsOverview(report: StatsReport) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = tr("stats.total"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    // The headline figure rolls over when the period filter changes, so the eye
                    // follows the number instead of seeing it snap to a new value.
                    AnimatedContent(
                        targetState = report.currentTotal,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 }) togetherWith
                                (fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it / 4 }) using null
                        },
                        label = "stats-total",
                    ) { total ->
                        Text(
                            text = Money.display(total, CNY),
                            style = MiuixTheme.textStyles.title1,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onSurfaceContainer,
                        )
                    }
                }
                StatusPill(tr(StatsPeriodLabels[report.period.ordinal]))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = tr("stats.range_change"),
                    value = signedMoney(report.rangeChange, CNY),
                    modifier = Modifier.weight(1f),
                    valueColor = changeColor(report.rangeChange),
                )
                MetricTile(
                    label = tr("stats.month_change"),
                    value = signedMoney(report.monthChange, CNY),
                    modifier = Modifier.weight(1f),
                    valueColor = changeColor(report.monthChange),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TrendChart(
                    points = report.points,
                    description = tr("stats.chart_description"),
                    currency = CNY,
                    height = 156.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Crossfade(
                        targetState = dateLabel(report.startAt),
                        animationSpec = tween(260),
                        label = "stats-start-date",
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

@Composable
private fun StatsAccountCard(accounts: List<StatsAccountDelta>, onOpenAccount: (String) -> Unit) {
    // Tag filtering swaps the whole row set; crossfade the group and animate the card height so
    // rows glide in and out instead of the card jumping to its new size.
    Card(Modifier.fillMaxWidth().animateContentSize(), cornerRadius = AppCardRadius) {
        Crossfade(targetState = accounts, animationSpec = tween(260), label = "stats-account-rows") { rows ->
            Column {
                rows.forEachIndexed { index, account ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MiuixTheme.colorScheme.dividerLine)
                    AccountRow(account) { onOpenAccount(account.id) }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(account: StatsAccountDelta, onClick: () -> Unit) {
    ArrowPreference(
        title = account.name,
        summary = Money.display(account.after, account.currency),
        onClick = onClick,
        endActions = {
            Text(
                text = signedMoney(account.change, account.currency),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = changeColor(account.change),
            )
        },
    )
}

@Composable
private fun StatsGoalCard(goals: List<StatsGoalDelta>, bannerDecimals: Int, onOpenGoal: (String) -> Unit) {
    Card(Modifier.fillMaxWidth().animateContentSize(), cornerRadius = AppCardRadius) {
        Crossfade(targetState = goals, animationSpec = tween(260), label = "stats-goal-rows") { rows ->
            Column {
                rows.forEachIndexed { index, goal ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MiuixTheme.colorScheme.dividerLine)
                    GoalRow(goal, bannerDecimals) { onOpenGoal(goal.id) }
                }
            }
        }
    }
}

@Composable
private fun GoalRow(goal: StatsGoalDelta, bannerDecimals: Int, onClick: () -> Unit) {
    val amountSummary = if (goal.savedAfter == null) {
        tr("currency.unavailable")
    } else {
        "${Money.display(goal.savedAfter, goal.currency)} / ${Money.display(goal.target, goal.currency)}"
    }
    ArrowPreference(
        title = goal.title,
        summary = amountSummary,
        endActions = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = formatBannerPercent(goal.progressAfter.toFloat(), bannerDecimals),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = progressAccent(),
                )
                val delta = goal.savedChange
                Text(
                    text = if (delta == null) "—"
                    else "${signedPercent(goal.progressChange)} · ${signedMoney(delta, goal.currency)}",
                    style = MiuixTheme.textStyles.footnote2,
                    color = if (delta == null) MiuixTheme.colorScheme.onSurfaceVariantSummary
                    else changeColor(delta),
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun changeColor(amount: Long): Color = when {
    amount > 0L -> progressAccent()
    amount < 0L -> MiuixTheme.colorScheme.error
    else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
}

private fun signedMoney(amount: Long, currency: String): String =
    if (amount > 0L) "+" + Money.display(amount, currency) else Money.display(amount, currency)

private fun signedPercent(points: Double): String {
    // Follow the app language, not the device locale, like the other formatted numbers.
    val pack = Languages.current.pack
    val locale = if (pack.isEmpty()) Locale.getDefault() else Locale.forLanguageTag(pack)
    return when {
        points > 0.0 -> "+" + String.format(locale, "%.1f%%", points)
        else -> String.format(locale, "%.1f%%", points)
    }
}
