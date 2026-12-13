package com.kelsuita.starswish

import android.util.Log
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassIconButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import com.kelsuita.starswish.data.*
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
import java.util.UUID
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.kelsuita.starswish.ui.SectionTitlePadding
import android.content.Context

@Composable
internal fun rememberWebDavSync(
    store: SavingsStore,
    scope: CoroutineScope,
    refresh: () -> Unit,
    notify: (String) -> Unit,
    mutate: (() -> Unit) -> Boolean,
    onBalancesChanged: () -> Unit = {},
): WebDavSync {
    val context = LocalContext.current
    val currentRefresh = rememberUpdatedState(refresh)
    val currentNotify = rememberUpdatedState(notify)
    val currentMutate = rememberUpdatedState(mutate)
    val currentOnBalancesChanged = rememberUpdatedState(onBalancesChanged)
    // Keep queued requests across recreation, but never save the password in saved instance state.
    val vaultRequest = rememberSaveable { mutableStateOf(0L) }
    val vaultHandled = rememberSaveable { mutableStateOf(0L) }
    val accountIds = rememberSaveable { mutableStateOf(emptyList<String>()) }
    val url = rememberTextFieldState()
    val account = rememberTextFieldState()
    // Survives recreation: "a read is in flight" is saved, so a read that dies with the old
    // composition (rotation) is reported once instead of disappearing silently.
    val readInterrupted = rememberSaveable { mutableStateOf(false) }
    val sync = remember(store, scope, context, vaultRequest, vaultHandled, accountIds, url, account, readInterrupted) {
        WebDavSync(store, scope, context, { currentRefresh.value() }, { currentNotify.value(it) },
            { currentMutate.value(it) }, { currentOnBalancesChanged.value() }, vaultRequest, vaultHandled, accountIds, url, account, readInterrupted)
    }
    LaunchedEffect(sync) {
        if (readInterrupted.value) {
            readInterrupted.value = false
            currentNotify.value(tr("webdav.read_interrupted"))
        }
    }
    return sync
}

internal class WebDavSync(
    private val store: SavingsStore,
    private val scope: CoroutineScope,
    private val context: Context,
    private val refresh: () -> Unit,
    private val notify: (String) -> Unit,
    private val mutate: (() -> Unit) -> Boolean,
    private val onBalancesChanged: () -> Unit,
    vaultRequest: MutableState<Long>,
    vaultHandled: MutableState<Long>,
    accountIds: MutableState<List<String>>,
    private val webDavUrl: TextFieldState,
    private val webDavAccount: TextFieldState,
    private val readInterrupted: MutableState<Boolean>,
) {
    private var vaultRefreshRequest by vaultRequest
    private var vaultRefreshHandled by vaultHandled
    private var webDavAccountIds by accountIds
    private val webDavPassword = TextFieldState()

    private var webDavSheet by mutableStateOf(false)
    var busy by mutableStateOf(false)
        private set
    private var vaultRefreshInConfirmation by mutableStateOf<Long?>(null)
    // True once the user edits the password field. Used to keep the stored "connected" flag
    // only when the credentials really changed, and to avoid overwriting typing during a
    // background decrypt.
    private var webDavPasswordEdited by mutableStateOf(false)
    private var webDavPlan by mutableStateOf<WebDavImportPlan?>(null)
    private var webDavChangesVisible by mutableStateOf(false)
    // Kept aside until the credential sheet has finished hiding: stacking two bottom sheets
    // leaves the outgoing one visible behind the confirmation and both disappear on drag.
    private var pendingWebDavPlan by mutableStateOf<WebDavImportPlan?>(null)
    // The account picker opens only for the panel buttons, which have no target local account:
    // it lists the accounts found in the backup after the connection succeeds.
    private var webDavPicker by mutableStateOf<List<WebDavPickerAccount>>(emptyList())
    private var webDavPickerVisible by mutableStateOf(false)
    private var webDavPickerSelection by mutableStateOf<Set<Long>>(emptySet())
    // Same reason as [pendingWebDavPlan]: the picker must wait for the credentials sheet to
    // finish hiding before it can animate in.
    private var pendingWebDavPicker by mutableStateOf<List<WebDavPickerAccount>?>(null)
    private var webDavReadJob: Job? = null
    /** True when the current read was stopped by the user, so recreation is not reported. */
    private var readCancelledByUser = false

    /**
     * Closes the credential sheet and stops the read it started. Cancelling the job is the
     * difference between "hide the panel" and "abandon this read": without it the network call
     * kept running and later re-opened the picker or confirmation after the user dismissed it.
     */
    private fun cancelWebDavRead() {
        readCancelledByUser = true
        webDavReadJob?.cancel()
        webDavSheet = false
        webDavAccountIds = emptyList()
        pendingWebDavPicker = null
        pendingWebDavPlan = null
    }

    private fun webDavReadBlocked(): Boolean = busy || webDavChangesVisible || webDavPickerVisible ||
        webDavPlan != null || webDavPicker.isNotEmpty() || pendingWebDavPlan != null || pendingWebDavPicker != null

    fun beginWebDavRead(accountIds: List<String> = emptyList()) {
        if (!store.developerModeEnabled() || !store.webDavBalanceEnabled()) return
        if (webDavReadBlocked()) {
            notify(tr("webdav.finish_current_read"))
            return
        }
        webDavAccountIds = accountIds
        webDavUrl.setTextAndPlaceCursorAtEnd(store.webDavUrl())
        webDavAccount.setTextAndPlaceCursorAtEnd(store.webDavAccount())
        webDavPasswordEdited = false
        webDavPassword.setTextAndPlaceCursorAtEnd("")
        webDavSheet = true
        // Decrypting touches the keystore, so keep it off the UI thread. The sheet opens with an
        // empty password and fills in as soon as the stored secret is available.
        scope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching { WebDavSettings.decryptPassword(store.encryptedWebDavPassword()) }
            }
            stored.exceptionOrNull()?.let { notify(it.message ?: tr("common.operation_failed")) }
            if (!webDavPasswordEdited) webDavPassword.setTextAndPlaceCursorAtEnd(stored.getOrDefault(""))
        }
    }
    private fun presentWebDavPicker(options: List<WebDavPickerAccount>) {
        webDavPicker = options
        webDavPickerSelection = WebDavAccountSelection.defaultSelection(options)
        webDavPickerVisible = true
    }
    /** Applies a plan in one store mutation; returns false when the store rejected it. */
    private fun applyWebDavPlan(plan: WebDavImportPlan): Boolean {
        val now = System.currentTimeMillis()
        val applied = mutate { store.applyWebDavPlan(plan, now) }
        if (applied) notify(when {
            plan.changes.isEmpty() && plan.additions.isEmpty() -> tr("webdav.no_changes")
            plan.additions.isEmpty() -> tr("webdav.success", plan.changes.size)
            else -> tr("webdav.success_with_new", plan.changes.size, plan.additions.size)
        })
        if (applied) onBalancesChanged()
        return applied
    }
    /** The picker is the last step of a panel read, so the chosen plan is applied right away. */
    private fun confirmWebDavPicker() {
        if (!webDavPickerVisible) return
        val selected = webDavPicker.filter { it.note == null && it.id in webDavPickerSelection }
        if (selected.isEmpty()) return
        val plan = try {
            WebDavAccountSelection.plan(webDavPicker, webDavPickerSelection, store.accounts())
        } catch (error: IllegalArgumentException) {
            notify(error.message ?: tr("common.save_failed"))
            return
        } catch (error: SyncError) {
            notify(error.arg?.let { tr(error.key, it) } ?: tr(error.key))
            return
        }
        if (!applyWebDavPlan(plan)) return
        webDavPickerVisible = false
    }
    fun readWebDav(
        accountIds: List<String> = emptyList(),
        chooseAccounts: Boolean = true,
        vaultRequest: Long? = null,
    ) {
        if (!store.developerModeEnabled() || !store.webDavBalanceEnabled()) return
        if (webDavReadBlocked()) {
            if (vaultRequest == null) notify(tr("webdav.finish_current_read"))
            return
        }
        val saveCredentials = webDavSheet
        val requested = if (saveCredentials) webDavAccountIds else accountIds
        // Only a real credential edit should invalidate the stored "connected" state.
        val credentialsEdited = saveCredentials && (webDavPasswordEdited ||
            webDavUrl.text.toString().trim() != store.webDavUrl() || webDavAccount.text.toString().trim() != store.webDavAccount())
        busy = true
        readCancelledByUser = false
        readInterrupted.value = true
        if (!saveCredentials && vaultRequest == null) notify(tr("webdav.reading_toast"))
        webDavReadJob = scope.launch {
            val temp = File(context.cacheDir, "webdav-${UUID.randomUUID()}").apply { mkdirs() }
            var client: WebDavClient? = null
            var completed = false
            try {
                val url = if (saveCredentials) webDavUrl.text.toString() else store.webDavUrl()
                val username = if (saveCredentials) webDavAccount.text.toString() else store.webDavAccount()
                val password = if (saveCredentials) webDavPassword.text.toString()
                    else withContext(Dispatchers.IO) { WebDavSettings.decryptPassword(store.encryptedWebDavPassword()) }
                if (username.isBlank() || password.isBlank()) throw SyncError("webdav.error_credentials")
                val webdav = WebDavClient(url, username, password)
                client = webdav
                val backup = webdav.latestBackup()
                val archive = File(temp, "backup.lch")
                val database = File(temp, "snapshot.mdb")
                withContext(Dispatchers.IO) { webdav.download(backup, archive) }
                withContext(Dispatchers.IO) { XiaoxingBackupDecryptor.decrypt(archive, database) }
                val balances = SnapshotBalanceReader.read(database)
                // A cancel can arrive while the download/decrypt is running on IO. Do not save
                // credentials or show the next sheet after the user has abandoned the read.
                if (!isActive) return@launch
                if (saveCredentials) withContext(Dispatchers.IO) {
                    store.saveWebDavSettings(url, username, WebDavSettings.encryptPassword(password), credentialsEdited)
                }
                if (requested.isEmpty() && chooseAccounts) {
                    // Connecting from the panel lets the user choose which of the backup's
                    // accounts to take before computing the changes.
                    val options = WebDavAccountSelection.options(balances, store.accounts())
                    if (options.none { it.note == null }) throw SyncError("webdav.error_empty_accounts")
                    val fromCredentialsSheet = webDavSheet
                    webDavSheet = false
                    webDavAccountIds = emptyList()
                    if (fromCredentialsSheet) {
                        // Wait for the credential sheet's hide animation, then reveal the picker.
                        pendingWebDavPicker = options
                    } else presentWebDavPicker(options)
                    // Handing over to the picker is a successful outcome, not an interruption;
                    // leaving the flag set would report a false "read interrupted" after rotation.
                    completed = true
                    return@launch
                }
                val localAccounts = store.accounts()
                val localNameCounts = localAccounts.groupingBy { it.name }.eachCount()
                val current = if (requested.isEmpty()) localAccounts else localAccounts.filter { it.id in requested }
                if (current.isEmpty()) throw SyncError("webdav.error_empty_accounts")
                var matched = 0
                val changes = current.mapNotNull { account ->
                    val matches = balances.filter { it.name == account.name }
                    // A full re-read keeps accounts the backup does not contain; a read narrowed
                    // to a single account reports the missing match instead. A goal reads several
                    // accounts at once, so an account missing from the backup is simply skipped.
                    if (matches.isEmpty()) {
                        if (requested.size == 1) throw SyncError("webdav.error_empty_accounts")
                        return@mapNotNull null
                    }
                    if (matches.size != 1 || localNameCounts[account.name] != 1) {
                        throw SyncError("webdav.error_match", account.name)
                    }
                    val match = matches.single()
                    if (match.currency != account.currency) throw SyncError("webdav.error_currency", account.name)
                    matched++
                    if (match.cents == account.balance) null
                    else WebDavBalanceChange(account.id, account.name, account.balance, match.cents, account.currency)
                }
                if (matched == 0) throw SyncError("webdav.error_empty_accounts")
                // Balance writes and the first successful sync require explicit confirmation.
                refresh()
                val fromCredentialsSheet = webDavSheet
                webDavSheet = false
                webDavAccountIds = emptyList()
                if (fromCredentialsSheet) {
                    // Wait for the credential sheet's hide animation, then reveal the confirmation.
                    pendingWebDavPlan = WebDavImportPlan(changes, emptyList())
                } else {
                    webDavPlan = WebDavImportPlan(changes, emptyList())
                    vaultRefreshInConfirmation = vaultRequest
                    webDavChangesVisible = true
                }
                completed = true
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (vaultRequest != null) vaultRefreshHandled = vaultRequest
                Log.w("StarwishWebDav", "WebDAV balance import failed", error)
                if (error is SyncError && error.key == "webdav.error_auth") {
                    // Rejected credentials must not keep showing as a working connection.
                    runCatching { store.markWebDavDisconnected() }
                    refresh()
                }
                val message = if (error is SyncError) error.arg?.let { tr(error.key, it) } ?: tr(error.key)
                    else tr("webdav.error_read")
                notify(message)
            } finally {
                // A cancel can land while the socket is still open. Cleanup must therefore run
                // outside the cancelled context, and never on the main thread: the temp tree can
                // hold a backup of up to 256 MB.
                withContext(NonCancellable + Dispatchers.IO) {
                    try {
                        client?.close()
                    } catch (_: Throwable) {
                        // Closing a half-open connection can throw; the temp tree still goes.
                    }
                    temp.deleteRecursively()
                }
                webDavReadJob = null
                busy = false
                // Reaching an interruption without a user cancel means the composition went away
                // (rotation); keep the flag set so the next composition can say so.
                if (completed || readCancelledByUser) readInterrupted.value = false
            }
        }
    }

    private fun closeWebDavChanges() {
        vaultRefreshInConfirmation?.let { vaultRefreshHandled = it }
        vaultRefreshInConfirmation = null
        webDavChangesVisible = false
    }
    private fun confirmWebDavChanges() {
        if (!webDavChangesVisible) return
        val plan = webDavPlan ?: return
        if (applyWebDavPlan(plan)) closeWebDavChanges()
    }

    private fun webDavPickerRemainingSlots(accountCount: Int): Int = WebDavAccountSelection.newAccountSlots(accountCount) -
        webDavPicker.count { it.creates && it.id in webDavPickerSelection }
    fun requestVaultRefresh() {
        vaultRefreshRequest++
    }

    @Composable
    fun VaultRefresh(webDavActive: Boolean, archiveDialogPresent: Boolean) {
        // Several archives before the next read can share one full refresh.
        val vaultRefreshBlocked = archiveDialogPresent || webDavSheet || webDavReadBlocked()
        LaunchedEffect(vaultRefreshRequest, vaultRefreshHandled, vaultRefreshBlocked, webDavActive) {
            if (vaultRefreshRequest == vaultRefreshHandled) return@LaunchedEffect
            if (!webDavActive) {
                vaultRefreshHandled = vaultRefreshRequest
            } else if (!vaultRefreshBlocked) {
                if (store.accounts().isEmpty()) vaultRefreshHandled = vaultRefreshRequest
                else readWebDav(chooseAccounts = false, vaultRequest = vaultRefreshRequest)
            }
        }
    }

    @Composable
    fun Sheets(modalBackdrop: Backdrop?, accountCount: Int) {
        GlassBottomSheet(
            backdrop = modalBackdrop,
            progressiveBlur = true,
            show = webDavSheet,
            title = tr("webdav.title"),
            startAction = { SheetAction(iconClose, tr("common.cancel")) { cancelWebDavRead() } },
            endAction = { SheetAction(iconOk, tr("common.confirm"), enabled = !busy) { readWebDav() } },
            onDismissRequest = { cancelWebDavRead() },
            onDismissFinished = {
                val picker = pendingWebDavPicker
                val plan = pendingWebDavPlan
                if (picker != null) {
                    pendingWebDavPicker = null
                    presentWebDavPicker(picker)
                } else if (plan != null) {
                    pendingWebDavPlan = null
                    webDavPlan = plan
                    webDavChangesVisible = true
                }
            },
            insideMargin = DpSize(12.dp, 0.dp),
        ) { innerPadding ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp)) {
                SmallTitle(text = tr("webdav.account_config"), insideMargin = SectionTitlePadding)
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassTextField(state = webDavUrl, label = tr("webdav.url"),
                            lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                        GlassTextField(state = webDavAccount, label = tr("webdav.account"),
                            lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
                        GlassTextField(state = webDavPassword, label = tr("webdav.password"),
                            inputTransformation = InputTransformation { if (changes.changeCount > 0) webDavPasswordEdited = true },
                            outputTransformation = { replace(0, length, "•".repeat(length)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            lineLimits = TextFieldLineLimits.SingleLine)
                    }
                }
                if (busy) Text(tr("webdav.reading"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
        GlassBottomSheet(
            backdrop = modalBackdrop,
            progressiveBlur = true,
            show = webDavPickerVisible,
            title = tr("webdav.picker_title"),
            startAction = { SheetAction(iconClose, tr("common.cancel")) { webDavPickerVisible = false } },
            endAction = {
                SheetAction(iconOk, tr("common.confirm"),
                    enabled = webDavPicker.any { it.note == null && it.id in webDavPickerSelection }) {
                    confirmWebDavPicker()
                }
            },
            onDismissRequest = { webDavPickerVisible = false },
            onDismissFinished = {
                webDavPicker = emptyList()
                webDavPickerSelection = emptySet()
            },
            insideMargin = DpSize(12.dp, 0.dp),
        ) { innerPadding ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("webdav.picker_summary"), modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                GlassCard(Modifier.fillMaxWidth()) {
                    val remainingSlots = webDavPickerRemainingSlots(accountCount)
                    webDavPicker.forEach { option ->
                        val note = WebDavAccountSelection.selectionNote(option, webDavPickerSelection, remainingSlots)
                        val amount = option.currency?.let { Money.display(option.cents, it) }
                        CheckboxPreference(
                            title = option.name,
                            summary = when {
                                note != null -> listOfNotNull(amount, tr(note)).joinToString(" · ")
                                option.creates -> "$amount · ${tr("webdav.picker_create")}"
                                else -> amount.orEmpty()
                            },
                            checked = option.id in webDavPickerSelection,
                            enabled = note == null,
                            onCheckedChange = { checked ->
                                if (!checked) webDavPickerSelection -= option.id
                                else if (WebDavAccountSelection.selectionNote(option, webDavPickerSelection,
                                        webDavPickerRemainingSlots(accountCount)) == null) {
                                    webDavPickerSelection += option.id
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
            show = webDavChangesVisible,
            title = tr("webdav.confirm_title"),
            startAction = { SheetAction(iconClose, tr("common.cancel")) { closeWebDavChanges() } },
            endAction = { SheetAction(iconOk, tr("common.confirm")) { confirmWebDavChanges() } },
            onDismissRequest = { closeWebDavChanges() },
            onDismissFinished = { webDavPlan = null },
            insideMargin = DpSize(12.dp, 0.dp),
        ) { innerPadding ->
            val plan = webDavPlan
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                    .navigationBarsPadding().padding(bottom = 16.dp),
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
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(change.name, style = MiuixTheme.textStyles.body1, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f))
                                Text("${Money.display(change.before, change.currency)} → ${Money.display(change.after, change.currency)}",
                                    style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold)
                            }
                        }
                        plan?.additions?.forEach { addition ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(addition.name, style = MiuixTheme.textStyles.body1, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f))
                                Text("${tr("webdav.new_account")} ${Money.display(addition.cents, addition.currency)}",
                                    style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    // GlassIconButton has no enabled parameter. Keep the same glass pill and dim the whole
    // button instead of swapping to a plain IconButton, which visibly changed material while a
    // WebDAV read was in flight.
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .semantics { if (!enabled) disabled() },
    ) {
        Icon(icon, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface)
    }
}
