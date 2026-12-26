package com.kelsuita.starswish

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingsStore
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.sync.LedgerReaderApp
import com.kelsuita.starswish.sync.StarroadAccountSelection
import com.kelsuita.starswish.sync.StarroadBalanceReader
import com.kelsuita.starswish.sync.StarroadPickerAccount
import com.kelsuita.starswish.sync.StarroadReadResult
import com.kelsuita.starswish.sync.SyncError
import com.kelsuita.starswish.sync.WebDavAccountSelection
import com.kelsuita.starswish.sync.WebDavImportPlan
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun formatAccountPickerSummary(
    amount: String?,
    isHidden: Boolean,
    isInclude: Boolean,
    creates: Boolean,
    noteKey: String?,
): String = buildList {
    if (!amount.isNullOrBlank()) add(amount)
    if (isHidden) add(tr("starroad.picker_hidden"))
    if (!isInclude) add(tr("starroad.picker_not_included"))
    when {
        noteKey != null -> add(tr(noteKey))
        creates -> add(tr("webdav.picker_create"))
    }
}.joinToString(" · ")

@Composable
internal fun rememberStarroadSync(
    store: SavingsStore,
    scope: CoroutineScope,
    notify: (String) -> Unit,
    mutate: (() -> Unit) -> Boolean,
    onBalancesChanged: () -> Unit = {},
): StarroadSync {
    val context = LocalContext.current
    val currentNotify = rememberUpdatedState(notify)
    val currentMutate = rememberUpdatedState(mutate)
    val currentOnBalancesChanged = rememberUpdatedState(onBalancesChanged)
    val vaultRequest = rememberSaveable { mutableStateOf(0L) }
    val vaultHandled = rememberSaveable { mutableStateOf(0L) }
    return remember(store, scope, context, vaultRequest, vaultHandled) {
        StarroadSync(
            store = store,
            scope = scope,
            context = context,
            notify = { currentNotify.value(it) },
            mutate = { currentMutate.value(it) },
            onBalancesChanged = { currentOnBalancesChanged.value() },
            vaultRequest = vaultRequest,
            vaultHandled = vaultHandled,
        )
    }
}

internal class StarroadSync(
    private val store: SavingsStore,
    private val scope: CoroutineScope,
    private val context: Context,
    private val notify: (String) -> Unit,
    private val mutate: (() -> Unit) -> Boolean,
    private val onBalancesChanged: () -> Unit,
    vaultRequest: MutableState<Long>,
    vaultHandled: MutableState<Long>,
) {
    private var vaultRefreshRequest by vaultRequest
    private var vaultRefreshHandled by vaultHandled
    private var vaultRefreshInConfirmation by mutableStateOf<Long?>(null)

    var busy by mutableStateOf(false)
        private set

    private var pickerOptions by mutableStateOf<List<StarroadPickerAccount>>(emptyList())
    private var pickerVisible by mutableStateOf(false)
    private var pickerSelection by mutableStateOf<Set<Long>>(emptySet())
    private var pendingPlanAfterPicker by mutableStateOf<WebDavImportPlan?>(null)

    private var changesPlan by mutableStateOf<WebDavImportPlan?>(null)
    private var changesVisible by mutableStateOf(false)

    private var readJob: Job? = null
    private var lastAutoSyncAtMs = 0L

    private fun blocked(): Boolean = busy || pickerVisible || changesVisible ||
        pickerOptions.isNotEmpty() || changesPlan != null || pendingPlanAfterPicker != null

    fun cancelActiveRead() {
        readJob?.cancel()
        readJob = null
        busy = false
        pickerVisible = false
        pickerOptions = emptyList()
        pickerSelection = emptySet()
        pendingPlanAfterPicker = null
        changesVisible = false
        changesPlan = null
        vaultRefreshInConfirmation = null
    }

    private fun reportFailure(result: StarroadReadResult, silent: Boolean = false) {
        if (silent) return
        val message = when (result) {
            is StarroadReadResult.NotInstalled -> tr("starroad.error_not_installed")
            is StarroadReadResult.PermissionDenied -> tr("starroad.error_permission")
            is StarroadReadResult.Failed -> result.message?.takeIf { it.isNotBlank() } ?: tr("common.operation_failed")
            is StarroadReadResult.Success -> return
        }
        notify(message)
    }

    private fun applyPlan(plan: WebDavImportPlan, autoSync: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        val applied = mutate {
            store.applyBalanceImportPlan(plan, now, sourceKey = StarroadBalanceReader.SOURCE_KEY)
        }
        if (applied) {
            if (autoSync) {
                if (plan.changes.isNotEmpty()) {
                    notify(tr("starroad.auto_sync_updated", plan.changes.size))
                }
            } else {
                notify(
                    when {
                        plan.changes.isEmpty() && plan.additions.isEmpty() -> tr("webdav.no_changes")
                        plan.additions.isEmpty() -> tr("starroad.sync_success", plan.changes.size)
                        else -> tr("starroad.sync_success_with_new", plan.changes.size, plan.additions.size)
                    },
                )
            }
            onBalancesChanged()
        }
        return applied
    }

    private fun closeChanges() {
        vaultRefreshInConfirmation?.let { request ->
            if (request > vaultRefreshHandled) vaultRefreshHandled = request
            vaultRefreshInConfirmation = null
        }
        changesVisible = false
    }

    private fun confirmChanges() {
        if (!changesVisible) return
        val plan = changesPlan ?: return
        if (applyPlan(plan)) closeChanges()
    }

    private fun remainingSlots(accountCount: Int): Int =
        WebDavAccountSelection.newAccountSlots(accountCount) -
            pickerOptions.count { it.creates && it.id in pickerSelection }

    private fun confirmPicker() {
        if (!pickerVisible) return
        val selected = pickerOptions.filter { it.note == null && it.id in pickerSelection }
        if (selected.isEmpty()) return
        val plan = try {
            StarroadAccountSelection.planFromSelection(pickerOptions, pickerSelection, store.accounts())
        } catch (error: IllegalArgumentException) {
            notify(error.message ?: tr("common.save_failed"))
            return
        } catch (error: SyncError) {
            notify(error.arg?.let { tr(error.key, it) } ?: tr(error.key))
            return
        }
        if (plan.changes.isEmpty() && plan.additions.isEmpty()) {
            pickerVisible = false
            notify(tr("webdav.no_changes"))
            return
        }
        // Wait for the picker sheet to finish dismissing before opening the confirmation sheet.
        pendingPlanAfterPicker = plan
        pickerVisible = false
    }

    fun openPicker() {
        if (store.ledgerReaderApp() != LedgerReaderApp.STARROAD) return
        if (blocked()) {
            notify(tr("webdav.finish_current_read"))
            return
        }
        busy = true
        readJob = scope.launch {
            try {
                when (val result = StarroadBalanceReader.readAccounts(context)) {
                    is StarroadReadResult.Success -> {
                        if (result.accounts.isEmpty()) {
                            notify(tr("starroad.no_accounts"))
                            return@launch
                        }
                        val options = StarroadAccountSelection.options(result.accounts, store.accounts())
                        pickerOptions = options
                        pickerSelection = StarroadAccountSelection.defaultSelection(options)
                        pickerVisible = true
                    }
                    else -> reportFailure(result)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                busy = false
            }
        }
    }

    fun readAccounts(
        accountIds: List<String> = emptyList(),
        vaultRequest: Long? = null,
    ) {
        if (store.ledgerReaderApp() != LedgerReaderApp.STARROAD) return
        if (blocked()) {
            if (vaultRequest == null) notify(tr("webdav.finish_current_read"))
            return
        }
        busy = true
        readJob = scope.launch {
            var completed = false
            try {
                when (val result = StarroadBalanceReader.readAccounts(context)) {
                    is StarroadReadResult.Success -> {
                        val plan = StarroadAccountSelection.planForTargets(
                            remoteAccounts = result.accounts,
                            localAccounts = store.accounts(),
                            targetAccountIds = accountIds,
                        )
                        if (plan.changes.isEmpty() && plan.additions.isEmpty()) {
                            if (vaultRequest == null) notify(tr("webdav.no_changes"))
                            completed = true
                            return@launch
                        }
                        vaultRefreshInConfirmation = vaultRequest
                        changesPlan = plan
                        changesVisible = true
                        completed = true
                    }
                    else -> {
                        reportFailure(result, silent = vaultRequest != null)
                        completed = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SyncError) {
                if (vaultRequest == null) notify(e.arg?.let { tr(e.key, it) } ?: tr(e.key))
                completed = true
            } catch (t: Throwable) {
                if (vaultRequest == null) notify(t.message ?: tr("common.operation_failed"))
                completed = true
            } finally {
                busy = false
                if (vaultRequest != null && completed && vaultRefreshInConfirmation == null &&
                    vaultRequest > vaultRefreshHandled
                ) {
                    vaultRefreshHandled = vaultRequest
                }
            }
        }
    }

    /**
     * Optional foreground auto-sync when Starroad is the active reader app and the user turned
     * on auto-sync in Backup & sync. Applies matched local account balance updates silently and
     * only surfaces a short notice when balances actually changed.
     */
    fun autoSyncForeground() {
        if (store.ledgerReaderApp() != LedgerReaderApp.STARROAD || !store.starroadAutoSync()) return
        if (blocked() || store.accounts().isEmpty()) return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastAutoSyncAtMs < 2_000L) return
        lastAutoSyncAtMs = nowElapsed
        busy = true
        readJob = scope.launch {
            try {
                val result = StarroadBalanceReader.readAccounts(context)
                if (result !is StarroadReadResult.Success) return@launch
                val plan = runCatching {
                    StarroadAccountSelection.planForTargets(
                        remoteAccounts = result.accounts,
                        localAccounts = store.accounts(),
                        targetAccountIds = emptyList(),
                    )
                }.getOrNull() ?: return@launch
                if (plan.changes.isNotEmpty()) {
                    applyPlan(plan, autoSync = true)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                busy = false
            }
        }
    }

    fun requestVaultRefresh() {
        vaultRefreshRequest++
    }

    @Composable
    fun VaultRefresh(starroadActive: Boolean, archiveDialogPresent: Boolean) {
        val vaultRefreshBlocked = archiveDialogPresent || blocked()
        LaunchedEffect(vaultRefreshRequest, vaultRefreshHandled, vaultRefreshBlocked, starroadActive) {
            if (vaultRefreshRequest == vaultRefreshHandled) return@LaunchedEffect
            if (!starroadActive) {
                vaultRefreshHandled = vaultRefreshRequest
            } else if (!vaultRefreshBlocked) {
                if (store.accounts().isEmpty()) vaultRefreshHandled = vaultRefreshRequest
                else readAccounts(accountIds = emptyList(), vaultRequest = vaultRefreshRequest)
            }
        }
    }

    @Composable
    fun Sheets(modalBackdrop: Backdrop?, accountCount: Int) {
        GlassBottomSheet(
            backdrop = modalBackdrop,
            progressiveBlur = true,
            show = pickerVisible,
            title = tr("starroad.picker_title"),
            startAction = { StarroadSheetAction(iconClose, tr("common.cancel")) { pickerVisible = false } },
            endAction = {
                StarroadSheetAction(
                    icon = iconOk,
                    description = tr("common.confirm"),
                    enabled = pickerOptions.any { it.note == null && it.id in pickerSelection },
                ) {
                    confirmPicker()
                }
            },
            onDismissRequest = { pickerVisible = false },
            onDismissFinished = {
                pickerOptions = emptyList()
                pickerSelection = emptySet()
                val nextPlan = pendingPlanAfterPicker
                if (nextPlan != null) {
                    pendingPlanAfterPicker = null
                    changesPlan = nextPlan
                    changesVisible = true
                }
            },
            insideMargin = DpSize(12.dp, 0.dp),
        ) { innerPadding ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    tr("starroad.picker_summary"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                GlassCard(Modifier.fillMaxWidth()) {
                    val slots = remainingSlots(accountCount)
                    pickerOptions.forEach { option ->
                        val note = StarroadAccountSelection.selectionNote(option, pickerSelection, slots)
                        val amount = option.currency?.let { Money.display(option.cents, it) }
                        CheckboxPreference(
                            title = option.name,
                            summary = formatAccountPickerSummary(
                                amount = amount,
                                isHidden = option.isHidden,
                                isInclude = option.isInclude,
                                creates = option.creates,
                                noteKey = note,
                            ),
                            checked = option.id in pickerSelection,
                            enabled = note == null,
                            onCheckedChange = { checked ->
                                if (!checked) pickerSelection -= option.id
                                else if (StarroadAccountSelection.selectionNote(
                                        option,
                                        pickerSelection,
                                        remainingSlots(accountCount),
                                    ) == null
                                ) {
                                    pickerSelection += option.id
                                }
                            },
                        )
                    }
                }
            }
        }
        GlassBottomSheet(
            backdrop = modalBackdrop,
            progressiveBlur = true,
            show = changesVisible,
            title = tr("starroad.confirm_title"),
            startAction = { StarroadSheetAction(iconClose, tr("common.cancel")) { closeChanges() } },
            endAction = { StarroadSheetAction(iconOk, tr("common.confirm")) { confirmChanges() } },
            onDismissRequest = { closeChanges() },
            onDismissFinished = { changesPlan = null },
            insideMargin = DpSize(12.dp, 0.dp),
        ) { innerPadding ->
            val plan = changesPlan
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (plan == null || (plan.changes.isEmpty() && plan.additions.isEmpty())) {
                            Text(tr("webdav.no_changes"))
                        }
                        plan?.changes?.forEach { change ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    change.name,
                                    style = MiuixTheme.textStyles.body1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${Money.display(change.before, change.currency)} → ${Money.display(change.after, change.currency)}",
                                    style = MiuixTheme.textStyles.body1,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        plan?.additions?.forEach { addition ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    addition.name,
                                    style = MiuixTheme.textStyles.body1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${tr("webdav.new_account")} ${Money.display(addition.cents, addition.currency)}",
                                    style = MiuixTheme.textStyles.body1,
                                    fontWeight = FontWeight.Bold,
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
private fun StarroadSheetAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .semantics { if (!enabled) disabled() },
    ) {
        Icon(icon, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface)
    }
}
