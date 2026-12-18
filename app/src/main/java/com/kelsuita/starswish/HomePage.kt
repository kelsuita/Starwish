package com.kelsuita.starswish

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.EmptyCard
import com.kelsuita.starswish.ui.GoalCard
import com.kelsuita.starswish.ui.LocalQuoteFont
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Overview
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionCardItem
import com.kelsuita.starswish.ui.tightenSectionGap
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.StandaloneCardItem
import com.kelsuita.starswish.ui.TagFilterRow
import com.kelsuita.starswish.ui.fullWidthItem
import com.kelsuita.starswish.ui.iconRefresh
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

internal fun LazyGridScope.homePageItems(
    goals: List<SavingGoal>,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    rateStatus: String?,
    appearance: Appearance,
    deviceAccountName: String?,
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
    onQuoteLongClick: ((SentenceQuote) -> Unit)?,
    captureStatusShown: Boolean,
    captureStatus: @Composable () -> Unit,
    onRefresh: (() -> Unit)?,
    refreshBusy: Boolean,
    onOpenVault: () -> Unit,
    onOpenSort: () -> Unit,
    onAdd: () -> Unit,
    allTags: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    onOpenGoal: (SavingGoal) -> Unit,
    onEdit: (SavingGoal) -> Unit,
    onDelete: (SavingGoal) -> Unit,
    onSync: ((SavingGoal) -> Unit)?,
    onArchive: (SavingGoal) -> Unit,
) {
    // 珍藏馆 keeps the finished wishes out of the active list (and the banner).
    val activeGoals = goals.filter { !it.archived }
    // The tag filter narrows the list only: the banner and the statistics keep reading every wish,
    // otherwise a filter would silently change the totals shown above it.
    val shownGoals = activeGoals.filter { GoalTags.matches(it, selectedTag) }
    // The sentence style card owns the bold toggle; the same value drives the home and settings cards.
    val boldQuote = appearance.boldQuote
    val goalCard: @Composable (SavingGoal) -> Unit = { goal ->
        GoalCard(goal, accounts, rates = rates,
            onOpen = { onOpenGoal(goal) },
            onEdit = { onEdit(goal) },
            onDelete = { onDelete(goal) },
            onSync = onSync?.let { sync -> { sync(goal) } },
            onArchive = { onArchive(goal) },
            collapseActions = appearance.collapseCardActions,
            decimals = appearance.bannerDecimals)
    }
    fullWidthItem(key = "home_overview") {
        StandaloneCardItem {
            Overview(activeGoals, accounts, appearance, deviceAccountName,
                onOpenVault = onOpenVault, rates = rates, rateStatus = rateStatus)
        }
    }
    if (quoteShown) {
        // fullWidthItem carries no item animation of its own; the wrapper fades the card in and
        // out and lets the list below settle, the same motion the wish cards use.
        fullWidthItem(key = "home_quote") {
            StandaloneCardItem {
                QuoteCard(quoteText, quoteLoading, quoteError, onRefreshQuote, interactive = quoteTapToRefresh,
                    bold = boldQuote, style = quoteStyle, author = quoteAuthor, source = quoteSource,
                    translation = quoteTranslation, blurEnabled = appearance.blurEnabled,
                    onLongClick = if (quoteText != null && !quoteLoading && !quoteError && onQuoteLongClick != null) {
                        { onQuoteLongClick(SentenceQuote(quoteText, quoteAuthor, quoteSource, quoteTranslation)) }
                    } else null)
            }
        }
    }
    if (captureStatusShown) {
        fullWidthItem(key = "home_capture_status") {
            StandaloneCardItem { captureStatus() }
        }
    }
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
                MoreMenu(description = tr("goal.menu"), entries = buildList {
                    add(DropdownEntry(listOf(
                        DropdownItem(tr("goal.new_goal"), onClick = { onAdd() }),
                        DropdownItem(tr("sort.title"), onClick = onOpenSort),
                    )))
                    // The same filter as the chip row, for a list scrolled far enough that the
                    // chips are off screen; "all" is always first so the menu can clear it too.
                    if (allTags.isNotEmpty()) {
                        add(DropdownEntry(
                            listOf(DropdownItem(tr("tag.filter_all"), selected = selectedTag == null,
                                onClick = { onSelectTag(null) })) +
                                allTags.map { tag ->
                                    DropdownItem(tag, selected = tag == selectedTag, onClick = { onSelectTag(tag) })
                                }
                        ))
                    }
                })
            }
        }
    }
    fullWidthItem(key = "home_goals_header") {
        // The chips belong to the header. As an item of their own, the grid's 12dp gap stacked on
        // top of the title's own 8dp bottom inset and read as a hole above the filter row.
        Column(Modifier.tightenSectionGap()) {
            goalHeader()
            // TagFilterRow draws nothing for an empty list; hold the last chips so the exit
            // shrinks the real row instead of collapsing in one frame.
            var lastFilterTags by remember { mutableStateOf(allTags) }
            if (allTags.isNotEmpty()) lastFilterTags = allTags
            AnimatedVisibility(
                visible = allTags.isNotEmpty(),
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                // 8dp bottom inset so the net chip-to-card gap matches the title-to-card rhythm:
                // 12dp grid spacing − 12dp tightenSectionGap + 8dp = 8dp.
                TagFilterRow(
                    tags = lastFilterTags, selected = selectedTag, onSelect = onSelectTag,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
    if (activeGoals.isEmpty()) {
        fullWidthItem(key = "home_goals_empty") {
            SectionCardItem {
                EmptyCard("star", tr("home.first_wish_here"), tr("goal.create_intro"), tr("goal.create_my_goal")) {
                    onAdd()
                }
            }
        }
    } else if (shownGoals.isEmpty()) {
        // A filter that matches nothing must not look like an empty app: keep the filter row on
        // screen and explain how to get back to every wish.
        fullWidthItem(key = "home_goals_filtered_empty") {
            SectionCardItem {
                Panel { Note(tr("tag.filter_empty", selectedTag.orEmpty())) }
            }
        }
    } else {
        // Each card owns its lazy item in both single- and two-column layouts, so
        // animateItem can target the deleted card in a grid too.
        items(shownGoals, key = { it.id }) { goal -> SectionCardItem { goalCard(goal) } }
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
    onLongClick: (() -> Unit)? = null,
    blurEnabled: Boolean = true,
    menu: (@Composable () -> Unit)? = null,
) {
    val bodyStyle = MiuixTheme.textStyles.body2.copy(
        fontSize = style.fontSizeSp.sp,
        letterSpacing = style.letterSpacingSp.sp,
        lineHeight = (style.fontSizeSp * style.lineHeightScale).sp,
    )
    val quoteKey = listOf(quote, author, source, translation)
    // The blur covers the whole card interior (padding included) instead of just the text box,
    // so a refresh never shows a hard blur boundary around the glyphs. With blur turned off the
    // crossfade alone carries the change as a plain opacity transition.
    val quoteBlur = remember { Animatable(0f) }
    var lastQuoteKey by remember { mutableStateOf(quoteKey) }
    LaunchedEffect(quoteKey) {
        if (lastQuoteKey == quoteKey) return@LaunchedEffect
        lastQuoteKey = quoteKey
        if (blurEnabled) {
            quoteBlur.snapTo(16f)
            quoteBlur.animateTo(0f, tween(260))
        } else {
            quoteBlur.snapTo(0f)
        }
    }
    val showingStatus = loading || error
    Card(
        Modifier.fillMaxWidth().animateContentSize(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = interactive || onLongClick != null,
        onClick = if (interactive && !loading) onRefresh else null,
        onLongPress = if (quote != null) onLongClick else null,
    ) {
        // The zero Card margin lets this container span the entire card interior, including the
        // 16dp/14dp content padding, so the blur edge is the card edge rather than the text width.
        Box(
            Modifier
                .fillMaxWidth()
                .then(
                    if (blurEnabled && quoteBlur.value > 0.05f) Modifier.blur(quoteBlur.value.dp)
                    else Modifier,
                ),
        ) {
            Column(Modifier.fillMaxWidth()) {
                val quoteText: @Composable (Modifier) -> Unit = { modifier ->
                    AnimatedContent(
                        targetState = quoteKey,
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) using null },
                        modifier = modifier,
                        label = "quote-refresh",
                    ) { state ->
                        val (stateQuote, stateAuthor, stateSource, stateTranslation) = state
                        val translationLine = stateTranslation?.trim()
                            ?.takeIf { it.isNotEmpty() && it != stateQuote?.trim() }
                        val composed = when {
                            stateQuote == null -> null
                            translationLine == null -> stateQuote
                            else -> stateQuote.trimEnd() + "\n" + translationLine
                        }
                        val bodyText = if (style.indentFirstLine && composed != null) {
                            indentedQuote(composed)
                        } else AnnotatedString(composed ?: tr("settings.quote_loading"))
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                text = bodyText,
                                style = bodyStyle,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                                fontFamily = LocalQuoteFont.current,
                                fontWeight = if (bold) FontWeight.Bold else null,
                            )
                            val attribution = quoteAttribution(
                                author = stateAuthor,
                                source = stateSource,
                                showAuthor = style.showAuthor,
                                showSource = style.showSource,
                                chinese = Languages.current.isChinese,
                            )
                            if (stateQuote != null && attribution != null) {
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
                        }
                    }
                }
                if (menu == null) {
                    quoteText(
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 14.dp,
                                bottom = if (showingStatus) 0.dp else 14.dp,
                            ),
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        quoteText(
                            Modifier
                                .weight(1f)
                                .padding(
                                    start = 16.dp,
                                    top = 14.dp,
                                    bottom = if (showingStatus) 0.dp else 14.dp,
                                ),
                        )
                        Box(Modifier.padding(start = 4.dp, top = 14.dp, end = 16.dp)) { menu() }
                    }
                }
                // The exit keeps recomposing after loading clears; hold the last status so a successful
                // refresh fades out 刷新中 instead of flashing the red failure line on the way out.
                var lastStatusLoading by remember { mutableStateOf(true) }
                if (showingStatus) lastStatusLoading = loading
                AnimatedVisibility(
                    visible = showingStatus,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                ) {
                    Text(
                        text = if (lastStatusLoading) tr("settings.quote_refreshing") else tr("settings.quote_failed"),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
                        style = MiuixTheme.textStyles.footnote2,
                        color = if (lastStatusLoading) MiuixTheme.colorScheme.onSurfaceVariantSummary
                        else MiuixTheme.colorScheme.error,
                    )
                }
            }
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
