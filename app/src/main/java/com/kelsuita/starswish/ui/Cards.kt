package com.kelsuita.starswish.ui

import androidx.compose.ui.platform.LocalUriHandler

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.os.Bundle
import android.provider.Settings
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import com.kelsuita.starswish.data.*
import com.kelsuita.starswish.ui.LocalStockPalette
import com.kelsuita.starswish.ui.isDarkScheme
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.primaryTextButtonColors
import com.kelsuita.starswish.data.fetchHitokoto
import com.kelsuita.starswish.sync.XiaoxingAccessibilityService
import com.kelsuita.starswish.sync.WebDavClient
import com.kelsuita.starswish.sync.WebDavSettings
import com.kelsuita.starswish.sync.SnapshotBalanceReader
import com.kelsuita.starswish.sync.WebDavAccountSelection
import com.kelsuita.starswish.sync.WebDavBalanceChange
import com.kelsuita.starswish.sync.WebDavImportPlan
import com.kelsuita.starswish.sync.WebDavPickerAccount
import com.kelsuita.starswish.sync.XiaoxingBackupDecryptor
import com.kelsuita.starswish.sync.SyncError
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Collator
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import com.kelsuita.starswish.R
import androidx.compose.ui.res.painterResource

// Cards sit 12dp inside the page edge, so a 16dp title inset keeps section headings one grid step
// to their right, like the Miuix settings examples. Shared so every page uses the same gutter.
internal val SectionTitlePadding = PaddingValues(start = 16.dp, top = 8.dp, bottom = 8.dp)

// One squircle radius for every page card. Miuix's Card draws it with squircleSurface (continuous
// curvature), and GlassCard already defaults to 20dp, so opaque and glass surfaces stay aligned.
internal val AppCardRadius = 20.dp

/**
 * Puts a section heading and the card it introduces in the same layout node.
 *
 * SmallTitle already carries an 8dp bottom inset. The page's 12dp item spacing belongs between
 * sections, so allowing it to separate the title from its own card adds up to a 20dp gap and makes
 * the heading float between two groups. Nesting removes that extra 12dp without changing the gap
 * between adjacent sections.
 */
@Composable
internal fun CardSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSection(
        header = { SmallTitle(text = title, insideMargin = SectionTitlePadding) },
        content = content,
    )
}

@Composable
internal fun CardSection(
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        header()
        content()
    }
}

/**
 * A card that lives in its own lazy item, so deleting, archiving or restoring it fades and
 * settles with Miuix's stock `animateItem` motion instead of vanishing in one frame.
 *
 * The card stays inside its own item bounds. The 12dp the title-to-first-card gap needs comes off
 * the section header instead ([tightenSectionGap]): offsetting the card upwards used to draw it
 * above its slot, and the grid clipped that overhang off the card's top whenever an item animated
 * near the viewport edge, which is what the tag filters exposed.
 */
@Composable
internal fun LazyItemScope.SectionCardItem(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().animateItem()) { content() }
}

/**
 * The grid counterpart of [SectionCardItem]. A card in a two-column page still owns its lazy
 * item, so `animateItem` can fade it on delete and slide the cards that move into its place.
 */
@Composable
internal fun LazyGridItemScope.SectionCardItem(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().animateItem()) { content() }
}

/**
 * Shortens a section header's slot by [delta] while its content still draws at full height, so the
 * overflow lands in the grid's spacing gap below instead of on the next card. That keeps the 8dp
 * title-to-card rhythm (12dp spacing - 12dp) without pushing any card outside its item bounds.
 */
internal fun Modifier.tightenSectionGap(delta: Dp = 12.dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - delta.roundToPx()).coerceAtLeast(0)) {
        placeable.placeRelative(0, 0)
    }
}

/**
 * A full-width card that is not tied to a section title, such as the home banner or the
 * Xiaoxing Ledger card. It keeps the page's normal 12dp spacing but still participates in
 * item placement, so a status panel appearing above it does not shove it down in one frame.
 */
@Composable
internal fun LazyItemScope.StandaloneCardItem(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().animateItem()) { content() }
}

/** The grid counterpart of [StandaloneCardItem]; no negative offset is needed here. */
@Composable
internal fun LazyGridItemScope.StandaloneCardItem(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().animateItem()) { content() }
}

/** A section header or other block that must keep the full width in a two-column page. */
internal fun LazyGridScope.fullWidthItem(
    key: Any? = null,
    content: @Composable LazyGridItemScope.() -> Unit,
) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, content = content)
}

/**
 * The read-only card surfaces: the banner, the wish card and the small pieces they are built
 * from (section headings, status pill, icon tile, empty state, help step).
 */

/**
 * Reads the animated progress inside the leaf: the parent hands over the state without reading it,
 * so only this text recomposes while the value counts up.
 */
@Composable fun AnimatedPercentText(progress: State<Float>, decimals: Int, completed: Boolean,
    style: TextStyle, color: Color) {
    Text(if (completed) tr("home.completed") else formatBannerPercent(progress.value, decimals),
        style = style, fontWeight = FontWeight.Bold, color = color)
}

/** Same idea for the bar: only the bar redraws, the surrounding card keeps its composition. */
@Composable fun AnimatedProgressBar(progress: State<Float>, foreground: Color, background: Color,
    modifier: Modifier = Modifier, height: Dp = 8.dp) {
    LinearProgressIndicator(progress = progress.value, height = height, modifier = modifier,
        colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = foreground, backgroundColor = background))
}

@Composable fun Overview(goals: List<SavingGoal>, accounts: List<BankAccount>, appearance: Appearance,
    deviceAccountName: String?, onOpenVault: () -> Unit, rates: ExchangeRates, rateStatus: String?,
    interactive: Boolean = true) {
    // "Add everything up" replaces the featured wish with the merged progress of included wishes.
    // It needs at least one targeted wish, otherwise the empty-state banner stays as it is.
    val includedGoals = remember(goals) { goals.filter { !it.excludeFromTotal && it.target > 0L } }
    val aggregate = appearance.bannerAllGoals && goals.any { it.target > 0L }
    val allExcluded = aggregate && includedGoals.isEmpty()
    val featured = if (aggregate) null
        else goals.firstOrNull { it.id == appearance.featuredGoalId } ?: goals.firstOrNull()
    val aggregated = remember(aggregate, allExcluded, includedGoals, accounts, rates) {
        if (aggregate && !allExcluded) BannerAggregate.convertedResult(includedGoals, accounts, rates) else null
    }
    val saved = when {
        allExcluded -> 0L
        aggregate -> aggregated?.saved
        else -> featured?.let { it.convertedSaved(accounts, rates) }
    }
    val target = when {
        allExcluded -> null
        aggregate -> aggregated?.target
        else -> featured?.target
    }
    val displayCurrency = if (aggregate) CNY else featured?.currency ?: CNY
    val currency = displayCurrency
    val known = saved != null
    val rawProgress = if (saved != null && target != null && target > 0L)
        (saved.toDouble() / target).toFloat().coerceIn(0f, 1f) else 0f
    val completed = !allExcluded && ((target != null && target <= 0L) ||
        (saved != null && target != null && target > 0L && saved >= target))
    // A wish with neither a target nor an account has nothing to say about money. Hide the
    // amount line and its account hint instead of showing 0.00 next to "no linked account".
    val hideFeaturedAmount = allExcluded || (!aggregate && featured?.hidesUnfundedSummary() == true)
    val needsRates = if (aggregate) includedGoals.any { it.currency != CNY } || accounts.any { account ->
        account.currency != CNY && includedGoals.any { account.id in it.accountIds }
    } else featured != null && accounts.any { it.id in featured.accountIds && it.currency != currency }
    // The animation state is only read inside the two leaves that show it, so the banner body
    // (card surface, blur, tilt feedback) does not recompose on every frame of the tween.
    val progress = animateFloatAsState(rawProgress, tween(650), label = "featured-progress")
    // Semantics and the accessibility description carry the settled value, not a moving one.
    val percentText = formatBannerPercent(rawProgress, appearance.bannerDecimals)
    val title = when {
        aggregate -> deviceAccountName ?: tr("home.all_wishes")
        featured != null -> featured.title
        else -> tr("home.empty_create_goal")
    }
    // The caption names what the banner covers, following the normal wish banner's caption + title
    // pair. In aggregate mode the title is the phone account when Android exposes one, so the
    // caption keeps saying "all wishes"; when the title itself has to fall back to "all wishes",
    // the caption names the aggregation instead of repeating the title. A single wish with a
    // deadline shows that day, worded as a deadline, in place of "current wish".
    val label = when {
        !aggregate -> featured?.deadline?.takeIf { it.isNotBlank() }
            ?.let { tr("goal.deadline_on", dateLabel(it)) }
            ?: tr("home.current_wish")
        title == tr("home.all_wishes") -> tr("home.banner_total")
        else -> tr("home.all_wishes")
    }
    val semantics = Modifier.fillMaxWidth()
        .clearAndSetSemantics {
            contentDescription = tr("home.banner_description", title,
                when { completed -> tr("home.completed"); known -> percentText; else -> tr("currency.unavailable") })
            // A long press has no visual affordance, so offer it as an explicit action too.
            if (interactive) {
                customActions = listOf(CustomAccessibilityAction(tr("vault.title")) {
                    onOpenVault()
                    true
                })
            }
        }
    // 浅色横幅 sits on the theme's own surface card, so a wallpaper or fixed accent, Monet and
    // the pure-black scene keep tinting it instead of a hard-coded white.
    LightBanner(semantics, label, title, saved, target, currency, completed, percentText, progress,
        appearance.bannerDecimals, needsRates, rateStatus,
        // A wish with no linked account has nothing to measure; keep the old banner's hint instead
        // of dropping the amount line silently. A wish without a target or account shows neither.
        emptyHint = when {
            allExcluded -> tr("goal.all_excluded_from_total")
            !aggregate && !hideFeaturedAmount && featured != null && featured.accountIds.isEmpty() ->
                if (featured.target > 0L) tr("account.add_before_goal") else tr("goal.no_accounts")
            else -> null
        },
        hideAmount = hideFeaturedAmount,
        if (interactive) onOpenVault else null)
}

/**
 * A neutral surface card so the scene's accent, Monet palette and the
 * pure-black theme tint it themselves. The caption becomes a status pill, the saved amount is the
 * headline, the percentage sits at the right on [progressAccent], and the bar sits directly under
 * the amount line on a secondaryContainer track.
 */
@Composable
private fun LightBanner(
    modifier: Modifier,
    label: String,
    title: String,
    saved: Long?,
    target: Long?,
    currency: String,
    completed: Boolean,
    percentText: String,
    progress: State<Float>,
    decimals: Int,
    needsRates: Boolean,
    rateStatus: String?,
    emptyHint: String?,
    hideAmount: Boolean,
    onOpenVault: (() -> Unit)?,
) {
    val uriHandler = LocalUriHandler.current
    val contentColor = MiuixTheme.colorScheme.onSurfaceContainer
    val secondaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val accentColor = progressAccent()
    val targetAmount = target?.takeIf { it > 0L }
    val known = saved != null
    Card(
        modifier = modifier,
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(),
        pressFeedbackType = PressFeedbackType.Tilt,
        showIndication = false,
        onLongPress = onOpenVault,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The caption pill sits in the card's top-right corner so the wish name takes the
            // first line and the header reads like a title bar. The extra bottom padding keeps the
            // header from crowding the amount line below it.
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
                Text(title, style = MiuixTheme.textStyles.title1, fontWeight = FontWeight.Black,
                    color = contentColor, fontFamily = LocalBannerFont.current,
                    maxLines = 2, modifier = Modifier.weight(1f),
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.width(8.dp))
                StatusPill(label)
            }
            if (emptyHint != null) {
                Text(emptyHint, style = MiuixTheme.textStyles.footnote1, color = secondaryColor, maxLines = 1)
            }
            if (saved != null && !hideAmount) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                        // Both figures sit on one baseline, so the target's digits end exactly on
                        // the saved amount's baseline instead of floating at its top or bottom.
                        Text(Money.display(saved, currency), style = MiuixTheme.textStyles.title2,
                            fontWeight = FontWeight.Bold, color = contentColor, maxLines = 1,
                            modifier = Modifier.alignByBaseline())
                        if (targetAmount != null) {
                            Text(" / ${Money.display(targetAmount, currency)}", style = MiuixTheme.textStyles.footnote1,
                                color = secondaryColor, maxLines = 1,
                                modifier = Modifier.alignByBaseline().padding(start = 2.dp))
                        }
                    }
                    if (targetAmount != null) {
                        AnimatedPercentText(progress, decimals, completed,
                            style = MiuixTheme.textStyles.title3, color = accentColor)
                    }
                }
                if (targetAmount != null) {
                    AnimatedProgressBar(progress, accentColor, MiuixTheme.colorScheme.secondaryContainer,
                        Modifier.semantics { contentDescription = tr("home.progress_percent", percentText) },
                        height = 6.dp)
                }
            }
            if (needsRates && (rateStatus != null || !known)) {
                Text(if (known) rateStatus.orEmpty() else tr("currency.unavailable"),
                    color = secondaryColor, style = MiuixTheme.textStyles.footnote2)
            }
            if (needsRates && rateStatus != null) {
                Text("Rates By Exchange Rate API", color = secondaryColor,
                    style = MiuixTheme.textStyles.footnote2,
                    modifier = Modifier.clickable { uriHandler.openUri("https://www.exchangerate-api.com") })
            }
        }
    }
}

/**
 * Creation stamps older than this are the 1970 placeholder that legacy JSON import synthesised
 * (row index + 1 ms) rather than a real creation time, so the card keeps the undated wording.
 */
private const val KnownCreationTime = 946_684_800_000L

/** No target and no account means there is no balance story to tell on the banner or the card. */
internal fun SavingGoal.hidesUnfundedSummary(): Boolean = target <= 0L && accountIds.isEmpty()

@Composable fun GoalCard(goal: SavingGoal, accounts: List<BankAccount>, onEdit: () -> Unit, onDelete: () -> Unit, onSync: (() -> Unit)?, onArchive: () -> Unit, collapseActions: Boolean, decimals: Int, rates: ExchangeRates = ExchangeRates(), onOpen: (() -> Unit)? = null, editLabel: String = tr("common.edit")) {
    val archived = goal.archived
    GoalCardFrame(
        goal = goal,
        accounts = accounts,
        rates = rates,
        decimals = decimals,
        onOpen = onOpen,
        headerActions = { completed, saved, hideUnfunded ->
            if (goal.excludeFromTotal && !archived) {
                StatusPill(tr("goal.excluded_from_total_badge"))
                if (collapseActions || !hideUnfunded) Spacer(Modifier.width(6.dp))
            }
            if (collapseActions) {
                // Collapsed cards hand the corner to the menu and drop the chip entirely, 已达成
                // included: the vault is what marks a finished wish there.
                // 苦尽甘来 comes first: a finished wish is about to leave this list, so its one
                // meaningful action should not sit under the routine ones.
                val actions = buildList {
                    if (!archived && completed) add(DropdownItem(tr("goal.bittersweet"), onClick = onArchive))
                    if (!archived && !hideUnfunded && onSync != null) add(DropdownItem(tr("account.update_balance"), onClick = onSync,
                        enabled = goal.accountIds.isNotEmpty()))
                    add(DropdownItem(editLabel, onClick = onEdit))
                    add(DropdownItem(tr("common.delete"), onClick = onDelete))
                }
                MoreMenu(
                    description = tr("goal.menu"),
                    entries = listOf(DropdownEntry(actions)),
                )
            } else if (!hideUnfunded) {
                StatusPill(when {
                    completed || archived -> tr("goal.completed")
                    saved == null -> tr("currency.unavailable")
                    else -> tr("goal.in_progress")
                })
            }
        },
        footerActions = { completed, hideUnfunded ->
            if (!collapseActions) {
                // At the target the read shrinks to half a row so 苦尽甘来 can sit beside it; a vault
                // card keeps neither, only the edit / delete pair.
                when {
                    archived -> Unit
                    completed -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!hideUnfunded && onSync != null) {
                            TextButton(text = tr("account.update_balance"), onClick = onSync, modifier = Modifier.weight(1f),
                                colors = primaryTextButtonColors())
                        }
                        TextButton(text = tr("goal.bittersweet"), onClick = onArchive, modifier = Modifier.weight(1f),
                            colors = primaryTextButtonColors())
                    }
                    else -> if (!hideUnfunded && onSync != null) TextButton(text = tr("account.update_balance"), onClick = onSync,
                        modifier = Modifier.fillMaxWidth(), colors = primaryTextButtonColors(),
                        enabled = goal.accountIds.isNotEmpty())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(text = editLabel, onClick = onEdit, modifier = Modifier.weight(1f))
                    TextButton(text = tr("common.delete"), onClick = onDelete, modifier = Modifier.weight(1f))
                }
            }
        },
    )
}

/**
 * Top card on the wish detail page. Shares [GoalCardFrame] directly with [GoalCard] so typography,
 * padding, amount lines, progress bar, and note stay visually identical while keeping edit/delete
 * in the detail page's top-bar menu.
 */
@Composable fun DetailGoalCard(
    goal: SavingGoal,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    decimals: Int,
    onUpdateBalance: (() -> Unit)?,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onEditNote: () -> Unit,
) {
    val archived = goal.archived
    GoalCardFrame(
        goal = goal,
        accounts = accounts,
        rates = rates,
        decimals = decimals,
        onOpen = null,
        headerActions = { completed, saved, hideUnfunded ->
            if (goal.excludeFromTotal && !archived) {
                StatusPill(tr("goal.excluded_from_total_badge"))
                if (!hideUnfunded) Spacer(Modifier.width(6.dp))
            }
            if (!hideUnfunded) {
                StatusPill(when {
                    completed || archived -> tr("goal.completed")
                    saved == null -> tr("currency.unavailable")
                    else -> tr("goal.in_progress")
                })
            }
        },
        footerActions = { completed, hideUnfunded ->
            // The memo is the only field this page edits in place; the rest goes through the
            // wish editor behind the top-bar menu.
            TextButton(
                text = tr("common.edit_note"),
                onClick = onEditNote,
                modifier = Modifier.fillMaxWidth(),
            )
            when {
                archived -> TextButton(
                    text = tr("vault.remove_title"),
                    onClick = onRestore,
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryTextButtonColors(),
                )
                completed -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!hideUnfunded && onUpdateBalance != null) {
                        TextButton(
                            text = tr("account.update_balance"),
                            onClick = onUpdateBalance,
                            modifier = Modifier.weight(1f),
                            colors = primaryTextButtonColors(),
                        )
                    }
                    TextButton(
                        text = tr("goal.bittersweet"),
                        onClick = onArchive,
                        modifier = Modifier.weight(1f),
                        colors = primaryTextButtonColors(),
                    )
                }
                else -> if (!hideUnfunded && onUpdateBalance != null) TextButton(
                    text = tr("account.update_balance"),
                    onClick = onUpdateBalance,
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryTextButtonColors(),
                    enabled = goal.accountIds.isNotEmpty(),
                )
            }
        },
    )
}

@Composable
private fun GoalCardFrame(
    goal: SavingGoal,
    accounts: List<BankAccount>,
    rates: ExchangeRates,
    decimals: Int,
    onOpen: (() -> Unit)?,
    headerActions: @Composable RowScope.(completed: Boolean, saved: Long?, hideUnfunded: Boolean) -> Unit,
    footerActions: @Composable ColumnScope.(completed: Boolean, hideUnfunded: Boolean) -> Unit,
) {
    // Percentage and bar follow the shared progress accent so the banner and the cards agree.
    // On the stock palette in dark mode that tint is primaryContainer rather than the heavier primary.
    val accentColor = progressAccent()
    // A vault card is a finished wish: it always reads as complete, whatever the balances do.
    val archived = goal.archived
    // One saved() call feeds the bar, the percentage and the amount line; progress() would repeat
    // the same sum two more times on every pass.
    val hasTarget = goal.target > 0L
    // With no target and no account the card has nothing to report: no saved amount, no account
    // hint, no update-balance action and no completion chip. A targetless wish that still has an
    // account keeps showing that account's balance.
    val hideUnfunded = goal.hidesUnfundedSummary()
    val saved = remember(goal, accounts, rates) {
        if (archived && hasTarget) goal.target else goal.convertedSaved(accounts, rates)
    }
    val shownProgress = if (archived) 1f
        else if (saved == null || !hasTarget) 0f else (saved.toDouble() / goal.target).toFloat().coerceIn(0f, 1f)
    val completed = !hasTarget || (saved != null && saved >= goal.target)
    // Passed down unread so the count-up only recomposes the bar and the percentage text.
    val progress = animateFloatAsState(shownProgress, tween(650), label = "goal-progress")
    val percentLabel = formatBannerPercent(shownProgress, decimals)
    Panel(topPadding = 12.dp, onClick = onOpen) {
        // The account cards use Miuix's BasicComponent for this row, so the wish card does too:
        // same 56dp row, 8dp icon gap and centred title block as the accounts list.
        BasicComponent(
            startAction = { IconTile("star") },
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    headerActions(completed, saved, hideUnfunded)
                }
            },
            insideMargin = PaddingValues(0.dp),
        ) {
            Text(goal.title, style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            // The line under the name reads the goal's own dates: when it finished for a vault
            // card, its deadline, or when it started counting. A balance goal has no start day
            // to name, so it gets no line; deadlines only ever read as "…截止".
            val subtitle = when {
                archived -> goal.archivedAt.takeIf { it > 0L }
                    ?.let { tr("goal.achieved_on", achievedDate(it)) }
                goal.deadline.isNotBlank() -> tr("goal.deadline_on", dateLabel(goal.deadline))
                goal.mode == GoalMode.BALANCE -> null
                goal.createdAt >= KnownCreationTime -> tr("goal.count_from_creation", dateLabel(goal.createdAt))
                // Very old records synthesised a 1970 stamp instead of a real creation time.
                else -> tr("goal.count_from_creation_unknown")
            }
            if (subtitle != null) {
                Text(subtitle, style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        if (!hideUnfunded) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // A vault card reports the wish itself: the amount reads as its target, so the
                    // 「目标 ¥…」 line underneath would only repeat the same number.
                    Text(saved?.let { Money.display(it, goal.currency) } ?: tr("currency.unavailable"),
                        style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
                    if (!archived) {
                        // Without an account there is no target to compare against, so the line explains
                        // the missing link instead of showing an amount nothing feeds.
                        val detail = when {
                            goal.accountIds.isEmpty() -> tr("goal.no_accounts")
                            hasTarget -> tr("goal.target_amount_line", Money.display(goal.target, goal.currency))
                            else -> null
                        }
                        if (detail != null) {
                            Text(detail, style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                }
                // Same count-up as the banner: the label reads the animation state, so a balance change
                // ticks the percentage and the bar together instead of snapping the number.
                if (saved != null && hasTarget) AnimatedPercentText(progress, decimals, false,
                    style = MiuixTheme.textStyles.title3, color = accentColor)
            }
        }
        // The bar reports its range itself, so the description only has to name the goal and the
        // exact percentage, including the decimals the user picked.
        // Same fill and track as the banner's bar: the stock indicator paints `primary`, which reads
        // as a different, heavier blue than the banner's `primaryContainer` accent once the stock
        // palette goes dark.
        if (saved != null && hasTarget) AnimatedProgressBar(progress, accentColor, MiuixTheme.colorScheme.secondaryContainer,
            Modifier.semantics { contentDescription = tr("home.progress_percent", percentLabel) },
            height = 6.dp)
        // Under the progress bar: the labels belong to the wish's state, not to its title block.
        if (goal.tags.isNotEmpty()) {
            TagLabelsRow(goal.tags, max = 3)
        }
        // The note belongs to the wish, not to its progress: show it on active and vault cards alike,
        // and keep its own line breaks instead of truncating what the user wrote.
        if (goal.note.isNotBlank()) {
            Text(goal.note, style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
        footerActions(completed, hideUnfunded)
    }
}

@Composable fun Panel(
    topPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().animateContentSize(),
        cornerRadius = AppCardRadius,
        // The wish and account cards sit a little tighter at the top; every other side keeps the
        // 16dp Miuix card inset.
        insideMargin = PaddingValues(start = 16.dp, top = topPadding, end = 16.dp, bottom = 16.dp),
        pressFeedbackType = if (onClick != null) PressFeedbackType.Sink else PressFeedbackType.None,
        showIndication = onClick != null,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun metricTileBackground(): Color = when {
    isDarkScheme() -> MiuixTheme.colorScheme.surfaceContainerHighest
    LocalStockPalette.current -> MiuixTheme.colorScheme.surface
    else -> MiuixTheme.colorScheme.surfaceContainerHigh
}

/** Shared tonal tile for nested two-column metrics inside statistics and goal-plan cards. */
@Composable
internal fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MiuixTheme.colorScheme.onSurfaceContainer,
) {
    Column(
        modifier = modifier
            .squircleSurface(color = metricTileBackground(), cornerRadius = 14.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        // Period switches rewrite both tiles at once; crossfade keeps the figures from snapping.
        Crossfade(targetState = value, animationSpec = tween(260), label = "metric-tile-value") { figure ->
            Text(
                text = figure,
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable fun Note(text: String) {
    Text(text, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
}

/**
 * Status chip and icon block colours, following Miuix's colour roles.
 *
 * The stock palette uses [tertiaryContainer] as the spec's light accent wash with
 * [onTertiaryContainer] content (light #EAF2FF on #3482FF, dark #2B3B54 on #4788FF). Fixed accents
 * keep [primaryContainer] / [onPrimaryContainer]. CMF's [primaryContainer] is a saturated mid tone
 * in both schemes instead of a wash, so CMF switches to [secondaryContainer] /
 * [onSecondaryContainer], which stays a tonal chip without competing with the filled primary action.
 */

@Composable fun statusChipBackground(): Color = when {
    LocalCmfPalette.current -> MiuixTheme.colorScheme.secondaryContainer
    LocalStockPalette.current -> MiuixTheme.colorScheme.tertiaryContainer
    else -> MiuixTheme.colorScheme.primaryContainer
}

@Composable fun statusChipContent(): Color = when {
    LocalCmfPalette.current -> MiuixTheme.colorScheme.onSecondaryContainer
    LocalStockPalette.current -> MiuixTheme.colorScheme.onTertiaryContainer
    else -> MiuixTheme.colorScheme.onPrimaryContainer
}

/** Small status pill. Miuix has no chip component, so keep it on the theme container roles. */
@Composable fun StatusPill(text: String) {
    // Connection and period switches rewrite the label; crossfade it and glide the pill width
    // instead of snapping both in one frame.
    Box(Modifier.animateContentSize()
        .squircleSurface(color = statusChipBackground(), cornerRadius = 8.dp)
        .padding(horizontal = 10.dp, vertical = 6.dp)) {
        Crossfade(targetState = text, animationSpec = tween(260), label = "status-pill") { label ->
            Text(label, style = MiuixTheme.textStyles.footnote2,
                color = statusChipContent(), fontWeight = FontWeight.Medium)
        }
    }
}

@Composable fun IconTile(kind: String) {
    Box(Modifier.size(44.dp).squircleSurface(color = statusChipBackground(), cornerRadius = 15.dp),
        contentAlignment = Alignment.Center) {
        Symbol(kind, statusChipContent(), Modifier.size(24.dp))
    }
}

/** The Xiaoxing Ledger card carries Xiaoxing's own leaf instead of a generic link symbol. */
@Composable fun XiaoxingIconTile() {
    Box(Modifier.size(44.dp).squircleSurface(color = statusChipBackground(), cornerRadius = 15.dp),
        contentAlignment = Alignment.Center) {
        // Single-colour glyph tinted with the same content colour as Symbol(). Miuix draws its
        // 24dp icons with a 2dp inset, so the leaf's ink lands on the same 20dp box instead of
        // filling the whole tile like the brand mark did. A square glyph reads heavier than a
        // wide one at equal width, so it is drawn one dp smaller.
        Icon(painterResource(R.drawable.ic_xiaoxing_monochrome), contentDescription = null,
            modifier = Modifier.size(19.dp), tint = statusChipContent())
    }
}

@Composable fun StarroadIconTile() = IconTile("link")

@Composable fun EmptyCard(kind: String, title: String, body: String, action: String, onClick: () -> Unit) {
    Panel {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            IconTile(kind)
            Text(title, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
            Text(body, style = MiuixTheme.textStyles.body2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Button(onClick = onClick, colors = primaryButtonColors()) { Text(action) }
        }
    }
}

@Composable fun HelpStep(number: String, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatusPill(number)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Medium)
            Note(body)
        }
    }
}
