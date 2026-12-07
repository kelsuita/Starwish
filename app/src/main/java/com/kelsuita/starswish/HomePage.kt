package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
    quoteStyle: QuoteStyle,
    quoteTapToRefresh: Boolean,
    quoteAuthor: String?,
    quoteSource: String?,
    quoteTranslation: String?,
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
    // The sentence style card owns the bold toggle; the same value drives the home and settings cards.
    val boldQuote = appearance.boldQuote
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
            QuoteCard(quoteText, quoteLoading, quoteError, onRefreshQuote, interactive = quoteTapToRefresh,
                bold = boldQuote, style = quoteStyle, author = quoteAuthor, source = quoteSource,
                translation = quoteTranslation)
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
    style: QuoteStyle = QuoteStyle(),
    author: String? = null,
    source: String? = null,
    translation: String? = null,
) {
    val shown = quote ?: tr("settings.quote_loading")
    val translationLine = translation?.trim()?.takeIf { it.isNotEmpty() && it != quote?.trim() }
    val composed = when {
        quote == null -> null
        translationLine == null -> quote
        else -> quote.trimEnd() + "\n" + translationLine
    }
    val bodyText = if (style.indentFirstLine && composed != null) {
        indentedQuote(composed)
    } else AnnotatedString(composed ?: shown)
    val bodyStyle = MiuixTheme.textStyles.body2.copy(
        fontSize = style.fontSizeSp.sp,
        letterSpacing = style.letterSpacingSp.sp,
        lineHeight = (style.fontSizeSp * style.lineHeightScale).sp,
    )
    Card(
        Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = interactive,
        onClick = if (interactive && !loading) onRefresh else null,
    ) {
        Text(
            text = bodyText,
            modifier = Modifier.fillMaxWidth(),
            style = bodyStyle,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
            fontFamily = LocalQuoteFont.current,
            fontWeight = if (bold) FontWeight.Bold else null,
        )
        val attribution = quoteAttribution(
            author = author,
            source = source,
            showAuthor = style.showAuthor,
            showSource = style.showSource,
            chinese = Languages.current.isChinese,
        )
        if (quote != null && attribution != null) {
            Text(
                text = attribution,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                style = bodyStyle.copy(
                    fontSize = style.attributionFontSizeSp.sp,
                    letterSpacing = 0.4.sp,
                    fontStyle = if (style.italicAttribution) FontStyle.Italic else FontStyle.Normal,
                ),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontFamily = LocalQuoteFont.current,
                textAlign = TextAlign.End,
            )
        }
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

/**
 * Indents the first line of every paragraph. The iciba daily sentence is two paragraphs (English
 * and Chinese), so both lines need the same first-line indent.
 */
private fun indentedQuote(text: String): AnnotatedString {
    val ranges = mutableListOf<AnnotatedString.Range<ParagraphStyle>>()
    var start = 0
    for (index in text.indices) {
        if (text[index] == '\n') {
            if (index > start) {
                ranges += AnnotatedString.Range(
                    ParagraphStyle(textIndent = TextIndent(firstLine = 2.em)),
                    start,
                    index,
                )
            }
            start = index + 1
        }
    }
    if (start < text.length) {
        ranges += AnnotatedString.Range(
            ParagraphStyle(textIndent = TextIndent(firstLine = 2.em)),
            start,
            text.length,
        )
    }
    return AnnotatedString(text, paragraphStyles = ranges)
}

internal fun quoteAttribution(
    author: String?,
    source: String?,
    showAuthor: Boolean,
    showSource: Boolean,
    chinese: Boolean,
): String? {
    val who = author?.trim()?.takeIf { it.isNotEmpty() }?.takeIf { showAuthor }
    val from = source?.trim()?.takeIf { it.isNotEmpty() }?.takeIf { showSource }
    if (who == null && from == null) return null
    return buildString {
        append("\u2014\u2014")
        if (who != null) append(' ').append(who)
        if (from != null) {
            if (who == null) append(' ')
            if (chinese) {
                if (from.startsWith('\u300a') && from.endsWith('\u300b')) {
                    append(from)
                } else {
                    append('\u300a').append(from).append('\u300b')
                }
            } else {
                if (who != null) append(", ")
                append(from)
            }
        }
    }
}
