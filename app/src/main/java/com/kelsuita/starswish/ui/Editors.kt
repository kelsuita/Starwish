package com.kelsuita.starswish.ui

import androidx.compose.foundation.text.input.InputTransformation
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.runtime.key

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.squircle.squircleBackground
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
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

/** The two editor sheets, the wish form and the account form. */

@Composable fun GoalEditor(
    show: Boolean,
    existing: SavingGoal?,
    accounts: List<BankAccount>,
    allTags: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onSave: (SavingGoal) -> Unit,
    onAddAccount: () -> Unit,
) {
    val titleState = key(existing?.id) { rememberTextFieldState(existing?.title.orEmpty()) }
    val amountState = key(existing?.id) {
        rememberTextFieldState(existing?.takeIf { it.target > 0L }?.let { Money.input(it.target, it.currency) }.orEmpty())
    }
    var currency by rememberSaveable(existing?.id) { mutableStateOf(existing?.currency ?: CNY) }
    val dateState = key(existing?.id) { rememberTextFieldState(existing?.deadline.orEmpty()) }
    val noteState = key(existing?.id) { rememberTextFieldState(existing?.note.orEmpty()) }
    var selected by rememberSaveable(existing?.id) { mutableStateOf(existing?.accountIds?.toList() ?: emptyList<String>()) }
    var growth by rememberSaveable(existing?.id) { mutableStateOf(existing?.mode == GoalMode.GROWTH) }
    var excludeFromTotal by rememberSaveable(existing?.id) { mutableStateOf(existing?.excludeFromTotal ?: false) }
    // Tags are edited as a local list and only reach storage with the rest of the form.
    var tags by rememberSaveable(existing?.id) { mutableStateOf(existing?.tags.orEmpty()) }
    val tagState = key(existing?.id) { rememberTextFieldState("") }
    var titleError by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf("") }
    var dateError by remember { mutableStateOf("") }
    AppDialog(
        show = show,
        title = if (existing == null) tr("goal.new_wish") else tr("goal.edit_wish"),
        onDismiss = onDismiss,
        onDismissFinished = onDismissFinished,
        contentSpacing = 12.dp,
        actionSpacing = 24.dp,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                DialogAction(text = if (existing == null) tr("goal.start_wish") else tr("common.save_changes"), onClick = {
                    val title = titleState.text.toString()
                    val amount = amountState.text.toString()
                    val date = dateState.text.toString()
                    val target = if (amount.isBlank()) 0L else Money.parse(amount, currency)
                    val parsedDate = if (date.isBlank()) null else runCatching { LocalDate.parse(date) }.getOrNull()
                    titleError = if (title.isBlank()) tr("goal.name_empty_error") else ""
                    amountError = if (amount.isNotBlank() && (target == null || target < 0))
                        tr("goal.error_invalid_amount") else ""
                    dateError = when {
                        date.isNotBlank() && (parsedDate == null || parsedDate.toString() != date) ->
                            tr("goal.error_date_format")
                        parsedDate != null && parsedDate < LocalDate.now() && date != existing?.deadline ->
                            tr("goal.error_past_date")
                        else -> ""
                    }
                    if (titleError.isEmpty() && amountError.isEmpty() &&
                        dateError.isEmpty() && target != null) {
                        val mode = if (growth) GoalMode.GROWTH else GoalMode.BALANCE
                        // "Start from now" snapshots each account on its own, so adding an account to an
                        // existing wish starts that account at today's balance without resetting the
                        // progress already accumulated on the accounts that were there before.
                        val now = System.currentTimeMillis()
                        val previousLinks = existing?.links?.associateBy { it.accountId }.orEmpty()
                        val keepLinks = existing != null && existing.mode == GoalMode.GROWTH
                        // A wish can still carry account ids that no longer exist (imported or
                        // legacy data). Drop them instead of failing the whole save.
                        val existingIds = accounts.map { it.id }.toSet()
                        val linked = selected.filter { it in existingIds }
                        val links = if (!growth) emptyList() else linked.mapNotNull { id ->
                            previousLinks[id]?.takeIf { keepLinks }
                                ?: accounts.firstOrNull { it.id == id }?.let { account ->
                                    GoalAccountLink(id, GoalMode.GROWTH, account.balance, now)
                                }
                        }
                        onSave(SavingGoal(existing?.id ?: UUID.randomUUID().toString(), title.trim(), target,
                            linked.toSet(), mode, if (growth) links.sumOf { it.baseline } else 0, date,
                            existing?.colorIndex ?: 0, links = links, archived = existing?.archived ?: false,
                            archivedAt = existing?.archivedAt ?: 0L,
                            deletedLinkedAccounts = existing?.deletedLinkedAccounts.orEmpty(), currency = currency,
                            note = noteState.text.toString().trim(), archivedTrend = existing?.archivedTrend.orEmpty(),
                            tags = tags, excludeFromTotal = excludeFromTotal))
                    }
                }, modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary)
            }
        },
    ) {
        GlassTextField(state = titleState, inputTransformation = InputTransformation.maxLengthTrim(40).then { titleError = "" },
            label = tr("goal.name_placeholder"), lineLimits = TextFieldLineLimits.SingleLine,
            colors = dialogFieldColors(titleError.isNotEmpty()))
        FieldError(titleError)
        CurrencyPreference(currency, tr("currency.goal")) {
            if (currency != it) {
                currency = it
                // Keep the typed number: switching the unit must not silently discard the
                // amount. Saving re-validates the decimals against the new currency.
                amountError = ""
            }
        }
        GlassTextField(state = amountState, inputTransformation = InputTransformation.maxLengthTrim(18).then { amountError = "" },
            label = tr("goal.target_amount"), lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = dialogFieldColors(amountError.isNotEmpty()))
        FieldError(amountError)
        GlassTextField(state = dateState, inputTransformation = InputTransformation.maxLengthTrim(10).then { dateError = "" },
            label = tr("goal.deadline_placeholder"), lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            colors = dialogFieldColors(dateError.isNotEmpty()))
        FieldError(dateError)
        GlassTextField(state = noteState, inputTransformation = InputTransformation.maxLengthTrim(500),
            label = tr("goal.note_placeholder"),
            lineLimits = TextFieldLineLimits.MultiLine())
        TagSection(
            tags = tags,
            allTags = allTags,
            tagState = tagState,
            onChange = { tags = it },
        )
        CardSection(title = tr("goal.linked_accounts")) {
            if (accounts.isEmpty()) {
                Note(tr("goal.no_accounts"))
                Button(onClick = onAddAccount, modifier = Modifier.fillMaxWidth()) { Text(tr("account.add_savings")) }
            } else {
                GlassCard(Modifier.fillMaxWidth()) {
                    accounts.forEach { account ->
                        CheckboxPreference(
                            title = account.name,
                            summary = Money.display(account.balance, account.currency),
                            checked = account.id in selected,
                            onCheckedChange = { isChecked ->
                                selected = if (isChecked) selected + account.id else selected - account.id
                            },
                        )
                    }
                }
            }
        }
        CardSection(title = tr("goal.calculation_mode")) {
            GlassCard(Modifier.fillMaxWidth()) {
                RadioButtonPreference(
                    title = tr("goal.current_balance"),
                    summary = tr("goal.mode_balance_summary"),
                    selected = !growth,
                    onClick = { growth = false },
                )
                RadioButtonPreference(
                    title = tr("goal.start_now"),
                    summary = tr("goal.mode_growth_summary"),
                    selected = growth,
                    onClick = { growth = true },
                )
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            SwitchPreference(
                title = tr("goal.exclude_from_total"),
                summary = tr("goal.exclude_from_total_summary"),
                checked = excludeFromTotal,
                onCheckedChange = { excludeFromTotal = it },
            )
        }
    }
}

/**
 * The tag editor shared by the wish and account forms. Tags are normalized on every change, so the
 * chips show exactly what will be stored: trimmed, de-duplicated and capped. Each form passes its
 * own pool's tags as [allTags], keeping wish and account suggestions independent.
 */
@Composable
private fun TagSection(
    tags: List<String>,
    allTags: List<String>,
    tagState: androidx.compose.foundation.text.input.TextFieldState,
    onChange: (List<String>) -> Unit,
) {
    fun add(raw: String) {
        val next = GoalTags.normalize(tags + raw)
        if (next != tags) onChange(next)
        tagState.edit { replace(0, length, "") }
    }

    val suggestions = allTags.filter { candidate -> tags.none { it.equals(candidate, ignoreCase = true) } }
    CardSection(title = tr("tag.tags")) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (tags.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tags.forEach { tag -> EditableTagChip(tag) { onChange(tags - tag) } }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassTextField(
                        state = tagState,
                        modifier = Modifier.weight(1f),
                        inputTransformation = InputTransformation.maxLengthTrim(GoalTags.MAX_LENGTH),
                        label = tr("tag.placeholder"),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done,
                        ),
                        // Done must add the tag just like the 添加 button; the keyboard stays
                        // open so several tags can be entered in a row. A blank field or a full
                        // tag list falls back to the default Done behaviour (hiding the IME).
                        onKeyboardAction = { performDefaultAction ->
                            if (tags.size < GoalTags.MAX_COUNT && tagState.text.isNotBlank()) {
                                add(tagState.text.toString())
                            } else {
                                performDefaultAction()
                            }
                        },
                    )
                    TextButton(
                        text = tr("common.add"),
                        onClick = { add(tagState.text.toString()) },
                        enabled = tags.size < GoalTags.MAX_COUNT && tagState.text.isNotBlank(),
                    )
                }
                if (suggestions.isNotEmpty() && tags.size < GoalTags.MAX_COUNT) {
                    Text(
                        text = tr("tag.suggestions"),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.forEach { tag ->
                            TagChip(text = tag, selected = false) { add(tag) }
                        }
                    }
                }
                if (tags.size >= GoalTags.MAX_COUNT) {
                    Text(
                        text = tr("tag.limit", GoalTags.MAX_COUNT),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable fun AccountEditor(
    show: Boolean,
    existing: BankAccount?,
    goals: List<SavingGoal>,
    allTags: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onSave: (BankAccount, List<SavingGoal>, Boolean) -> Unit,
) {
    val nameState = key(existing?.id) { rememberTextFieldState(existing?.name.orEmpty()) }
    val balanceState = key(existing?.id) { rememberTextFieldState(existing?.let { Money.input(it.balance, it.currency) }.orEmpty()) }
    val noteState = key(existing?.id) { rememberTextFieldState(existing?.note.orEmpty()) }
    // Tags are edited as a local list and only reach storage with the rest of the form.
    var tags by rememberSaveable(existing?.id) { mutableStateOf(existing?.tags.orEmpty()) }
    val tagState = key(existing?.id) { rememberTextFieldState("") }
    var currency by rememberSaveable(existing?.id) { mutableStateOf(existing?.currency ?: CNY) }
    var nameError by remember { mutableStateOf("") }
    var balanceError by remember { mutableStateOf("") }
    // Which wishes this account takes part in, kept as a draft until 保存 is pressed.
    // rememberSaveable keeps the ticks through rotation like the other draft fields.
    var linkedGoalIds by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { account ->
            goals.filter { account.id in it.accountIds }.map { it.id }.toSet()
        } ?: emptySet())
    }
    AppDialog(
        show = show,
        title = if (existing == null) tr("account.add_savings") else tr("account.edit"),
        onDismiss = onDismiss,
        onDismissFinished = onDismissFinished,
        contentSpacing = 12.dp,
        actionSpacing = 24.dp,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                DialogAction(text = tr("account.save"), onClick = {
                    val name = nameState.text.toString()
                    val balance = balanceState.text.toString()
                    // An empty balance means zero: an account can be created before its first
                    // reading, and clearing the field should not block saving.
                    val cents = if (balance.isBlank()) 0L else Money.parse(balance, currency)
                    nameError = if (name.isBlank()) tr("account.error_name_required") else ""
                    balanceError = if (cents == null) tr("account.error_invalid_balance") else ""
                    if (nameError.isEmpty() && balanceError.isEmpty() && cents != null) {
                        val balanceChanged = existing == null || cents != existing.balance
                        val account = BankAccount(existing?.id ?: UUID.randomUUID().toString(), name.trim(), cents,
                            if (balanceChanged) System.currentTimeMillis() else existing.updatedAt,
                            if (balanceChanged) "account.source_manual" else existing.source, currency = currency,
                            note = noteState.text.toString().trim(), tags = tags)
                        onSave(account, linkAccountToGoals(account, goals, linkedGoalIds), balance.isBlank())
                    }
                }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
            }
        },
    ) {
        GlassTextField(state = nameState, inputTransformation = InputTransformation.maxLengthTrim(40).then { nameError = "" },
            label = tr("account.name_placeholder"), lineLimits = TextFieldLineLimits.SingleLine,
            colors = dialogFieldColors(nameError.isNotEmpty()))
        FieldError(nameError)
        CurrencyPreference(currency, tr("currency.account"), enabled = existing == null) {
            currency = it
            balanceError = ""
        }
        GlassTextField(state = balanceState, inputTransformation = InputTransformation.maxLengthTrim(18).then { balanceError = "" },
            label = tr("currency.balance", currency), lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = dialogFieldColors(balanceError.isNotEmpty()))
        FieldError(balanceError)
        GlassTextField(state = noteState, inputTransformation = InputTransformation.maxLengthTrim(500),
            label = tr("account.note_placeholder"),
            lineLimits = TextFieldLineLimits.MultiLine())
        TagSection(
            tags = tags,
            allTags = allTags,
            tagState = tagState,
            onChange = { tags = it },
        )
        // Existing accounts can be linked from either side; the wish editor shows the mirror
        // image of this list. Archived wishes are left out: they are no longer editable.
        val editableGoals = goals.filter { !it.archived }
        if (existing != null && editableGoals.isNotEmpty()) {
            CardSection(title = tr("account.linked_goals")) {
                GlassCard(Modifier.fillMaxWidth()) {
                    editableGoals.forEach { goal ->
                        val isLinked = goal.id in linkedGoalIds
                        CheckboxPreference(
                            title = goal.title,
                            summary = if (goal.target > 0L)
                                tr("goal.target_amount_line", Money.display(goal.target, goal.currency)) else null,
                            checked = isLinked,
                            onCheckedChange = { checked ->
                                linkedGoalIds = if (checked) linkedGoalIds + goal.id else linkedGoalIds - goal.id
                            },
                        )
                    }
                }
            }
            Note(tr("account.linked_goals_note"))
        }
    }
}

@Composable
private fun CurrencyPreference(currency: String, title: String, enabled: Boolean = true, onSelect: (String) -> Unit) {
    // Read-only selector: reuse the glass text field's fill and corner radius so it sits in the
    // form as a field, without becoming an input.
    val fieldBackground = GlassTextFieldDefaults.textFieldColors().backgroundColor
    // Menu entries read "人民币 CNY"; the code is still what gets stored.
    val labels = SavingsCurrencies.map { currencyLabel(it) }
    Box(
        Modifier
            .fillMaxWidth()
            .squircleBackground(fieldBackground, GlassTextFieldDefaults.CornerRadius)
            // Miuix's press indication paints a plain rectangle; clip it to the field shape so the
            // pressed highlight does not square off the squircle corners.
            .squircleClip(GlassTextFieldDefaults.CornerRadius),
    ) {
        GlassDropdownPreference(
            title = title,
            items = labels,
            selectedIndex = SavingsCurrencies.indexOf(currency),
            onSelectedIndexChange = { onSelect(SavingsCurrencies[it]) },
            backdrop = LocalModalBackdrop.current,
            enabled = enabled,
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable fun dialogFieldColors(invalid: Boolean): TextFieldColors = if (invalid) {
    GlassTextFieldDefaults.textFieldColors(
        backgroundColor = MiuixTheme.colorScheme.errorContainer,
        labelColor = MiuixTheme.colorScheme.onErrorContainer,
        borderColor = MiuixTheme.colorScheme.error,
    )
} else GlassTextFieldDefaults.textFieldColors()

@Composable fun FieldError(text: String) {
    if (text.isNotEmpty()) Text(text, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
}
