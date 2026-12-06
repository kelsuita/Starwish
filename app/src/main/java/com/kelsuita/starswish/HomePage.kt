package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.EmptyCard
import com.kelsuita.starswish.ui.GoalCard
import com.kelsuita.starswish.ui.LocalQuoteFont
import com.kelsuita.starswish.ui.Overview
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.iconRefresh
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

internal fun LazyListScope.homePageItems(
    goals: List<SavingGoal>,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    rateStatus: String?,
    appearance: Appearance,
    deviceAccountName: String?,
    goalGrid: Boolean,
    quoteShown: Boolean,
    quoteText: String?,
    quoteLoading: Boolean,
    quoteError: Boolean,
    onRefreshQuote: () -> Unit,
    captureStatusShown: Boolean,
    captureStatus: @Composable () -> Unit,
    onRefresh: (() -> Unit)?,
    refreshBusy: Boolean,
    onOpenVault: () -> Unit,
    onOpenSort: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (SavingGoal) -> Unit,
    onDelete: (SavingGoal) -> Unit,
    onSync: (SavingGoal) -> Unit,
    onArchive: (SavingGoal) -> Unit,
) {
    // 珍藏馆 keeps the finished wishes out of the active list (and the banner).
    val activeGoals = goals.filter { !it.archived }
    // A single-weight custom font cannot vary its outline, so the quote gets synthetic bold when
    // the user opts in; the switch is only offered while the chosen scope includes the quote.
    val boldQuote = appearance.boldSingleWeightQuote &&
        (appearance.fontScope == AppFonts.SCOPE_ALL || AppFonts.quoteScoped(appearance.fontScope))
    val goalCard: @Composable (SavingGoal) -> Unit = { goal ->
        GoalCard(goal, accounts, rates = rates,
            onEdit = { onEdit(goal) },
            onDelete = { onDelete(goal) },
            onSync = { onSync(goal) },
            onArchive = { onArchive(goal) },
            collapseActions = appearance.collapseCardActions,
            decimals = appearance.bannerDecimals)
    }
    item {
        Overview(activeGoals, accounts, appearance, deviceAccountName,
            onOpenVault = onOpenVault, rates = rates, rateStatus = rateStatus)
    }
    if (quoteShown) {
        item(key = "home_quote") {
            QuoteCard(quoteText, quoteLoading, quoteError, onRefreshQuote, bold = boldQuote)
        }
    }
    if (captureStatusShown) item { captureStatus() }
    val goalHeader: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            SmallTitle(tr("home.goal_list"), insideMargin = SectionTitlePadding)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onRefresh != null) {
                    // Same action as the accounts page's 重新读取 WebDAV 数据 button.
                    IconButton(onClick = onRefresh, enabled = !refreshBusy) {
                        Icon(iconRefresh, contentDescription = tr("webdav.reread"), modifier = Modifier.size(24.dp))
                    }
                }
                MoreMenu(description = tr("goal.menu"), entries = listOf(DropdownEntry(listOf(
                    DropdownItem(tr("goal.new_goal"), onClick = { onAdd() }),
                    DropdownItem(tr("sort.title"), onClick = onOpenSort),
                ))))
            }
        }
    }
    val goalRow: @Composable (List<SavingGoal>) -> Unit = { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { goal -> Box(Modifier.weight(1f)) { goalCard(goal) } }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (activeGoals.isEmpty()) {
        item {
            CardSection(header = goalHeader) {
                EmptyCard("star", tr("home.first_wish_here"), tr("goal.create_intro"), tr("goal.create_my_goal")) {
                    onAdd()
                }
            }
        }
    } else if (goalGrid) {
        // Wider windows use two card columns; the sort page remains a single
        // column because its drag maths is slot based.
        val rows = activeGoals.chunked(2)
        item(key = "home_goals_header") {
            CardSection(header = goalHeader) { goalRow(rows.first()) }
        }
        items(rows.drop(1), key = { pair -> pair.first().id }) { pair -> goalRow(pair) }
    } else {
        item(key = "home_goals_header") {
            CardSection(header = goalHeader) { goalCard(activeGoals.first()) }
        }
        items(activeGoals.drop(1), key = { it.id }) { goal -> goalCard(goal) }
    }
}

@Composable
internal fun QuoteCard(
    quote: String?,
    loading: Boolean,
    error: Boolean,
    onRefresh: () -> Unit,
    interactive: Boolean = true,
    bold: Boolean = false,
) {
    Card(
        Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = interactive,
        onClick = if (interactive && !loading) onRefresh else null,
    ) {
        Text(
            text = quote ?: tr("settings.quote_loading"),
            modifier = Modifier.fillMaxWidth(),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
            fontFamily = LocalQuoteFont.current,
            fontWeight = if (bold) FontWeight.Bold else null,
            letterSpacing = 0.8.sp,
        )
        if (loading || error) {
            Text(
                text = if (loading) tr("settings.quote_refreshing") else tr("settings.quote_failed"),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                style = MiuixTheme.textStyles.footnote2,
                color = if (loading) MiuixTheme.colorScheme.onSurfaceVariantSummary
                    else MiuixTheme.colorScheme.error,
            )
        }
    }
}
