package com.kelsuita.starswish

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.CNY
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.StatsAccountDelta
import com.kelsuita.starswish.data.StatsBalancePoint
import com.kelsuita.starswish.data.StatsGoalDelta
import com.kelsuita.starswish.data.StatsPeriod
import com.kelsuita.starswish.data.StatsReport
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.TrendChart
import com.kelsuita.starswish.ui.formatBannerPercent
import com.kelsuita.starswish.ui.fullWidthItem
import com.kelsuita.starswish.ui.progressAccent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ChartDateFormatter = DateTimeFormatter.ofPattern("yyyy/M/d")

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
    onOpenGoal: (String) -> Unit,
) {
    fullWidthItem(key = "stats_period") {
        TabRow(
            tabs = StatsPeriodLabels.map { tr(it) },
            selectedTabIndex = periodIndex,
            onTabSelected = onPeriodSelected,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    fullWidthItem(key = "stats_overview") {
        StatsOverview(report)
    }
    fullWidthItem(key = "stats_accounts_title") {
        SmallTitle(tr("stats.accounts"), insideMargin = SectionTitlePadding)
    }
    fullWidthItem(key = "stats_accounts") {
        if (report.accounts.isEmpty()) {
            Panel { Note(tr("stats.no_accounts")) }
        } else {
            StatsAccountCard(report)
        }
    }
    fullWidthItem(key = "stats_goals_title") {
        SmallTitle(tr("stats.goals"), insideMargin = SectionTitlePadding)
    }
    fullWidthItem(key = "stats_goals") {
        if (report.goals.isEmpty()) {
            Panel { Note(tr("stats.no_goals")) }
        } else {
            StatsGoalCard(report, bannerDecimals, onOpenGoal)
        }
    }
}

@Composable
private fun StatsOverview(report: StatsReport) {
    Panel {
        Text(
            tr("stats.total"),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            Money.display(report.currentTotal, CNY),
            style = MiuixTheme.textStyles.title2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ChangeColumn(tr("stats.range_change"), report.rangeChange, Modifier.weight(1f))
            ChangeColumn(tr("stats.month_change"), report.monthChange, Modifier.weight(1f))
        }
        TrendChart(report.points, tr("stats.chart_description"))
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

@Composable
private fun ChangeColumn(label: String, amount: Long, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            signedMoney(amount, CNY),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Medium,
            color = changeColor(amount),
        )
    }
}

@Composable
private fun StatsAccountCard(report: StatsReport) {
    val periodLabel = tr(StatsPeriodLabels[report.period.ordinal])
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
    ) {
        Column {
            report.accounts.forEachIndexed { index, account ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 16.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                }
                AccountRow(account, periodLabel)
            }
        }
    }
}

@Composable
private fun AccountRow(account: StatsAccountDelta, periodLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                account.name,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurfaceContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                periodLabel,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Text(
            signedMoney(account.change, account.currency),
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = changeColor(account.change),
        )
    }
}

@Composable
private fun StatsGoalCard(report: StatsReport, bannerDecimals: Int, onOpenGoal: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
    ) {
        Column {
            report.goals.forEachIndexed { index, goal ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 16.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                }
                GoalRow(goal, bannerDecimals) { onOpenGoal(goal.id) }
            }
        }
    }
}

@Composable
private fun GoalRow(goal: StatsGoalDelta, bannerDecimals: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                goal.title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurfaceContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (goal.savedAfter == null) "—"
                else "${Money.display(goal.savedAfter, goal.currency)} / ${Money.display(goal.target, goal.currency)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                formatBannerPercent(goal.progressAfter.toFloat(), bannerDecimals),
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.Medium,
                color = progressAccent(),
            )
            val delta = goal.savedChange
            Text(
                if (delta == null) "—" else "${signedPercent(goal.progressChange)} · ${signedMoney(delta, goal.currency)}",
                style = MiuixTheme.textStyles.footnote2,
                color = if (delta == null) MiuixTheme.colorScheme.onSurfaceVariantSummary else changeColor(delta),
            )
        }
    }
}

@Composable
private fun changeColor(amount: Long): Color = when {
    amount > 0L -> progressAccent()
    amount < 0L -> MiuixTheme.colorScheme.error
    else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
}

private fun signedMoney(amount: Long, currency: String): String =
    if (amount > 0L) "+" + Money.display(amount, currency) else Money.display(amount, currency)

private fun signedPercent(points: Double): String = when {
    points > 0.0 -> "+" + String.format(java.util.Locale.getDefault(), "%.1f%%", points)
    else -> String.format(java.util.Locale.getDefault(), "%.1f%%", points)
}

private fun dateLabel(at: Long): String =
    ChartDateFormatter.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
