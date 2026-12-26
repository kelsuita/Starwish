@file:OptIn(ExperimentalScrollBarApi::class)

package com.kelsuita.starswish

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.coroutines.Job
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import com.kelsuita.starswish.ui.rememberStableScrollBarAdapter
import com.kelsuita.starswish.ui.rememberSystemScreenCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import com.kelsuita.starswish.ui.AboutBackground
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.iconBack
import com.kelsuita.starswish.ui.iconRefresh
import com.kelsuita.starswish.ui.iconSearch
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.LocalSettingsScrollState
import com.kelsuita.starswish.ui.LocalSettingsViewportHeight
import com.kelsuita.starswish.ui.LocalSettingsViewportTop
import com.kelsuita.starswish.ui.PreferenceFlash
import com.kelsuita.starswish.ui.fullWidthItem
import com.kelsuita.starswish.ui.iconBankCards
import com.kelsuita.starswish.ui.iconHome
import com.kelsuita.starswish.ui.LocalMoreMenu
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.ui.MoreMenuHost
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.DialogProgressAction
import com.kelsuita.starswish.ui.EmptyCard
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import com.kelsuita.starswish.ui.isMiuixWideWindow
import com.kelsuita.starswish.ui.FavoriteItemSheet
import com.kelsuita.starswish.ui.QuoteActionSheet
import com.kelsuita.starswish.ui.favoriteQuoteItems
import com.kelsuita.starswish.ui.MoreMenuState
import com.kelsuita.starswish.ui.iconSettings
import com.kelsuita.starswish.ui.iconStats
import com.kelsuita.starswish.data.*
import com.kelsuita.starswish.data.fetchQuote
import com.kelsuita.starswish.sync.LedgerReaderApp
import com.kelsuita.starswish.sync.LedgerReaderRegistry
import com.kelsuita.starswish.sync.LocalBackupService
import com.kelsuita.starswish.sync.QuickSync
import com.kelsuita.starswish.sync.QuickSyncOutcome
import com.kelsuita.starswish.sync.StarroadBalanceReader
import com.kelsuita.starswish.sync.CloudConflictReason
import com.kelsuita.starswish.sync.WebDavBackup
import com.kelsuita.starswish.sync.WebDavBackupScheduler
import com.kelsuita.starswish.sync.backupFailure
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.kelsuita.starswish.ui.AccountEditor
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.GoalEditor
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Overview
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SortPageState
import com.kelsuita.starswish.ui.SortSnapshot
import com.kelsuita.starswish.ui.SortWriteQueue

@Serializable
private data class AppRoute(val page: Int) : NavKey
private val NavIcons = listOf(iconHome, iconBankCards, iconStats, iconSettings)
/** All transient notices share one short, consistent Snackbar duration. */
private val NoticeDuration = SnackbarDuration.Custom(durationMillis = 2000)

/** A backup that needs a password from the user before it can be decoded. */
private sealed interface BackupPasswordRequest {
    class LocalFile(val uri: android.net.Uri) : BackupPasswordRequest
    class CloudBackup(val backup: WebDavBackup) : BackupPasswordRequest
}

// "Refresh on launch" only fires once per process. Activity recreation (rotation, theme reload)
// must keep the sentence the user is already reading; process death resets this naturally.
private var quoteColdStartHandled = false

@SuppressLint("NewApi")
@Composable
internal fun SavingsApp(
    store: SavingsStore, revision: Int, refresh: () -> Unit,
    appearance: Appearance,
    dark: Boolean,
    monetSeed: Color?,
    readerEnabled: () -> Boolean, openReaderSettings: () -> Unit, openXiaoxing: () -> Boolean,
    confirmBalanceRequested: Boolean, onConfirmationOpened: () -> Unit,
    openThemeRequested: Boolean, onThemeOpened: () -> Unit,
    openGoalRequested: String?, onGoalOpened: () -> Unit,
    openTabRequested: Int?, onTabOpened: () -> Unit,
    pendingNotice: String?, onNoticeShown: () -> Unit,
    appLocked: Boolean,
    onLockNow: () -> Unit,
) {
    val context = LocalContext.current
    val exchangeRateRepository = remember(context) { ExchangeRateRepository(context) }
    var rateSnapshot by remember { mutableStateOf(exchangeRateRepository.current()) }
    var rateError by remember { mutableStateOf(false) }
    val rates = remember(rateSnapshot) { rateSnapshot?.model() ?: ExchangeRates() }
    val rateStatus = rateSnapshot?.let {
        tr(if (rateError || it.nextUpdate <= System.currentTimeMillis() / 1000)
            "currency.cached" else "currency.rates", com.kelsuita.starswish.ui.timeLabel(it.updatedAt * 1000))
    }
    val backStack = rememberNavBackStack<AppRoute>(AppRoute(0))
    var settingsSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var settingsPaneStack by rememberSaveable { mutableStateOf(listOf(4)) }
    var settingsPaneUserSelected by rememberSaveable { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { 4 })
    val pagerFlingBehavior = PagerDefaults.flingBehavior(pagerState, snapAnimationSpec = PagerNavigationSpringSpec)
    val scope = rememberCoroutineScope()
    // Serialize sorting writes and keep list serialization off the UI thread.
    val sortCommitLock = remember { Mutex() }
    var sortDataVersion by remember { mutableIntStateOf(0) }
    var sortUndoJob by remember { mutableStateOf<Job?>(null) }
    // Name ordering follows the app language, not just the system one: pinyin for Chinese, so
    // Chinese titles do not end up in UTF-16 code point order.
    val nameCollator = remember(Languages.current) {
        Collator.getInstance(Locale.forLanguageTag(Languages.current.pack.ifEmpty { "en" }))
    }
    val goalNameOrder = remember(nameCollator) {
        Comparator<SavingGoal> { a, b -> nameCollator.compare(a.title, b.title) }
    }
    val accountNameOrder = remember(nameCollator) {
        Comparator<BankAccount> { a, b -> nameCollator.compare(a.name, b.name) }
    }
    // A sorting session can produce several drops; writes are coalesced and flushed on page exit.
    val goalSortQueue = remember { SortWriteQueue(scope) }
    val accountSortQueue = remember { SortWriteQueue(scope) }
    val vaultSortQueue = remember { SortWriteQueue(scope) }
    var navigationJob by remember { mutableStateOf<Job?>(null) }
    // Selection coordinator (Miuix intent lock): a click sets the tab synchronously and holds the
    // lock while the guarded animation runs; otherwise the highlight follows the settled
    // currentPage, never the predictive targetPage that oscillates during drags and flings.
    var tabGeneration by remember { mutableIntStateOf(0) }
    var isNavigatingTab by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(pagerState.currentPage) }
    var navBarInteracting by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (!isNavigatingTab) selectedTab = page
        }
    }
    // Compact/medium/expanded breakpoints follow the Miuix adaptive shell: phones keep the
    // bottom bar, landscape phones and tablets switch to a side rail, and the widest windows
    // expand the rail. Content stays centred instead of stretching across a large window.
    val configuration = LocalConfiguration.current
    val wideLayout = isMiuixWideWindow()
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val useFloatingNav = appearance.floatingNavBar
    val useGlassBar = useFloatingNav && appearance.floatingNavBarStyle == 1
    val useLiquidBar = useFloatingNav && appearance.floatingNavBarStyle == 2
    var liquidBarBlurRadius by remember(store) { mutableIntStateOf(store.liquidBarBlurRadius()) }
    // The liquid style has no rail of its own. On wide windows (which includes phone landscape)
    // it borrows the Miuix glass rail, so it keeps the floating glass chrome that style 1 gets
    // instead of dropping to the plain docked rail, the one non-floating navigation left.
    val useGlassRail = wideLayout && (useGlassBar || useLiquidBar)
    val expandedNavigation = configuration.screenWidthDp >= 1200
    val railState = rememberNavigationRailState(
        initialValue = if (expandedNavigation) NavigationRailValue.Expanded else NavigationRailValue.Collapsed,
    )
    val glassRailState = rememberGlassNavigationRailState(initialExpanded = expandedNavigation)
    LaunchedEffect(expandedNavigation) {
        if (expandedNavigation) railState.expand() else railState.collapse()
        glassRailState.expanded = expandedNavigation
    }
    LaunchedEffect(wideLayout) {
        if (wideLayout) {
            val topPage = (backStack.lastOrNull() as? AppRoute)?.page
            if (topPage != null && isSettingsRoute(topPage)) {
                settingsPaneStack = settingsStackForTarget(topPage)
                settingsPaneUserSelected = true
                while (backStack.size > 1) backStack.removeLastOrNull()
                selectedTab = 3
                pagerState.scrollToPage(3)
            }
        } else if (selectedTab == 3 && backStack.size == 1 && settingsPaneUserSelected && settingsPaneStack.isNotEmpty()) {
            settingsPaneStack.forEach { targetPage ->
                if (backStack.none { (it as? AppRoute)?.page == targetPage }) {
                    backStack.add(AppRoute(targetPage))
                }
            }
        }
    }
    val goalGrid = configuration.screenWidthDp >= 840
    // Landscape phones stay below the tablet breakpoint but are still wide enough for two
    // account columns, so the account grid also opens up when the window is short and wide.
    val accountGrid = goalGrid || (landscape && configuration.screenWidthDp >= 640)
    val layoutDirection = LocalLayoutDirection.current
    val versionName = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    // Only used by the "add everything up" banner; null when the platform hides system accounts.
    val deviceAccountName = remember { DeviceAccountName.resolve(context) }
    var hitokoto by remember { mutableStateOf(store.hitokoto()) }
    var quoteAuthor by remember { mutableStateOf(store.hitokotoAuthor()) }
    var quoteSource by remember { mutableStateOf(store.hitokotoSource()) }
    var quoteTranslation by remember { mutableStateOf(store.hitokotoTranslation()) }
    var quoteStyle by remember { mutableStateOf(store.quoteStyle()) }
    var quoteInteraction by remember { mutableStateOf(store.quoteInteraction()) }
    var quotePlacement by remember { mutableStateOf(store.quotePlacement()) }
    var quoteServices by remember { mutableStateOf(store.quoteServices()) }
    var quoteLanguage by remember { mutableStateOf(store.quoteLanguage()) }
    val effectiveQuoteLanguage = quoteLanguage ?: QuoteLanguage.forAppLanguage(Languages.current)
    var quoteSentenceTypes by remember { mutableStateOf(store.quoteSentenceTypes()) }
    // The quote defaults on in Chinese and off elsewhere; an explicit choice is kept across
    // language switches. The card itself is available in every language, so the switch is the
    // only gate.
    var quoteChoice by remember { mutableStateOf(store.quoteEnabled()) }
    val quoteEnabled = quoteChoice ?: Languages.current.isChinese
    val quoteShown = quoteEnabled
    var quoteLoading by remember { mutableStateOf(false) }
    // A failed refresh keeps the sentence the user is already reading and reports the failure
    // inside the card instead of silently leaving the old text on screen.
    var quoteError by remember { mutableStateOf(false) }
    // Fetches only when there is nothing cached; a manual tap refreshes regardless. Language
    // switches and the switch itself must not replace content the user is already reading.
    suspend fun loadQuote() {
        quoteLoading = true
        quoteError = false
        try {
            // One refresh uses one randomly ordered service: the first success wins, and a
            // failure falls through to the other selected services before reporting an error.
            var fetched: SentenceQuote? = null
            for (service in quoteServices.shuffledServices()) {
                fetched = fetchQuote(
                    service,
                    quoteSentenceTypes,
                    Languages.current.isChinese,
                    effectiveQuoteLanguage,
                )
                if (fetched != null) break
            }
            if (fetched != null) {
                store.saveQuote(fetched)
                hitokoto = fetched.text
                quoteAuthor = fetched.author
                quoteSource = fetched.source
                quoteTranslation = fetched.translation
            } else if (hitokoto == null) {
                // Keep the failure in memory only: the next launch should retry instead of
                // treating an error message as saved content (and exporting it in backups).
                hitokoto = tr("settings.quote_unavailable")
            } else {
                quoteError = true
            }
        } finally {
            quoteLoading = false
        }
    }
    LaunchedEffect(quoteShown) {
        val coldStart = !quoteColdStartHandled
        quoteColdStartHandled = true
        if (!quoteShown) return@LaunchedEffect
        // The first sentence still needs a request even when launch refresh is off. After that,
        // only the launch preference decides whether a cached sentence is replaced.
        if (hitokoto == null || (coldStart && quoteInteraction.refreshOnLaunch)) {
            loadQuote()
        }
    }
    fun navigate(page: Int) {
        if (wideLayout && isSettingsRoute(page)) {
            while (backStack.size > 1) backStack.removeLastOrNull()
            settingsPaneUserSelected = true
            val root = settingsRootFor(page)
            settingsPaneStack = when {
                page == root -> listOf(root)
                settingsPaneStack.firstOrNull() == root -> {
                    if (settingsPaneStack.lastOrNull() == page) settingsPaneStack
                    else settingsPaneStack + page
                }
                else -> listOf(root, page)
            }
            if (selectedTab != 3 || pagerState.currentPage != 3) {
                val token = ++tabGeneration
                navigationJob?.cancel()
                selectedTab = 3
                isNavigatingTab = true
                navigationJob = scope.launch {
                    try {
                        pagerState.springAnimateToPage(3)
                    } finally {
                        if (token == tabGeneration) {
                            isNavigatingTab = false
                            selectedTab = pagerState.currentPage
                            navigationJob = null
                        }
                    }
                }
            }
        } else if (page >= 4) {
            val existing = backStack.indexOf(AppRoute(page))
            if (existing >= 0) {
                while (backStack.size > existing + 1) backStack.removeLastOrNull()
            } else {
                backStack.add(AppRoute(page))
            }
        }
        else {
            while (backStack.size > 1) backStack.removeLastOrNull()
            val token = ++tabGeneration
            navigationJob?.cancel()
            selectedTab = page
            isNavigatingTab = true
            navigationJob = scope.launch {
                try {
                    pagerState.springAnimateToPage(page)
                } finally {
                    // A stale cancelled job must never unlock a newer request. A user swipe takes
                    // over the scroll mutex and cancels this job, which releases the lock here.
                    if (token == tabGeneration) {
                        isNavigatingTab = false
                        selectedTab = pagerState.currentPage
                        navigationJob = null
                    }
                }
            }
        }
    }
    fun popRoute() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }
    // Tapping the finished-download notification opens 设置 → 主题设置 rather than the home tab.
    LaunchedEffect(openThemeRequested) {
        if (openThemeRequested) {
            navigate(4)
            onThemeOpened()
        }
    }
    var editingGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    // One filter per list: the home, vault and statistics pages each keep their own selection so
    // switching tabs never changes what another list is showing.
    var homeTag by rememberSaveable { mutableStateOf<String?>(null) }
    var vaultTag by rememberSaveable { mutableStateOf<String?>(null) }
    var statsGoalTag by rememberSaveable { mutableStateOf<String?>(null) }
    var statsAccountTag by rememberSaveable { mutableStateOf<String?>(null) }
    var accountTag by rememberSaveable { mutableStateOf<String?>(null) }
    var goalEditor by rememberSaveable { mutableStateOf(false) }
    var notificationSettings by remember { mutableStateOf(store.notificationSettings()) }
    val milestoneQueue = remember { mutableStateListOf<GoalMilestones.Event>() }
    var editingAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var accountEditor by rememberSaveable { mutableStateOf(false) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    // The goal sheet can request the account sheet; open it only after the goal sheet is gone.
    var openAccountAfterGoal by remember { mutableStateOf(false) }
    var aboutIconTaps by rememberSaveable { mutableIntStateOf(0) }
    // Delete targets are intentionally not saved across recreation: the confirmation carries
    // no user input, so restoring it is not worth serializing a whole model object. Visibility
    // is separate from the target so the dialog keeps its content while it hides.
    var deletingGoal by remember { mutableStateOf<SavingGoal?>(null) }
    var deletingAccount by remember { mutableStateOf<BankAccount?>(null) }
    var deletingGoalVisible by remember { mutableStateOf(false) }
    var deletingAccountVisible by remember { mutableStateOf(false) }
    // Saved-sentence actions. The sheet and its confirmations keep separate visibility flags so
    // Miuix can finish its exit animation before the target is cleared.
    var quoteActionTarget by remember { mutableStateOf<SentenceQuote?>(null) }
    var quoteActionVisible by remember { mutableStateOf(false) }
    var favoriteActionTarget by remember { mutableStateOf<FavoriteQuote?>(null) }
    var favoriteActionVisible by remember { mutableStateOf(false) }
    var favoriteRemoveTarget by remember { mutableStateOf<FavoriteQuote?>(null) }
    var favoriteRemoveVisible by remember { mutableStateOf(false) }
    var favoriteRemovePending by remember { mutableStateOf(false) }
    var favoriteDeleteTarget by remember { mutableStateOf<FavoriteQuote?>(null) }
    var favoriteDeleteVisible by remember { mutableStateOf(false) }
    var favoriteDeletePending by remember { mutableStateOf(false) }
    var favoriteClearVisible by remember { mutableStateOf(false) }
    // Deleting an account that wishes still link asks twice: the plain confirmation first, then a
    // second dialog spelling out which contribution is lost. [accountDeletePending] carries the
    // hand-off while the first dialog is still animating away.
    var accountDeleteStep2 by remember { mutableStateOf(false) }
    var accountDeletePending by remember { mutableStateOf(false) }
    var archivingGoal by remember { mutableStateOf<SavingGoal?>(null) }
    var archivingVisible by remember { mutableStateOf(false) }
    var removingGoal by remember { mutableStateOf<SavingGoal?>(null) }
    var removingVisible by remember { mutableStateOf(false) }
    // The restore confirmation explains which deleted accounts no longer contribute.
    var restoringMissingGoal by remember { mutableStateOf<SavingGoal?>(null) }
    var restoringMissingAccounts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var restoringMissingVisible by remember { mutableStateOf(false) }
    // Archives may carry card images and fonts, so the pending import lives in memory rather
    // than in saved instance state; the confirmation still survives normal recomposition.
    var pendingImport by remember { mutableStateOf<BackupPayload?>(null) }
    DisposableEffect(pendingImport) {
        val payload = pendingImport
        onDispose { payload?.close() }
    }
    var cloudSource by remember { mutableStateOf<QuickSync.CloudSource?>(null) }
    var importVisible by rememberSaveable { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    var exportOptionsVisible by remember { mutableStateOf(false) }
    var exportPendingOptions by remember { mutableStateOf<BackupOptions?>(null) }
    var exportPasswordVisible by remember { mutableStateOf(false) }
    var exportPasswordError by remember { mutableStateOf("") }
    var awaitingExport by remember { mutableStateOf<Pair<BackupOptions, String?>?>(null) }
    var passwordRequest by remember { mutableStateOf<BackupPasswordRequest?>(null) }
    var passwordPromptVisible by remember { mutableStateOf(false) }
    var passwordPromptError by remember { mutableStateOf("") }
    var quickSyncConflict by remember { mutableStateOf<WebDavBackup?>(null) }
    var conflictReason by remember { mutableStateOf(CloudConflictReason.UNKNOWN) }
    var quickSyncConflictVisible by remember { mutableStateOf(false) }
    var backupSyncTick by remember { mutableIntStateOf(0) }
    // The banner decimal count is edited in a sheet, so the draft only hits storage on confirm.
    var bannerDecimalsSheet by remember { mutableStateOf(false) }
    val bannerDecimalsDraft = remember { mutableIntStateOf(0) }
    // Account ids a goal card still has to read through the accessibility service, in order. The
    // queue keeps 「更新余额」 on the goal card instead of sending the user to the accounts page.
    var captureQueue by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var captureTotal by rememberSaveable { mutableIntStateOf(0) }
    val pendingBackup = pendingImport?.backup
    // A pending import cleared away (for example after a rejected password flow) closes the
    // confirmation instead of leaving an invisible dialog blocking back navigation.
    LaunchedEffect(importVisible, pendingBackup) {
        if (importVisible && pendingBackup == null) importVisible = false
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(confirmBalanceRequested) {
        if (confirmBalanceRequested) {
            // A goal card's read keeps the user on the home page: the confirmation panel is
            // rendered there too, and the queue continues with the next account after each
            // confirm. Only a read started elsewhere needs the accounts page.
            if (captureQueue.isEmpty()) navigate(1)
            goalEditor = false
            accountEditor = false
            disclosure = false
            deletingGoalVisible = false
            deletingAccountVisible = false
            importVisible = false
            refresh()
            onConfirmationOpened()
        }
    }
    val storedAccounts = remember(revision) { store.accounts() }
    val storedGoals = remember(revision) { store.goals() }
    val favorites = remember(revision) { store.favoriteQuotes() }
    val goalIds = remember(storedGoals) { storedGoals.filterNot { it.archived }.map { it.id } }
    val vaultIds = remember(storedGoals) { storedGoals.filter { it.archived }.map { it.id } }
    val accountIds = remember(storedAccounts) { storedAccounts.map { it.id } }
    val goalSort = remember(goalIds.toSet(), sortDataVersion) {
        SortPageState(goalIds, store.sortSettings(SortList.GOALS))
    }
    val vaultSort = remember(vaultIds.toSet(), sortDataVersion) {
        SortPageState(vaultIds, store.sortSettings(SortList.VAULT))
    }
    val accountSort = remember(accountIds.toSet(), sortDataVersion) {
        SortPageState(accountIds, store.sortSettings(SortList.ACCOUNTS))
    }
    val goalsById = remember(storedGoals) { storedGoals.associateBy { it.id } }
    val accountsById = remember(storedAccounts) { storedAccounts.associateBy { it.id } }
    val goals = remember(goalsById, goalSort.order.value, vaultSort.order.value) {
        (goalSort.order.value + vaultSort.order.value).mapNotNull(goalsById::get)
    }
    val accounts = remember(accountsById, accountSort.order.value) { accountSort.order.value.mapNotNull(accountsById::get) }
    // Tag chips follow the same collation as the sorted lists, so 中文 tags read in pinyin order
    // instead of UTF-16 order.
    val tagOrder = remember(nameCollator) { Comparator<String> { a, b -> nameCollator.compare(a, b) } }
    val allTags = remember(storedGoals, tagOrder) { GoalTags.all(storedGoals, tagOrder) }
    // Accounts keep an independent tag pool, collated the same way so 中文 tags read in pinyin order.
    val allAccountTags = remember(storedAccounts, tagOrder) { AccountTags.all(storedAccounts, tagOrder) }
    // A chip that no card in the current list can match would only ever produce an empty list:
    // the home, vault and statistics rows each get the tags their own cards actually carry.
    val homeTags = remember(allTags, goals) {
        allTags.filter { tag -> goals.any { !it.archived && GoalTags.matches(it, tag) } }
    }
    val vaultTags = remember(allTags, goals) {
        allTags.filter { tag -> goals.any { it.archived && GoalTags.matches(it, tag) } }
    }
    val statsGoalTags = remember(allTags, goals) {
        allTags.filter { tag ->
            goals.any { !it.archived && it.target > 0L && it.accountIds.isNotEmpty() && GoalTags.matches(it, tag) }
        }
    }
    // Every account appears in the statistics account section, so its chip row uses the whole pool.
    val statsAccountTags = allAccountTags
    val goalsInStatsTag = remember(goals, statsGoalTag) {
        statsGoalTag?.let { tag -> goals.filter { GoalTags.matches(it, tag) }.mapTo(HashSet()) { it.id } }
    }
    val accountsInStatsTag = remember(accounts, statsAccountTag) {
        statsAccountTag?.let { tag -> accounts.filter { AccountTags.matches(it, tag) }.mapTo(HashSet()) { it.id } }
    }
    // Deleting the last wish that carried a tag removes it from the chip row; a filter left
    // pointing at it would hide every card and look like an empty list.
    LaunchedEffect(homeTags) {
        if (homeTag != null && homeTag !in homeTags) homeTag = null
    }
    LaunchedEffect(vaultTags) {
        if (vaultTag != null && vaultTag !in vaultTags) vaultTag = null
    }
    LaunchedEffect(statsGoalTags) {
        if (statsGoalTag != null && statsGoalTag !in statsGoalTags) statsGoalTag = null
    }
    LaunchedEffect(allAccountTags) {
        if (accountTag != null && accountTag !in allAccountTags) accountTag = null
        if (statsAccountTag != null && statsAccountTag !in allAccountTags) statsAccountTag = null
    }
    // A milestone notification opens the wish it belongs to; the detail route is a pushed page so
    // back returns to the tab the user came from.
    LaunchedEffect(openGoalRequested) {
        val id = openGoalRequested ?: return@LaunchedEffect
        if (goals.any { it.id == id }) {
            detailGoalId = id
            navigate(18)
        }
        onGoalOpened()
    }
    // The monthly reminder opens the accounts tab instead of the home tab.
    LaunchedEffect(openTabRequested) {
        val tab = openTabRequested ?: return@LaunchedEffect
        navigate(tab)
        onTabOpened()
    }
    // The UI owns the foreground milestone dialog. The background writer only posts system
    // notifications, so a foreground crossing is not announced twice.
    LaunchedEffect(goals, accounts, rates, notificationSettings.goalMilestones) {
        val events = GoalMilestones.observe(context, goals, accounts, rates)
        if (events.isNotEmpty()) milestoneQueue.addAll(events)
    }
    var statsPeriodIndex by rememberSaveable { mutableIntStateOf(0) }
    val statsPeriod = StatsPeriod.entries.getOrElse(statsPeriodIndex) { StatsPeriod.MONTH }
    // The settings page and the lock gate read the same snapshot; a save through [mutate]
    // refreshes the revision and re-reads it.
    val appLockSettings = remember(revision) { store.appLockSettings() }
    // The settings entry names the active unlock method and auto-lock tier instead of repeating a
    // fixed line.
    val appLockEntrySummary = if (!appLockSettings.enabled) null else {
        tr(
            "app_lock.entry_summary",
            tr("app_lock.method_password"),
            autoLockShortLabel(appLockSettings.autoLockSeconds),
        )
    }
    val statsReport = remember(accounts, goals, rates, statsPeriod, selectedTab) {
        SavingsStats.report(accounts, goals, rates, statsPeriod, System.currentTimeMillis())
    }
    // The demo's colour page shows primary container as the badge blue. Both the container and
    // its paired content colour follow the active palette, including Monet dynamic colours.
    val badgeContainer = MiuixTheme.colorScheme.primaryContainer
    val badgeContent = MiuixTheme.colorScheme.onPrimaryContainer
    val accountBadge: (@Composable () -> Unit)? = if (appearance.navBadgeEnabled && accounts.isNotEmpty()) {
        {
            Badge(
                containerColor = badgeContainer,
                contentColor = badgeContent,
            ) { Text(accounts.size.toString()) }
        }
    } else null
    val homeBadge: (@Composable () -> Unit)? = if (appearance.navBadgeEnabled && goalIds.isNotEmpty()) {
        {
            Badge(
                containerColor = badgeContainer,
                contentColor = badgeContent,
            ) { Text(goalIds.size.toString()) }
        }
    } else null
    // Both badges follow the same navigation switch; the settings tab never carries one.
    val navBadges: List<(@Composable () -> Unit)?> = listOf(homeBadge, accountBadge, null, null)
    // Shared by the real bottom bar and the in-page preview.
    val navItems = listOf(
        tr("nav.home") to NavIcons[0],
        tr("account.title") to NavIcons[1],
        tr("nav.statistics") to NavIcons[2],
        tr("settings.title") to NavIcons[3],
    )
    val needsRates = accounts.any { it.currency != CNY } || goals.any { it.currency != CNY }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(exchangeRateRepository, needsRates, lifecycle) {
        if (!needsRates) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                try {
                    val snapshot = withContext(Dispatchers.IO) { exchangeRateRepository.refresh() }
                    rateSnapshot = snapshot
                    rateError = false
                    delay((snapshot.nextUpdate * 1000 - System.currentTimeMillis()).coerceAtLeast(60_000))
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    rateError = true
                    delay(3_600_000)
                }
            }
        }
    }
    val developerMode = remember(revision) { store.developerModeEnabled() }
    val enabled = remember(revision) { readerEnabled() }
    val ledgerReaderApp = remember(revision, enabled) { store.ledgerReaderApp(accessibilityEnabled = enabled) }
    val readerModule = remember(ledgerReaderApp) { LedgerReaderRegistry.moduleFor(ledgerReaderApp) }
    val readerActive = ledgerReaderApp.isEnabled
    val webDavMode = remember(revision) { store.webDavBalanceEnabled() }
    val webDavConnected = remember(revision) { store.webDavConnected() }
    val webDavActive = ledgerReaderApp == LedgerReaderApp.XIAOXING && webDavMode
    val starroadActive = ledgerReaderApp == LedgerReaderApp.STARROAD
    val starroadAutoSync = remember(revision) { store.starroadAutoSync() }
    var starroadInstalled by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle, starroadActive, revision) {
        if (!starroadActive) {
            starroadInstalled = false
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            starroadInstalled = StarroadBalanceReader.isInstalled(context)
        }
    }
    val readBalanceLabel = tr(readerModule.readBalanceLabelKey)
    val editingGoal = goals.firstOrNull { it.id == editingGoalId }
    val editingAccount = accounts.firstOrNull { it.id == editingAccountId }
    val candidate = remember(revision) { store.candidate() }
    val request = remember(revision) { store.request() }
    // Drop a pending read when its two-minute window closes; otherwise the "waiting to read"
    // panel would stay on screen until the next unrelated recomposition.
    LaunchedEffect(request?.expiresAt) {
        val expiresAt = request?.expiresAt ?: return@LaunchedEffect
        val remaining = expiresAt - System.currentTimeMillis()
        if (remaining > 0) delay(remaining)
        val stillExpired = store.request()?.let { it.expiresAt <= System.currentTimeMillis() } == true
        if (stillExpired) {
            runCatching { store.cancelCapture() }
            refresh()
        }
    }
    fun notify(text: String) {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = text,
                withDismissAction = true,
                duration = NoticeDuration,
            )
        }
    }
    /** The plain short notice Miuix's demo uses: no dismiss button, the stock four seconds. */
    fun notifyShort(text: String) {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = text,
                duration = SnackbarDuration.Short,
            )
        }
    }
    // A notice handed over by the activity (e.g. the lock auto-disabled) is shown exactly once.
    LaunchedEffect(pendingNotice) {
        if (pendingNotice != null) {
            notify(pendingNotice)
            onNoticeShown()
        }
    }
    // The font download belongs to a foreground service, so it can finish while any page is up —
    // or while Starwish is in the background. Announce the outcome here, reload the family now
    // that the files exist, and only then clear the shared state so this fires exactly once.
    val fontDownload by FontDownloads.state.collectAsState()
    LaunchedEffect(fontDownload) {
        when (fontDownload) {
            is FontDownloads.State.Done -> {
                refresh()
                notifyShort(tr("theme.font_download_done"))
                FontDownloads.reset()
            }
            is FontDownloads.State.Failed -> {
                // A download that fails off screen still needs a way back to the retry dialog.
                FontDownloads.showDialog()
                notifyShort(tr("theme.font_download_failed"))
            }
            else -> {}
        }
    }
    // Check for a new release every time the app enters the foreground, and surface the dialog
    // from any page. The dialog is auto-opened once per release per process; a replaced release
    // gets a new key from its versionCode/commit and opens again.
    val updateState by AppUpdates.state.collectAsState()
    val updateDownload by AppUpdates.download.collectAsState()
    val pendingUpdateDialog by AppUpdates.dialogRelease.collectAsState()
    var updateDialogTarget by remember { mutableStateOf<AppUpdates.ReleaseInfo?>(null) }
    var updateDialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(versionName, lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            AppUpdates.checkOnOpen(context, versionName, BuildConfig.VERSION_CODE.toLong())
        }
    }
    // Local backups retain their own foreground and settings triggers.
    // Quick sync waits until an app lock is passed so its conflict dialog is never shown locked.
    LaunchedEffect(lifecycle, backupSyncTick, appLocked) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            val localBackedUp = try {
                withContext(Dispatchers.IO) { LocalBackupService.autoBackupIfDue(context, store) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                false
            }
            if (localBackedUp) refresh()
        }
    }
    val syncHome = backStack.lastOrNull() == AppRoute(0) && selectedTab == 0 &&
        pagerState.settledPage == 0 && !appLocked && openTabRequested == null && openGoalRequested == null
    val latestSyncHome by rememberUpdatedState(syncHome)
    LaunchedEffect(lifecycle, syncHome) {
        if (!syncHome) {
            quickSyncConflictVisible = false
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            if (!quickSyncConflictVisible && !backupBusy && !passwordPromptVisible && !importVisible &&
                store.quickSyncEnabled() && store.webDavBackupConfigured()) {
                scope.launch {
                    try {
                        when (val outcome = QuickSync.check(context, store)) {
                            is QuickSyncOutcome.CloudConflict -> {
                                if (!latestSyncHome || backupBusy || passwordPromptVisible || importVisible ||
                                    !store.quickSyncEnabled() || QuickSync.isDeferred(store, outcome.backup)) {
                                    return@launch
                                }
                                conflictReason = outcome.reason
                                quickSyncConflict = outcome.backup
                                quickSyncConflictVisible = true
                            }
                            is QuickSyncOutcome.AutoBackedUp -> refresh()
                            else -> Unit
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        val (key, arg) = backupFailure(error)
                        store.setWebDavBackupFailure(key, arg)
                    }
                }
            }
        }
    }
    LaunchedEffect(pendingUpdateDialog) {
        if (pendingUpdateDialog != null) {
            updateDialogTarget = pendingUpdateDialog
            updateDialogVisible = true
        }
    }
    fun installUpdate() {
        when (AppUpdates.install(context)) {
            AppUpdates.InstallResult.NeedsPermission -> notify(tr("about.update_allow_install"))
            AppUpdates.InstallResult.Missing -> notify(tr("about.update_file_missing"))
            AppUpdates.InstallResult.Failed -> notify(tr("common.operation_failed"))
            AppUpdates.InstallResult.Launched -> Unit
        }
    }
    // A finished download opens the installer once, and only while Starwish is on screen: from the
    // background the system would drop the launch, so the notification carries it instead.
    LaunchedEffect(updateDownload) {
        val foreground = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        when (updateDownload) {
            is AppUpdates.Download.Done -> if (AppUpdates.takeAutoInstall() && foreground) installUpdate()
            is AppUpdates.Download.Failed -> if (foreground) notifyShort(tr("about.update_download_failed"))
            else -> Unit
        }
    }
    // The permission is asked when the download starts: a denial still downloads, the progress
    // notification is simply absent.
    val updateNotificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    fun startUpdateDownload(release: AppUpdates.ReleaseInfo) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            updateNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        AppUpdates.startDownload(context, release)
    }
    fun mutate(block: () -> Unit): Boolean = runCatching { block(); refresh(); true }
        .getOrElse { notify(it.message ?: tr("common.operation_failed")); false }
    fun updateNotificationSettings(value: NotificationSettings) {
        notificationSettings = value
        if (mutate { store.saveNotificationSettings(value) }) {
            NotificationReminders.sync(context, value)
        }
    }
    fun savedQuoteOf(quote: SentenceQuote) = FavoriteQuote(
        text = quote.text,
        author = quote.author,
        source = quote.source,
        translation = quote.translation,
    )
    fun copySavedQuote(quote: FavoriteQuote, scope: FavoriteCopyScope) {
        val attribution = quoteAttribution(quote.author, quote.source,
            showAuthor = quoteStyle.showAuthor, showSource = quoteStyle.showSource,
            chinese = Languages.current.isChinese)
        val text = quote.copyText(scope, attribution)
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(tr("settings.favorite_quotes"), text))
        notifyShort(tr("favorite.copied"))
    }
    fun setSavedQuoteCurrent(quote: FavoriteQuote) {
        val sentence = SentenceQuote(quote.text, quote.author, quote.source, quote.translation)
        if (mutate { store.saveQuote(sentence) }) {
            hitokoto = sentence.text
            quoteAuthor = sentence.author
            quoteSource = sentence.source
            quoteTranslation = sentence.translation
            notifyShort(tr("favorite.set_current_done"))
        }
    }
    val webDav = rememberWebDavSync(store, scope, refresh, ::notify, ::mutate) {
        GoalMilestones.notifyBackground(context, store.goals(), store.accounts(), rates)
    }
    val starroad = rememberStarroadSync(store, scope, ::notify, ::mutate) {
        GoalMilestones.notifyBackground(context, store.goals(), store.accounts(), rates)
    }
    fun invalidateSortUndo() {
        sortUndoJob?.cancel()
        sortUndoJob = null
    }
    fun sortState(list: SortList) = when (list) {
        SortList.GOALS -> goalSort
        SortList.VAULT -> vaultSort
        SortList.ACCOUNTS -> accountSort
    }
    fun sortQueue(list: SortList) = when (list) {
        SortList.GOALS -> goalSortQueue
        SortList.VAULT -> vaultSortQueue
        SortList.ACCOUNTS -> accountSortQueue
    }
    fun storedSortIds(list: SortList) = when (list) {
        SortList.GOALS -> store.goals().filterNot { it.archived }.map { it.id }
        SortList.VAULT -> store.goals().filter { it.archived }.map { it.id }
        SortList.ACCOUNTS -> store.accounts().map { it.id }
    }
    fun persistSortOrder(list: SortList, state: SortPageState, ids: List<String>, settings: SortSettings, immediate: Boolean) {
        val queue = sortQueue(list)
        queue.revision++
        val writeRevision = queue.revision
        queue.submit {
            sortCommitLock.withLock {
                if (writeRevision != queue.revision) return@withLock
                try {
                    withContext(Dispatchers.IO) {
                        if (list == SortList.ACCOUNTS) store.reorderAccounts(ids, settings)
                        else store.reorderGoals(ids, settings, list)
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (writeRevision == queue.revision) {
                        invalidateSortUndo()
                        state.drag.clear()
                        state.order.value = storedSortIds(list)
                        state.settings.value = store.sortSettings(list)
                        notify(error.message ?: tr("common.operation_failed"))
                        refresh()
                    }
                }
            }
        }
        if (immediate) queue.flush()
    }
    fun applySortOrder(state: SortPageState, list: SortList, ids: List<String>, settings: SortSettings) {
        state.drag.clear()
        state.order.value = ids
        state.settings.value = settings
        persistSortOrder(list, state, ids, settings, immediate = true)
    }
    fun saveManualSort(state: SortPageState, list: SortList, ids: List<String>) {
        invalidateSortUndo()
        val settings = SortSettings(manualOrder = ids)
        state.settings.value = settings
        persistSortOrder(list, state, ids, settings, immediate = false)
    }
    fun sortWithUndo(state: SortPageState, list: SortList, next: List<String>, nextSettings: SortSettings) {
        val previous = state.snapshot()
        if (previous.order == next && previous.settings == nextSettings) return
        val queue = sortQueue(list)
        queue.revision++
        queue.cancel()
        invalidateSortUndo()
        applySortOrder(state, list, next, nextSettings)
        sortUndoJob = scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = tr("sort.done"),
                actionLabel = tr("common.undo"),
                withDismissAction = true,
                duration = SnackbarDuration.Custom(5000L),
            )
            if (result == SnackbarResult.ActionPerformed && !state.drag.active &&
                state.snapshot() == SortSnapshot(next, nextSettings)) {
                val liveIds = storedSortIds(list)
                if (liveIds.toSet() == next.toSet()) {
                    applySortOrder(state, list, previous.order, previous.settings)
                }
            }
            sortUndoJob = null
        }
    }
    fun applySortCriterion(list: SortList, index: Int, descending: Boolean) {
        val state = sortState(list)
        val sortingGoals = list != SortList.ACCOUNTS
        val current = state.snapshot().order
        fun <T, K : Comparable<K>> sortKnown(items: List<T>, key: (T) -> K?): List<T> {
            val (known, unknown) = items.map { it to key(it) }.partition { it.second != null }
            val sorted = known.sortedBy { it.second }
            return ((if (descending) sorted.reversed() else sorted) + unknown).map { it.first }
        }
        val sorted = if (sortingGoals) {
            val wishes = current.mapNotNull(goalsById::get)
            when (index) {
                0 -> wishes.sortedWith(goalNameOrder)
                1 -> wishes.sortedBy { it.createdAt }
                2 -> sortKnown(wishes) { rates.convert(it.target, it.currency, CNY) }
                3 -> sortKnown(wishes) { goal ->
                    // Project convention (confirmed): a wish without a target has nothing left to
                    // save, so it sorts alongside fully completed wishes instead of going last.
                    if (goal.target <= 0L) -1.0
                    else goal.convertedSaved(accounts, rates)?.let { -(it.toDouble() / goal.target).coerceIn(0.0, 1.0) }
                }
                4 -> sortKnown(wishes) { goal ->
                    goal.convertedSaved(accounts, rates)?.let {
                        rates.convert((goal.target - it).coerceAtLeast(0L), goal.currency, CNY)
                    }
                }
                6 -> wishes.sortedBy { it.archivedAt }
                else -> wishes.sortedWith(compareBy<SavingGoal> { it.deadline.isEmpty() }.thenBy { it.deadline })
            }.map { it.id }
        } else {
            val linkedAccounts = current.mapNotNull(accountsById::get)
            when (index) {
                0 -> linkedAccounts.sortedWith(accountNameOrder)
                1 -> linkedAccounts.sortedBy { it.createdAt }
                2 -> sortKnown(linkedAccounts) { rates.convert(it.balance, it.currency, CNY) }
                else -> linkedAccounts.sortedByDescending { account -> goals.count { account.id in it.accountIds } }
            }.map { it.id }
        }
        val sortedByRate = if (sortingGoals) index in 2..4 else index == 2
        val next = if (!descending || sortedByRate) sorted else if (sortingGoals && index == 5) {
            val datedCount = sorted.count { goalsById.getValue(it).deadline.isNotEmpty() }
            sorted.take(datedCount).reversed() + sorted.drop(datedCount)
        } else sorted.reversed()
        val settings = SortSettings(index, descending,
            state.settings.value.manualOrder ?: current)
        sortWithUndo(state, list, next, settings)
    }
    fun toggleDescending(list: SortList) {
        val state = sortState(list)
        val criterion = state.settings.value.criterion
        // Direction only applies to a criterion; a hand-made order has no natural reverse.
        if (criterion >= 0) applySortCriterion(list, criterion, !state.settings.value.descending)
    }
    fun restoreManualOrder(list: SortList) {
        val state = sortState(list)
        val manual = state.settings.value.manualOrder ?: return
        val live = state.order.value.toSet()
        val restored = manual.filter { it in live }.distinct() + state.snapshot().order.filterNot { it in manual }
        sortWithUndo(state, list, restored, SortSettings(manualOrder = restored))
    }
    fun reloadAfterImport(payload: BackupPayload) {
        sortDataVersion++
        liquidBarBlurRadius = store.liquidBarBlurRadius()
        val importedQuote = store.savedQuote()
        hitokoto = importedQuote?.text
        quoteAuthor = importedQuote?.author
        quoteSource = importedQuote?.source
        quoteTranslation = importedQuote?.translation
        quoteStyle = store.quoteStyle()
        quoteInteraction = store.quoteInteraction()
        quotePlacement = store.quotePlacement()
        quoteServices = store.quoteServices()
        quoteLanguage = store.quoteLanguage()
        quoteSentenceTypes = store.quoteSentenceTypes()
        quoteChoice = payload.backup.quoteEnabled
        Languages.set(AppLanguage.entries[payload.backup.language])
        notificationSettings = store.notificationSettings()
        NotificationReminders.sync(context, notificationSettings)
        refresh()
    }

    fun showRestoreResult(result: BackupArchive.RestoreResult) {
        notify(buildString {
            append(tr("backup.imported"))
            if (result.attachmentFailures != 0) append(" " ).append(tr("backup.attachments_failed", result.attachmentFailures))
            if (result.pinNeedsSetup) append(" " ).append(tr("backup.pin_setup_again"))
        })
    }

    suspend fun importPayload(payload: BackupPayload, source: QuickSync.CloudSource? = cloudSource): BackupArchive.RestoreResult {
        invalidateSortUndo()
        goalSortQueue.flush()
        vaultSortQueue.flush()
        accountSortQueue.flush()
        val result = sortCommitLock.withLock {
            val restored = QuickSync.applyRestore(store, source) { BackupArchive.applyPayload(context, store, payload) }
            goalSortQueue.revision++
            vaultSortQueue.revision++
            accountSortQueue.revision++
            restored
        }
        WebDavBackupScheduler.ensure(context, store)
        reloadAfterImport(payload)
        return result
    }

    suspend fun submitImportUri(uri: android.net.Uri, password: String?) {
        try {
            val payload = withContext(Dispatchers.IO) {
                LocalBackupService.read(context, uri, password)
            }
            cloudSource = null
            pendingImport = payload
            importVisible = true
            passwordPromptVisible = false
            passwordRequest = null
            passwordPromptError = ""
        } catch (error: CancellationException) {
            throw error
        } catch (_: BackupArchive.BackupPasswordRequiredException) {
            passwordRequest = BackupPasswordRequest.LocalFile(uri)
            passwordPromptError = ""
            passwordPromptVisible = true
        } catch (_: BackupArchive.BackupPasswordException) {
            passwordRequest = BackupPasswordRequest.LocalFile(uri)
            passwordPromptError = if (password == null) "" else tr("backup.password_wrong")
            passwordPromptVisible = true
        } catch (error: Exception) {
            notify(tr("backup.import_failed", error.message ?: tr("backup.error_read")))
            passwordPromptVisible = false
            passwordRequest = null
        }
    }

    suspend fun restoreQuickSync(backup: WebDavBackup, password: String?) {
        try {
            val source = QuickSync.CloudSource(store.backupEndpoint(), backup)
            val payload = com.kelsuita.starswish.sync.WebDavBackupLock.withLock {
                com.kelsuita.starswish.sync.WebDavBackupService(store).restore(backup, password)
            }
            val result = payload.use { importPayload(it, source) }
            quickSyncConflictVisible = false
            quickSyncConflict = null
            passwordPromptVisible = false
            passwordRequest = null
            passwordPromptError = ""
            showRestoreResult(result)
        } catch (error: CancellationException) {
            throw error
        } catch (_: BackupArchive.BackupPasswordRequiredException) {
            passwordRequest = BackupPasswordRequest.CloudBackup(backup)
            passwordPromptError = ""
            quickSyncConflictVisible = false
            passwordPromptVisible = true
        } catch (_: BackupArchive.BackupPasswordException) {
            passwordRequest = BackupPasswordRequest.CloudBackup(backup)
            passwordPromptError = if (password == null) "" else tr("backup.password_wrong")
            quickSyncConflictVisible = false
            passwordPromptVisible = true
        } catch (error: Exception) {
            val (key, arg) = backupFailure(error)
            store.setWebDavBackupFailure(key, arg)
            notify(if (arg == null) tr(key) else tr(key, arg))
            passwordPromptVisible = false
            passwordRequest = null
        }
    }

    fun discardQuickSync() {
        scope.launch {
            backupBusy = true
            try {
                withContext(Dispatchers.IO) { QuickSync.overwriteCloud(store) }
                quickSyncConflictVisible = false
                quickSyncConflict = null
                notify(tr("backup.quick_sync_discarded"))
                refresh()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val (key, arg) = backupFailure(error)
                store.setWebDavBackupFailure(key, arg)
                notify(if (arg == null) tr(key) else tr(key, arg))
            } finally {
                backupBusy = false
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupArchive.MIME_TYPE)) { uri ->
        if (uri != null) scope.launch {
            backupBusy = true
            try {
                val (options, password) = awaitingExport ?: error(tr("backup.error_write"))
                withContext(Dispatchers.IO) {
                    val archive = BackupArchive.createFile(context, store, options, password)
                    try {
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { tr("backup.error_write_selected") }
                            .use { target -> archive.inputStream().use { it.copyTo(target) } }
                    } finally {
                        archive.delete()
                    }
                }
                notify(tr("backup.exported"))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                notify(tr("backup.export_failed", error.message ?: tr("backup.error_write")))
            } finally {
                backupBusy = false
                exportPendingOptions = null
                awaitingExport = null
            }
        } else {
            exportPendingOptions = null
            awaitingExport = null
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            backupBusy = true
            try {
                submitImportUri(uri, null)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                notify(tr("backup.import_failed", error.message ?: tr("backup.error_read")))
            } finally { backupBusy = false }
        }
    }
    fun capture(account: BankAccount) {
        if (account.currency != CNY) { notify(tr("currency.manual_only")); return }
        if (!readerEnabled()) { disclosure = true; return }
        // A single read from the account card replaces any goal-card queue.
        captureQueue = emptyList()
        captureTotal = 0
        if (mutate { store.startCapture(account.id) }) {
            if (!openXiaoxing()) {
                mutate { store.cancelCapture() }
                notify(tr("accessibility.error_xiaoxing_missing"))
            } else notify(tr("accessibility.open_account_page", account.name))
        }
    }
    /** Reads the next queued account; every account needs its own pass through the reader. */
    fun startNextCapture() {
        while (captureQueue.isNotEmpty()) {
            val account = store.accounts().firstOrNull { it.id == captureQueue.first() }
            if (account == null) { captureQueue = captureQueue.drop(1); continue }
            if (!readerEnabled()) { captureQueue = emptyList(); disclosure = true; return }
            if (!mutate { store.startCapture(account.id) }) { captureQueue = emptyList(); return }
            if (!openXiaoxing()) {
                mutate { store.cancelCapture() }
                captureQueue = emptyList()
                notify(tr("accessibility.error_xiaoxing_missing"))
            } else notify(tr("accessibility.open_account_page", account.name))
            return
        }
    }
    /** Confirms the shown candidate and moves on to the next queued account, if any. */
    fun acceptCapturedBalance() {
        if (!mutate { store.acceptCandidate() }) return
        val remaining = captureQueue.drop(1)
        captureQueue = remaining
        if (remaining.isNotEmpty()) {
            startNextCapture()
        } else {
            // The last confirmation ends the read, so no "waiting to read" panel lingers behind it.
            mutate { store.cancelCapture() }
            if (captureTotal > 1) notify(tr("accessibility.queue_done", captureTotal))
        }
    }
    fun cancelCaptureQueue() {
        captureQueue = emptyList()
        captureTotal = 0
    }
    webDav.VaultRefresh(webDavActive, archivingGoal != null)
    starroad.VaultRefresh(starroadActive, archivingGoal != null)
    LaunchedEffect(lifecycle, starroadActive, starroadAutoSync, appLocked) {
        if (!starroadActive || !starroadAutoSync || appLocked) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            starroad.autoSyncForeground()
        }
    }
    /**
     * Refreshes the balances of the accounts linked to [goal] from the same source the account
     * page uses, without leaving the page: Starroad direct provider, Xiaoxing WebDAV, or accessibility.
     */
    fun updateGoalBalances(goal: SavingGoal) {
        if (!readerActive) return
        val linked = store.accounts().filter { it.id in goal.accountIds }
        val ids = linked.filter { webDavActive || starroadActive || it.currency == CNY }.map { it.id }
        // Never let a leftover accessibility queue from an earlier read bleed into this one.
        captureQueue = emptyList()
        captureTotal = 0
        if (ids.isEmpty()) {
            notify(tr(if (linked.isEmpty()) "goal.no_linked_accounts" else "currency.manual_only"))
            return
        }
        if (ids.size != linked.size) notify(tr("currency.manual_only"))
        when {
            starroadActive -> starroad.readAccounts(ids)
            webDavActive -> {
                if (webDavConnected) webDav.readWebDav(ids)
                else webDav.beginWebDavRead(ids)
            }
            else -> {
                captureTotal = ids.size
                captureQueue = ids
                startNextCapture()
            }
        }
    }
    val accent = MiuixTheme.colorScheme.primary
    // Grouped cards use surfaceContainer; surface keeps their boundary visible in
    // the stock palette too (background and surfaceContainer are both white).
    val pageBackground = if (dark && appearance.pureBlackBackground) Color.Black else MiuixTheme.colorScheme.surface
    val backDialogsOpen = goalEditor || accountEditor || disclosure ||
        deletingGoalVisible || deletingAccountVisible || importVisible || bannerDecimalsSheet ||
        archivingVisible || removingVisible || restoringMissingVisible || accountDeleteStep2 ||
        settingsSearchExpanded
    val moreMenuState = remember { MoreMenuState() }
    RootBackCoordinator(
        activity = context as? ComponentActivity,
        appearance = appearance,
        backStackSize = backStack.size,
        backDialogsOpen = backDialogsOpen,
        visibleTab = selectedTab,
        pagerState = pagerState,
        menuOpen = moreMenuState.show,
        onReturnHome = { navigate(0) },
        onPopRoute = ::popRoute,
    )
    // Miuix owns the cross-cutting effect layer: the device screen corner clips the sliding page on
    // a phone, while a wide-shell pane is not a screen edge and keeps square corners. The backdrop
    // fills whatever the scaled-down layers reveal so it reads as the page background.
    val navCornerRadius = rememberSystemScreenCornerRadius()
    val navEffects = remember(wideLayout, navCornerRadius, pageBackground) {
        NavDisplayEffects(
            cornerClipRadius = if (wideLayout) 0.dp else navCornerRadius,
            cornerClipMode = NavCornerClipMode.All,
            backdropColor = pageBackground,
        )
    }
    // Secondary pages keep the rail visible and map back to the tab that owns them, so the
    // window-size change does not introduce a second navigation state. Tab destinations all
    // live in the pager under AppRoute(0), so only a pushed secondary route overrides the tab.
    val topRoute = (backStack.lastOrNull() as? AppRoute)?.page ?: 0
    val railPage = if (backStack.size > 1 && topRoute >= 4) when (topRoute) {
        6 -> 0
        7 -> 1
        9 -> 0
        10 -> 0
        18 -> 0
        20 -> 1
        else -> 3
    } else selectedTab
    val blurActive = appearance.blurEnabled && android.os.Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported()
    val settingsSearchScope = SettingsSearchScope(
        monetEnabled = appearance.monetEnabled,
        monetAvailable = monetSeed != null,
        effectiveKeyColor = appearance.withMonet(appearance.monetEnabled, monetSeed != null).keyColorIndex,
        sdkInt = android.os.Build.VERSION.SDK_INT,
        floatingNavBar = appearance.floatingNavBar,
        predictiveBackEnabled = appearance.predictiveBackEnabled,
        hasBannerGoals = goals.any { !it.archived } || appearance.bannerAllGoals,
        fontSelected = appearance.fontChoice != AppFonts.FOLLOW_SYSTEM,
        quoteEnabled = quoteEnabled,
        showHitokotoTypes = quoteServices.normalized().let { it.all || it.isSelected(QuoteService.HITOKOTO) },
        showQuoteLanguage = quoteServices.normalized().let { it.all || it.isSelected(QuoteService.BEHIND_THE_QUOTES) },
        readerAppEnabled = readerActive,
        webDavReadMode = webDavActive,
        starroadReaderMode = starroadActive,
        monthlyReminder = notificationSettings.monthlyReminder,
        appLockEnabled = appLockSettings.enabled,
        persistUnlocked = appLockSettings.persistUnlocked,
        biometricEnabled = appLockSettings.biometricEnabled,
        developerMode = developerMode,
        liquidBarBlurAvailable = useLiquidBar && !wideLayout && blurActive,
    )
    val modalBackdrop = if (blurActive) rememberLayerBackdrop() else null
    // The pane leaves empty space behind the expanded rail. Record the page color there too.
    val railBackdrop = if (blurActive && useGlassRail) rememberLayerBackdrop(backgroundColor = pageBackground) else null
    Scaffold(containerColor = pageBackground, contentWindowInsets = WindowInsets(0, 0, 0, 0)) {
    CompositionLocalProvider(LocalModalBackdrop provides modalBackdrop, LocalMoreMenu provides moreMenuState) {
    Box(Modifier.fillMaxSize()) menuLayer@{
    Box(Modifier.fillMaxSize().then(if (modalBackdrop != null) Modifier.layerBackdrop(modalBackdrop) else Modifier)) {
    Row(Modifier.fillMaxSize().then(if (railBackdrop != null) Modifier.layerBackdrop(railBackdrop) else Modifier)) {
    if (wideLayout && !useGlassRail) {
        NavigationRail(
            state = railState,
            color = pageBackground,
            showDivider = true,
            expandContentDescription = tr("nav.expand"),
            collapseContentDescription = tr("nav.collapse"),
        ) {
            navItems.forEachIndexed { index, item ->
                NavigationRailItem(
                    selected = railPage == index,
                    onClick = { navigate(index) },
                    icon = item.second,
                    label = item.first,
                    badge = navBadges[index],
                )
            }
        }
    }
    BoxWithConstraints(
        // Route transitions translate/scale the outgoing entry. In the wide shell the rail is a
        // sibling before NavDisplay, so an unclipped outgoing entry would paint over the rail and
        // leave a ghost there until the next full redraw.
        modifier = Modifier.weight(1f).fillMaxHeight()
            // Nothing else paints the pane, so give it the page colour; the top bar and the
            // scrolling content apply their own display-cutout insets.
            .background(pageBackground)
            .clipToBounds(),
    ) {
    // The pane width is measured (rather than derived from the rail constants) so the title can
    // line up with the centred content column even when system insets widen the rail.
    val paneWidth = maxWidth
    // A glass rail overlays the page instead of taking a column of its own, exactly like Miuix's
    // AppPageInsets: the pane keeps the full width so backgrounds, scrolling and page transitions
    // stay edge-to-edge, and the rail's width becomes a content inset instead.
    val railInset = if (useGlassRail) {
        (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * glassRailState.progress
    } else 0.dp
    // The part of the pane that is left for content once the overlaid rail is discounted.
    val contentPaneWidth = (paneWidth - railInset).coerceAtLeast(0.dp)
    val pagerMode = PagerInterceptionMode.entries.getOrElse(appearance.pagerInterceptionMode) {
        PagerInterceptionMode.CrossAxis
    }
    Box(
        Modifier.fillMaxSize(),
    ) {
    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize(),
        onBack = { popRoute() },
        transition = NavTransitions.MiuixDefault,
        effects = navEffects,
    ) {
      // NavDisplay owns both system predictive back and in-content swipe dismissal, including
      // cancellation and settling. The swipe switch is independent of the predictive-back
      // animation, matching KernelSU's two settings. Physical directions are explicit for RTL.
      entry<AppRoute>(
          swipeDismiss = if (!appearance.swipeBackEnabled || navBarInteracting) NavSwipeDirection.None else when {
              layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
              else -> NavSwipeDirection.LeftToRight
          },
      ) { route ->
        val page = if (route.page >= 4) route.page else selectedTab
        // Wide layouts keep the content in a centred 880dp column. TopAppBar already applies the
        // display-cutout inset to itself, so the title gutter only needs the centring offset plus
        // whatever the column adds on top of that cutout. Subtracting the cutout keeps the large
        // title on the same edge as the cards instead of 30dp to their right.
        val cutoutInsets = WindowInsets.displayCutout.asPaddingValues()
        val cutoutStart = cutoutInsets.calculateStartPadding(layoutDirection)
        val cutoutEnd = cutoutInsets.calculateEndPadding(layoutDirection)
        val columnStart = ((contentPaneWidth - 880.dp) * 0.5f).coerceAtLeast(0.dp) + maxOf(32.dp, cutoutStart)
        val barTitlePadding = if (wideLayout) (columnStart - cutoutStart).coerceAtLeast(0.dp)
        else TopAppBarDefaults.TitlePadding
        // A LayerBackdrop has one recording owner. Pager neighbours must not overwrite it.
        val backdrops = List(if (route.page < 4) 4 else 1) {
            if (blurActive) rememberLayerBackdrop(backgroundColor = pageBackground) else null
        }
        // The bottom bar samples the pager's stable parent, not an individual page.
        // A page's layer can be detached during tab animation or a rapid second tap.
        val bottomBackdrop = if (blurActive && !wideLayout && route.page < 4 && !useLiquidBar) {
            rememberLayerBackdrop(backgroundColor = pageBackground)
        } else null
        // The Backdrop implementation needs its own recording owner; the Miuix layers above are not
        // interchangeable with it.
        val liquidBottomBackdrop = if (blurActive && !wideLayout && route.page < 4 && useLiquidBar) {
            rememberLiquidLayerBackdrop {
                drawRect(pageBackground)
                drawContent()
            }
        } else null
        // The stock palette's primary is Miuix blue. In the default theme the selected tab stays
        // neutral instead, so the bottom bar matches the rest of the chrome (this reads as black in
        // the light theme and white in the dark one). Other accents keep colouring the selection.
        // The liquid bar is the exception: its pill refracts a hidden layer tinted with this colour
        // (LiquidBottomTabs), so a neutral tint is indistinguishable from the unselected icons and
        // the selection stops reading as selected. It always carries primary instead.
        val navSelectedColor = if (!appearance.monetEnabled && !useLiquidBar) {
            MiuixTheme.colorScheme.onBackground
        } else accent
        Scaffold(
          bottomBar = {
            val showBottomBar = !wideLayout && page < 4
            if (showBottomBar) {
                StarwishNavigationBar(
                    items = navItems,
                    badges = navBadges,
                    selectedIndex = page,
                    onSelect = { navigate(it) },
                    floating = useFloatingNav,
                    style = appearance.floatingNavBarStyle,
                    selectedColor = navSelectedColor,
                    background = pageBackground,
                    backdrop = bottomBackdrop,
                    liquidBackdrop = liquidBottomBackdrop,
                    isDark = dark,
                    liquidBarBlurRadiusPx = liquidBarBlurRadius.toFloat(),
                    // The liquid indicator is a drag control: without the same gesture lock the
                    // settings preview uses, swipe-dismiss hijacks the drag because the ported
                    // detector never consumes the moves itself.
                    modifier = if (useLiquidBar) {
                        Modifier.lockBarGestures { navBarInteracting = it }
                    } else {
                        Modifier
                    },
                )
            }
          },
          snackbarHost = { SnackbarHost(snackbarHostState) },
          containerColor = pageBackground,
          // Each page's TopAppBar owns the status-bar inset. Do not offset the pager.
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { padding ->
            val settingsDirectoryContent: @Composable ColumnScope.(Int?) -> Unit = { selectedRoute ->
                SettingsPage(
                    versionName = versionName,
                    quoteEnabled = quoteEnabled,
                    quoteText = hitokoto,
                    quoteLoading = quoteLoading,
                    quoteError = quoteError,
                    quoteBold = appearance.boldQuote,
                    quoteStyle = quoteStyle,
                    quoteInteraction = quoteInteraction,
                    quotePlacement = quotePlacement,
                    quoteAuthor = quoteAuthor,
                    quoteSource = quoteSource,
                    quoteTranslation = quoteTranslation,
                    blurEnabled = appearance.blurEnabled,
                    notificationsEnabled = notificationSettings.goalMilestones ||
                        notificationSettings.monthlyReminder ||
                        notificationSettings.updateNotifications,
                    appLockEnabled = appLockSettings.enabled,
                    appLockSummary = appLockEntrySummary,
                    selectedRoute = selectedRoute,
                    onRefreshQuote = { scope.launch { loadQuote() } },
                    onQuoteLongClick = {
                        quoteActionTarget = it
                        quoteActionVisible = true
                    },
                    developerMode = developerMode,
                    onOpenQuote = { navigate(13) },
                    onOpenTheme = { navigate(4) },
                    onOpenBackup = { navigate(5) },
                    onOpenBackupSync = { navigate(22) },
                    onOpenNotifications = { navigate(17) },
                    onOpenAbout = { navigate(16) },
                    onOpenDeveloperOptions = { navigate(8) },
                    onOpenAppLock = { navigate(21) },
                )
            }
            val settingsFavoritesGridContent: LazyGridScope.() -> Unit = {
                if (favorites.isEmpty()) {
                    fullWidthItem(key = "favorites_empty") {
                        EmptyCard(
                            kind = "star",
                            title = tr("favorite.empty_title"),
                            body = tr("favorite.empty_body"),
                            action = tr("favorite.empty_action"),
                            onClick = { navigate(13) },
                        )
                    }
                } else {
                    favoriteQuoteItems(
                        favorites = favorites,
                        style = quoteStyle,
                        bold = appearance.boldQuote,
                        blurEnabled = appearance.blurEnabled,
                        onOpenActions = {
                            favoriteActionTarget = it
                            favoriteActionVisible = true
                        },
                    )
                }
            }
            val settingsDetailContent: @Composable ColumnScope.(
                Int,
                ScrollState,
                Float,
                LayerBackdrop?,
                (Int) -> Unit,
            ) -> Unit = { detailPage, detailScrollState, detailViewportHeight, detailAboutBackdrop, onDetailAboutHeaderHeightChange ->
                when (detailPage) {
                    13 -> QuoteSettingsPage(
                        quoteEnabled = quoteEnabled,
                        quoteText = hitokoto,
                        quoteLoading = quoteLoading,
                        quoteError = quoteError,
                        quoteBold = appearance.boldQuote,
                        quoteStyle = quoteStyle,
                        quoteInteraction = quoteInteraction,
                        quotePlacement = quotePlacement,
                        quoteServices = quoteServices,
                        quoteLanguage = effectiveQuoteLanguage,
                        quoteSentenceTypes = quoteSentenceTypes,
                        quoteAuthor = quoteAuthor,
                        quoteSource = quoteSource,
                        quoteTranslation = quoteTranslation,
                        blurEnabled = appearance.blurEnabled,
                        onRefreshQuote = { scope.launch { loadQuote() } },
                        onQuoteLongClick = {
                            quoteActionTarget = it
                            quoteActionVisible = true
                        },
                        favoriteCount = favorites.size,
                        onOpenFavorites = { navigate(15) },
                        onQuoteServicesChange = { value ->
                            val normalized = value.normalized()
                            mutate {
                                store.saveQuoteServices(normalized)
                                quoteServices = normalized
                            }
                            if (hitokoto == null) scope.launch { loadQuote() }
                        },
                        onQuoteLanguageChange = { value ->
                            mutate {
                                store.saveQuoteLanguage(value)
                                quoteLanguage = value
                            }
                        },
                        onQuoteSentenceTypesChange = { value ->
                            mutate {
                                val normalized = value.normalized()
                                store.saveQuoteSentenceTypes(normalized)
                                quoteSentenceTypes = normalized
                            }
                        },
                        onQuoteEnabledChange = { value ->
                            mutate {
                                store.saveQuoteEnabled(value)
                                quoteChoice = value
                            }
                        },
                        onQuoteBoldChange = { value ->
                            mutate {
                                store.saveAppearance(store.appearance().copy(boldSingleWeightQuote = value))
                            }
                        },
                        onQuoteStyleChange = { value ->
                            mutate {
                                store.saveQuoteStyle(value)
                                quoteStyle = value.normalized()
                            }
                        },
                        onQuoteInteractionChange = { value ->
                            mutate {
                                store.saveQuoteInteraction(value)
                                quoteInteraction = value
                            }
                        },
                        onQuotePlacementChange = { value ->
                            mutate {
                                store.saveQuotePlacement(value)
                                quotePlacement = value.normalized()
                            }
                        },
                    )
                    4 -> ThemeSettingsPage(
                        appearance = appearance,
                        goals = goals,
                        wideLayout = wideLayout,
                        dark = dark,
                        monetAvailable = monetSeed != null,
                        bannerDecimalsVisible = bannerDecimalsSheet,
                        draft = bannerDecimalsDraft,
                        onUpdateAppearance = { transform ->
                            mutate { store.saveAppearance(store.appearance().transform()) }
                        },
                        onOpenBannerDecimals = {
                            bannerDecimalsDraft.intValue = appearance.bannerDecimals
                            bannerDecimalsSheet = true
                        },
                        onDismissBannerDecimals = { bannerDecimalsSheet = false },
                        onConfirmBannerDecimals = { value ->
                            mutate { store.saveAppearance(store.appearance().copy(bannerDecimals = value)) }
                            bannerDecimalsSheet = false
                        },
                        onOpenFont = { navigate(11) },
                        onOpenNavigation = { navigate(12) },
                        onNotice = ::notifyShort,
                    )
                    17 -> NotificationSettingsPage(
                        settings = notificationSettings,
                        onSettingsChange = ::updateNotificationSettings,
                        onNotice = ::notifyShort,
                    )
                    21 -> {
                        val bootCount = {
                            runCatching {
                                android.provider.Settings.Global.getInt(
                                    context.contentResolver,
                                    android.provider.Settings.Global.BOOT_COUNT,
                                    -1,
                                )
                            }.getOrDefault(-1)
                        }
                        AppLockSettingsPage(
                            settings = appLockSettings,
                            biometricAvailable = com.kelsuita.starswish.data.Biometrics.isAvailable(context),
                            onEnabledChange = { enabled, pinVerified ->
                                mutate {
                                    check(
                                        store.setAppLockEnabled(
                                            enabled = enabled,
                                            bootCount = bootCount(),
                                            markPinVerified = pinVerified,
                                        ),
                                    ) { tr("app_lock.save_failed") }
                                }
                            },
                            onAutoLockChange = { seconds -> mutate { store.setAppLockAutoLockSeconds(seconds) } },
                            onLockOnScreenOffChange = { lock -> mutate { store.setAppLockLockOnScreenOff(lock) } },
                            onPersistUnlockedChange = { persist ->
                                mutate {
                                    store.setAppLockPersistUnlocked(persist)
                                    if (persist && store.appLockSettings().enabled) store.markAppLockUnlocked(bootCount())
                                }
                            },
                            onLockAfterRebootChange = { lock -> mutate { store.setAppLockLockAfterReboot(lock) } },
                            onBiometricEnabledChange = { enabled -> mutate { store.setAppLockBiometricEnabled(enabled) } },
                            onBiometricRequireConfirmationChange = { require ->
                                mutate { store.setAppLockBiometricRequireConfirmation(require) }
                            },
                            onBiometricTimeoutChange = { seconds -> mutate { store.setAppLockBiometricTimeoutSeconds(seconds) } },
                            onAutoUnlockBiometricChange = { enabled ->
                                mutate { store.setAppLockAutoUnlockBiometric(enabled) }
                            },
                            onSavePin = { pin, enableLock ->
                                val currentBootCount = bootCount()
                                val saved = runCatching {
                                    withContext(Dispatchers.Default) {
                                        val digest = store.computeAppLockPinDigest(pin)
                                        withContext(Dispatchers.IO) {
                                            store.saveAppLockPinDigest(
                                                digest = digest,
                                                length = pin.length,
                                                enableLock = enableLock,
                                                bootCount = currentBootCount,
                                            )
                                        }
                                    }
                                }.getOrElse { error ->
                                    if (error is CancellationException) throw error
                                    false
                                }
                                if (saved) refresh()
                                saved
                            },
                            onCheckPin = { pin -> store.checkAppLockPin(pin) },
                            onLockNow = onLockNow,
                            allowScreenshots = appLockSettings.allowScreenshots,
                            onAllowScreenshotsChange = { allow -> mutate { store.setAppLockAllowScreenshots(allow) } },
                            onNotice = ::notifyShort,
                            onOpenBackup = { navigate(5) },
                        )
                    }
                    12 -> NavigationSettingsPage(
                        appearance = appearance,
                        navItems = navItems,
                        navBadges = navBadges,
                        navSelectedColor = navSelectedColor,
                        pageBackground = pageBackground,
                        blurActive = blurActive,
                        dark = dark,
                        liquidBarBlurRadius = liquidBarBlurRadius,
                        onPreviewInteractingChange = { navBarInteracting = it },
                        onUpdateAppearance = { transform ->
                            mutate { store.saveAppearance(store.appearance().transform()) }
                        },
                    )
                    11 -> FontSettingsPage(
                        appearance = appearance,
                        onUpdateAppearance = { transform ->
                            mutate { store.saveAppearance(store.appearance().transform()) }
                        },
                        onNotice = ::notifyShort,
                    )
                    5 -> BackupPage(
                        busy = backupBusy,
                        onExport = {
                            if (!backupBusy) {
                                exportPasswordError = ""
                                exportOptionsVisible = true
                            }
                        },
                        onImport = {
                            importLauncher.launch(
                                arrayOf(BackupArchive.MIME_TYPE, "application/json", "application/octet-stream", "text/*"),
                            )
                        },
                    )
                    19 -> WebDavBackupPage(
                        store = store,
                        onRestoreBackup = { payload, file ->
                            cloudSource = QuickSync.CloudSource(store.backupEndpoint(), file)
                            pendingImport = payload
                            importVisible = true
                        },
                        onNotice = ::notifyShort,
                        onSettingsChanged = { backupSyncTick++ },
                    )
                    22 -> BackupSyncPage(
                        readerApp = ledgerReaderApp,
                        webDavMode = webDavMode,
                        webDavConnected = webDavConnected,
                        starroadAutoSync = starroadAutoSync,
                        webDavBackupConfigured = store.webDavBackupConfigured(),
                        webDavBackupLastAt = store.webDavBackupLastAt(),
                        localBackupConfigured = store.localBackupTreeUri().isNotBlank(),
                        localBackupLastAt = store.localBackupLastAt(),
                        onReaderAppChange = { app ->
                            if (app != LedgerReaderApp.XIAOXING) cancelCaptureQueue()
                            if (app != LedgerReaderApp.STARROAD) starroad.cancelActiveRead()
                            mutate {
                                store.setLedgerReaderApp(app)
                                if (app != LedgerReaderApp.XIAOXING) {
                                    store.clearCandidate()
                                    store.cancelCapture()
                                }
                            }
                        },
                        onWebDavModeChange = { value -> mutate { store.setWebDavBalanceEnabled(value) } },
                        onConfigureWebDav = { webDav.beginWebDavRead() },
                        onStarroadAutoSyncChange = { value -> mutate { store.setStarroadAutoSync(value) } },
                        onOpenWebDavBackup = { navigate(19) },
                        onOpenLocalBackup = { navigate(23) },
                    )
                    23 -> LocalBackupPage(
                        store = store,
                        onImportPayload = { payload ->
                            cloudSource = null
                            pendingImport = payload
                            importVisible = true
                        },
                        onNotice = ::notifyShort,
                        onSettingsChanged = { backupSyncTick++ },
                    )
                    16 -> AboutPage(
                        versionName = versionName,
                        updateState = updateState,
                        updateDownload = updateDownload,
                        onCheckUpdate = {
                            if (updateDownload !is AppUpdates.Download.Idle || updateState is AppUpdates.State.Available) {
                                AppUpdates.reopenDialog()
                            } else {
                                AppUpdates.checkManually(
                                    currentVersionName = versionName,
                                    currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
                                    onUpToDate = { notifyShort(tr("about.update_latest")) },
                                    onFailed = { notifyShort(tr("about.update_failed")) },
                                )
                            }
                        },
                        scrollState = detailScrollState,
                        viewportHeight = detailViewportHeight,
                        titleBackdrop = detailAboutBackdrop,
                        onHeaderHeightChange = onDetailAboutHeaderHeightChange,
                        onIconClick = {
                            aboutIconTaps++
                            if (aboutIconTaps >= 10 && !store.developerModeEnabled()) {
                                aboutIconTaps = 0
                                if (mutate { store.setDeveloperMode(true) }) notify(tr("webdav.developer_enabled"))
                            }
                        },
                        onLanguageChange = { value ->
                            mutate {
                                store.saveLanguage(value)
                                Languages.set(AppLanguage.entries[value])
                            }
                        },
                        onOpenContributors = { navigate(24) },
                        onOpenCredits = { navigate(14) },
                    )
                    24 -> ContributorsPage()
                    14 -> CreditsPage()
                    8 -> DeveloperOptionsPage(
                        developerMode = developerMode,
                        liquidBarBlurEnabled = useLiquidBar && !wideLayout && blurActive,
                        liquidBarBlurRadius = liquidBarBlurRadius,
                        onDeveloperModeChange = { value ->
                            if (!value) {
                                liquidBarBlurRadius = com.kelsuita.starswish.data.LIQUID_BAR_BLUR_DEFAULT_PX
                                if (wideLayout && 8 in settingsPaneStack) {
                                    settingsPaneStack = listOf(4)
                                }
                            }
                            mutate {
                                store.setDeveloperMode(value)
                                if (!value) store.resetDeveloperOptions()
                            }
                        },
                        onLiquidBarBlurRadiusChange = { liquidBarBlurRadius = it },
                        onLiquidBarBlurRadiusChangeFinished = { store.setLiquidBarBlurRadius(liquidBarBlurRadius) },
                    )
                }
            }
            val pageContent: @Composable (Int) -> Unit = { displayedPage ->
        if (wideLayout && displayedPage == 3) {
            TabletSettingsScreen(
                paneStack = settingsPaneStack,
                outerPadding = padding,
                railInset = railInset,
                contentPaneWidth = contentPaneWidth,
                cutoutStart = cutoutStart,
                cutoutEnd = cutoutEnd,
                useGlassRail = useGlassRail,
                glassRailExpanded = glassRailState.expanded,
                glassRailProgress = glassRailState.progress,
                glassRailCollapsedWidth = glassRailState.collapsedWidth,
                glassRailCollapsedStart = glassRailState.collapsedStart,
                pageBackground = pageBackground,
                blurActive = blurActive,
                dynamicBackground = appearance.blurEnabled,
                dark = dark,
                navBarInteracting = navBarInteracting,
                paneBackEnabled = selectedTab == 3 && backStack.size == 1 && settingsPaneStack.size > 1,
                hasFavoriteQuotes = favorites.isNotEmpty(),
                quoteLoading = quoteLoading,
                onRefreshQuote = { scope.launch { loadQuote() } },
                onClearFavorites = { favoriteClearVisible = true },
                onPopRight = {
                    if (settingsPaneStack.size > 1) settingsPaneStack = settingsPaneStack.dropLast(1)
                },
                onOpenSearch = { settingsSearchExpanded = true },
                directoryContent = settingsDirectoryContent,
                favoritesGridContent = settingsFavoritesGridContent,
                detailContent = settingsDetailContent,
            )
        } else {
        val backdrop = backdrops[if (route.page < 4) displayedPage else 0]
        val contentScrollBehavior = MiuixScrollBehavior()
        val topBarScrollState = contentScrollBehavior.state
        val usesLazyList = displayedPage == 0 || displayedPage == 1 || displayedPage == 2 ||
            displayedPage == 9 || displayedPage == 15
        val listState = if (usesLazyList) key(displayedPage) { rememberLazyGridState() } else null
        val pageScrollState = key(displayedPage) { rememberScrollState() }
        val hasTopBarMenu = displayedPage in 6..7 || displayedPage in 9..10 ||
            (displayedPage == 15 && favorites.isNotEmpty()) ||
            (displayedPage == 18 && goals.any { it.id == detailGoalId }) ||
            (displayedPage == 20 && accounts.any { it.id == detailAccountId })
        val contentUnderTopBar by remember(listState, pageScrollState, topBarScrollState, hasTopBarMenu) {
            derivedStateOf {
                val scrolled = listState?.canScrollBackward ?: pageScrollState.canScrollBackward
                // Short vault and sort lists can collapse the header without scrolling any rows.
                scrolled || topBarScrollState.overscrollOffset < -1f ||
                    (hasTopBarMenu && topBarScrollState.collapsedFraction > 0f)
            }
        }
        // The About page's bar title stays hidden while the big icon/name header is in view,
        // matching the demo's About screen, and fades in once the header has scrolled away.
        val density = LocalDensity.current
        // The fade follows the scroll itself rather than a timer: a fling back to the top used to
        // cross the threshold and then fade out over 200 ms, which flashed the large "关于" as the
        // bar expanded. Following the scroll makes the title and the origin bar leave exactly with
        // the gesture, with no trail behind it.
        val aboutTitleAlpha by remember(displayedPage, pageScrollState, density) {
            derivedStateOf {
                val start = with(density) { 144.dp.roundToPx() }
                val fade = with(density) { 48.dp.roundToPx() }
                ((pageScrollState.value - start).toFloat() / fade).coerceIn(0f, 1f)
            }
        }
        val onOverscrollChanged: (Float) -> Unit = remember(topBarScrollState) {
            { topBarScrollState.overscrollOffset = it }
        }
        var viewportTop by remember { mutableFloatStateOf(0f) }
        var viewportHeight by remember { mutableFloatStateOf(0f) }
        // The header height drives both the About page's fade pace and the background fade.
        var aboutHeaderHeight by remember { mutableIntStateOf(0) }
        // The About page carries the demo's OS3 background. Only the platform decides whether it
        // can be drawn; the 模糊与动态效果 toggle starts and stops its animation, as in the demo,
        // so the gradient stays as a still image when the toggle is off.
        val aboutEffectActive = displayedPage == 16 &&
            android.os.Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported()
        // The About page keeps the demo's full-viewport tail, so its scroll range always runs past
        // this distance and the fade can reach zero. On a tall portrait window the trimmed tail
        // used to stop a few pixels short, which left the fade at 0.5% and the origin bar
        // transparent for good; the bar could then only be seen on a wide window.
        val aboutFadeDistance = aboutHeaderHeight + with(density) { 126.dp.roundToPx() }
        val aboutGradientGone by remember(pageScrollState, aboutFadeDistance) {
            derivedStateOf { aboutFadeDistance > 0 && pageScrollState.value >= aboutFadeDistance }
        }
        Scaffold(topBar = {
                StarwishTopAppBar(
                    glass = blurActive,
                    pageBackground = when {
                        !aboutEffectActive || blurActive -> pageBackground
                        aboutGradientGone -> MiuixTheme.colorScheme.surface
                        else -> Color.Transparent
                    },
                    title = when (displayedPage) { 0 -> tr("app.name"); 1 -> tr("account.title"); 2 -> tr("stats.title"); 3 -> tr("settings.title"); 4 -> tr("theme.title"); 5 -> tr("settings.import_export"); 19 -> tr("backup.webdav_title"); 6 -> tr("sort.goals_title"); 7 -> tr("sort.accounts_title"); 8 -> tr("settings.developer_options"); 9 -> tr("vault.title"); 10 -> tr("vault.sort_title"); 11 -> tr("theme.font"); 12 -> tr("settings.navigation"); 13 -> tr("settings.quote"); 14 -> tr("about.credits"); 24 -> tr("about.contributors"); 15 -> tr("settings.favorite_quotes"); 17 -> tr("notify.title"); 18 -> goals.firstOrNull { it.id == detailGoalId }?.title ?: tr("goal.detail_title"); 20 -> accounts.firstOrNull { it.id == detailAccountId }?.name ?: tr("account.detail_title"); 21 -> tr("settings.security_privacy"); 22 -> tr("settings.backup_sync"); 23 -> tr("backup.local_title"); else -> tr("about.title") },
                    subtitle = "",
                    // Miuix's AdaptiveTopAppBar collapses on narrow windows; About is the one
                    // page that always keeps its compact bar because its own hero header is large.
                    expandable = displayedPage != 16 && !wideLayout,
                    backdrop = backdrop,
                    isContentScrolled = contentUnderTopBar,
                    progressiveBlur = backdrop != null,
                    bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
                    scrollBehavior = contentScrollBehavior,
                    titleAlpha = {
                        val base = if (useGlassRail) glassRailState.progress else 1f
                        if (displayedPage == 16) base * aboutTitleAlpha else base
                    },
                    centerObstructionStart = if (useGlassRail && !glassRailState.expanded && glassRailState.collapsedWidth > 0.dp) {
                        glassRailState.collapsedStart
                    } else Dp.Unspecified,
                    // The bar spans the whole pane, so its content clears an expanded glass rail the
                    // same way the page content does: the start gutter grows by the overlay width
                    // while the end gutter stays put, which keeps the title centred on the space
                    // left beside the rail (Miuix's AdaptiveTopAppBar insets its bar content too).
                    contentModifier = Modifier.padding(
                        start = railInset + (barTitlePadding - TopAppBarDefaults.TitlePadding).coerceAtLeast(0.dp),
                        end = (barTitlePadding - TopAppBarDefaults.TitlePadding).coerceAtLeast(0.dp),
                    ),
                    bottomContent = {
                        if (displayedPage == 1 || displayedPage == 9) {
                            // Unlike TopAppBar.subtitle, this caption does not reappear below the small title.
                            // On wide windows the bar spans the whole pane, so centre the caption on the
                            // same 880dp column as the cards to keep its left edge aligned with them.
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.then(if (wideLayout) Modifier.widthIn(max = 880.dp) else Modifier)
                                    .fillMaxWidth()) {
                                        Box(Modifier.layout { measurable, constraints ->
                                            val placeable = measurable.measure(constraints)
                                            val scrollFraction = contentScrollBehavior.state.collapsedFraction.coerceIn(0f, 1f)
                                            val visibleHeight = (placeable.height * (1f - scrollFraction)).toInt()
                                            layout(placeable.width, visibleHeight) { placeable.placeRelative(0, 0) }
                                        }.clipToBounds()) {
                                        val side = if (wideLayout) barTitlePadding else TopAppBarDefaults.TitlePadding
                                        val caption = when {
                                            displayedPage == 9 -> if (goals.none { it.archived }) tr("vault.empty") else null
                                            else -> null
                                        }
                                        if (caption != null) Text(caption,
                                            modifier = Modifier.fillMaxWidth()
                                                .padding(start = side, end = side, bottom = 8.dp),
                                            maxLines = 2,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    }
                                }
                            }
                        }
                    },
                actions = {
                    if (displayedPage == 6 || displayedPage == 7 || displayedPage == 10) {
                        val list = when (displayedPage) {
                            6 -> SortList.GOALS
                            10 -> SortList.VAULT
                            else -> SortList.ACCOUNTS
                        }
                        val state = sortState(list)
                        val (criterion, descending, manualOrder) =
                            state.settings.value
                        val criteria = when {
                            // Vault cards are always complete, and 剩余金额 says nothing there.
                            displayedPage == 10 -> listOf(
                                tr("sort.name") to 0, tr("sort.time") to 1, tr("sort.price") to 2,
                                tr("sort.deadline") to 5, tr("sort.achieved") to 6,
                            )
                            list == SortList.GOALS -> listOf(
                                tr("sort.name") to 0, tr("sort.time") to 1, tr("sort.price") to 2,
                                tr("sort.progress") to 3, tr("sort.remaining") to 4, tr("sort.deadline") to 5,
                            )
                            else -> listOf(
                                tr("sort.name") to 0, tr("sort.time") to 1,
                                tr("sort.balance") to 2, tr("sort.links") to 3,
                            )
                        }
                        // The menu fits seven rows, so direction is shown on the active criterion
                        // (tap it again to flip) instead of costing an eighth row.
                        val sortEntry = DropdownEntry(criteria.map { (label, index) ->
                            DropdownItem(
                                if (criterion == index) "$label ${if (descending) "↓" else "↑"}" else label,
                                selected = criterion == index,
                                onClick = {
                                    val latest = state.settings.value
                                    if (latest.criterion == index) toggleDescending(list)
                                    else applySortCriterion(list, index, latest.descending)
                                })
                        })
                        val orderEntry = DropdownEntry(listOfNotNull(
                            manualOrder?.takeIf { criterion >= 0 }?.let {
                                DropdownItem(tr("sort.custom"), onClick = { restoreManualOrder(list) })
                            },
                        ))
                        MoreMenu(
                            description = tr("sort.menu"),
                            entries = listOfNotNull(sortEntry, orderEntry.takeIf { it.items.isNotEmpty() }),
                            glassButton = blurActive,
                            floating = blurActive && contentUnderTopBar,
                        )
                    }
                    if (displayedPage == 9) {
                        MoreMenu(
                            description = tr("vault.menu"),
                            entries = buildList {
                                add(DropdownEntry(listOf(DropdownItem(tr("sort.title"), onClick = { navigate(10) }))))
                                if (vaultTags.isNotEmpty()) {
                                    add(DropdownEntry(
                                        listOf(DropdownItem(tr("tag.filter_all"), selected = vaultTag == null,
                                            onClick = { vaultTag = null })) +
                                            vaultTags.map { tag ->
                                                DropdownItem(tag, selected = tag == vaultTag, onClick = { vaultTag = tag })
                                            }
                                    ))
                                }
                            },
                            glassButton = blurActive,
                            floating = blurActive && contentUnderTopBar,
                        )
                    }
                    if (displayedPage == 13) {
                        val refreshDescription = tr("common.refresh")
                        val refreshContent: @Composable () -> Unit = {
                            Icon(iconRefresh, contentDescription = refreshDescription,
                                modifier = Modifier.size(28.dp))
                        }
                        // loadQuote carries no re-entry guard, so a second tap while a fetch is
                        // still in flight must not start another one.
                        val refresh: () -> Unit = { if (!quoteLoading) scope.launch { loadQuote() } }
                        if (blurActive) GlassIconButton(onClick = refresh, content = refreshContent)
                        else IconButton(onClick = refresh, content = refreshContent)
                    }
                    if (displayedPage == 15 && favorites.isNotEmpty()) {
                        MoreMenu(
                            description = tr("favorite.menu"),
                            entries = listOf(DropdownEntry(listOf(
                                DropdownItem(tr("favorite.clear_all"), onClick = { favoriteClearVisible = true }),
                            ))),
                            glassButton = blurActive,
                            floating = blurActive && contentUnderTopBar,
                        )
                    }
                    if (displayedPage == 18) {
                        goals.firstOrNull { it.id == detailGoalId }?.let { detailGoal ->
                            val detailActions = buildList {
                                if (!detailGoal.archived) {
                                    add(DropdownItem(tr("common.edit"), onClick = {
                                        editingGoalId = detailGoal.id
                                        goalEditor = true
                                    }))
                                }
                                add(DropdownItem(tr("common.delete"), onClick = {
                                    deletingGoal = detailGoal
                                    deletingGoalVisible = true
                                }))
                            }
                            MoreMenu(
                                description = tr("goal.menu"),
                                entries = listOf(DropdownEntry(detailActions)),
                                glassButton = blurActive,
                                floating = blurActive && contentUnderTopBar,
                            )
                        }
                    }
                    if (displayedPage == 20) {
                        accounts.firstOrNull { it.id == detailAccountId }?.let { detailAccount ->
                            MoreMenu(
                                description = tr("account.menu"),
                                entries = listOf(DropdownEntry(listOf(
                                    DropdownItem(tr("common.edit"), onClick = {
                                        editingAccountId = detailAccount.id
                                        accountEditor = true
                                    }),
                                    DropdownItem(tr("common.delete"), onClick = {
                                        deletingAccount = detailAccount
                                        deletingAccountVisible = true
                                    }),
                                ))),
                                glassButton = blurActive,
                                floating = blurActive && contentUnderTopBar,
                            )
                        }
                    }
                    if (displayedPage == 3) {
                        val searchDescription = tr("settings.search_placeholder")
                        val searchContent: @Composable () -> Unit = {
                            Icon(iconSearch, contentDescription = searchDescription, modifier = Modifier.size(28.dp))
                        }
                        val openSearch: () -> Unit = { settingsSearchExpanded = true }
                        if (blurActive) GlassIconButton(onClick = openSearch, content = searchContent)
                        else IconButton(onClick = openSearch, content = searchContent)
                    }
                },
                navigationIcon = {
                    if (displayedPage >= 4) {
                        val backDescription = if (displayedPage == 6 || displayedPage == 9 || displayedPage == 18) tr("common.back_to_goals")
                            else if (displayedPage == 10) tr("vault.back")
                            else if (displayedPage == 7 || displayedPage == 20) tr("common.back_to_accounts")
                            else if (displayedPage == 11 || displayedPage == 12) tr("common.back_to_theme")
                            else if (displayedPage == 14 || displayedPage == 24) tr("common.back_to_about")
                            else if (displayedPage == 15) tr("common.back_to_quote")
                            else if (displayedPage == 19 || displayedPage == 23) tr("common.back_to_backup_sync")
                            else tr("common.back_to_settings")
                        val backContent: @Composable () -> Unit = {
                            Icon(iconBack, contentDescription = backDescription, modifier = Modifier.size(28.dp))
                        }
                        if (blurActive) GlassIconButton(onClick = { popRoute() }, content = backContent)
                        else IconButton(onClick = { popRoute() }, content = backContent)
                    }
                })
        }, containerColor = pageBackground) { pagePadding ->
        // The wide layout pins content to an 880dp column, so it cannot use the page scaffold's
        // insets, yet a landscape camera cutout still occupies one edge. Take the largest of the
        // base margin, the scaffold inset and the cutout: the cutout is then applied exactly once
        // and the content never slides under the camera.
        val baseSide = if (wideLayout) 32.dp else 12.dp
        // The page itself stays edge-to-edge so it can scroll and slide past an expanded glass
        // rail; the centred 880dp column is produced by this padding instead of by narrowing the
        // scrollable, which keeps the cards exactly where they sat when the rail took a column.
        val columnGutter = ((contentPaneWidth - 880.dp) * 0.5f).coerceAtLeast(0.dp)
        val sideStart = railInset + columnGutter +
            maxOf(baseSide, pagePadding.calculateStartPadding(layoutDirection), cutoutStart)
        val sideEnd = columnGutter +
            maxOf(baseSide, pagePadding.calculateEndPadding(layoutDirection), cutoutEnd)
        Box(Modifier.fillMaxSize().onGloballyPositioned {
            viewportTop = it.positionInWindow().y
            viewportHeight = it.size.height.toFloat()
        }) {
        Box(Modifier.fillMaxSize()
            .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
        // The About page carries the demo's OS3 animated background. It sits behind the scrolling
        // page so it stays pinned while the header fades out, and fades with the same scroll
        // distance as the header. Without shader support the page keeps the plain surface.
        // The demo's headline samples its own background through a backdrop layer, which is what
        // gives it the chromatic blur; sampling the whole page would include the headline itself.
        val aboutBackdrop = if (aboutEffectActive && blurActive) {
            rememberLayerBackdrop(backgroundColor = pageBackground)
        } else null
        if (aboutEffectActive) {
            AboutBackground(
                dynamicBackground = appearance.blurEnabled,
                isDarkTheme = dark,
                isWide = wideLayout,
                surface = pageBackground,
                alpha = {
                    if (aboutFadeDistance <= 0) 1f
                    else 1f - (pageScrollState.value.toFloat() / aboutFadeDistance).coerceIn(0f, 1f)
                },
                modifier = if (aboutBackdrop != null) Modifier.layerBackdrop(aboutBackdrop)
                    else Modifier,
            )
        }
        // A balance read can start from a goal card, so its status and confirmation are shared by
        // the home page and the accounts page instead of living only where the read used to start.
        // The lazy lists need to know beforehand whether the panel draws anything: an empty item
        // would still take its arrangement spacing.
        val captureStatusShown = ledgerReaderApp == LedgerReaderApp.XIAOXING && (candidate != null ||
            (!webDavActive && request != null && request.expiresAt > System.currentTimeMillis()))
        val captureStatus: @Composable () -> Unit = {
            BalanceCaptureStatus(
                candidate = candidate, accounts = accounts,
                request = if (webDavActive) null else request,
                captureTotal = captureTotal, queuedCount = captureQueue.size,
                onIgnore = { cancelCaptureQueue(); mutate { store.clearCandidate() } },
                onConfirm = ::acceptCapturedBalance,
                onCancelRead = { cancelCaptureQueue(); mutate { store.cancelCapture() } },
            )
        }
        // Full pane width: the glass rail is an overlay, so the scrollable must be able to run
        // under it. sideStart/sideEnd carry the rail inset and the wide column centring.
        val pageModifier = Modifier.fillMaxSize()
            .background(if (aboutEffectActive) Color.Transparent else pageBackground)
            .scrollEndHaptic()
            .overScrollVertical(onOffsetChanged = onOverscrollChanged)
            .nestedScroll(contentScrollBehavior.nestedScrollConnection)
        // The scrollbar track skips the same header/footer gutters the content padding uses.
        val scrollTrackPadding = PaddingValues(start = sideStart, end = sideEnd,
            top = pagePadding.calculateTopPadding(),
            bottom = maxOf(padding.calculateBottomPadding(), pagePadding.calculateBottomPadding()))
        val gridColumns = when (displayedPage) {
            0, 9 -> if (goalGrid) 2 else 1
            2, 15 -> 1
            else -> if (accountGrid) 2 else 1
        }
        val scrollAdapter = if (listState != null) rememberStableScrollBarAdapter(listState, gridColumns)
            else rememberScrollBarAdapter(pageScrollState)
        // The three card pages can hold 100 wishes or 50 accounts, so they build only the rows that
        // fit on screen. The other pages are short forms, and the sort pages keep the shared
        // ScrollState because their drag maths is expressed in scroll offsets.
        if (listState != null) {
            // The card pages are a grid with a variable column count instead of a list:
            // one column in portrait, two on wide windows. Each card stays one grid item,
            // so its delete animation also works in the two-column layout.
            LazyVerticalGrid(columns = GridCells.Fixed(gridColumns), modifier = pageModifier, state = listState,
                contentPadding = scrollTrackPadding,
                overscrollEffect = null,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fullWidthItem { Spacer(Modifier.height(2.dp)) }
                when (displayedPage) {
                    2 -> statisticsPageItems(
                        report = statsReport,
                        periodIndex = statsPeriod.ordinal,
                        onPeriodSelected = { statsPeriodIndex = it },
                        bannerDecimals = appearance.bannerDecimals,
                        accountTags = statsAccountTags,
                        selectedAccountTag = statsAccountTag,
                        onSelectAccountTag = { statsAccountTag = it },
                        accountsInTag = accountsInStatsTag,
                        goalTags = statsGoalTags,
                        selectedGoalTag = statsGoalTag,
                        onSelectGoalTag = { statsGoalTag = it },
                        goalsInTag = goalsInStatsTag,
                        onOpenGoal = { id -> detailGoalId = id; navigate(18) },
                        onOpenAccount = { id -> detailAccountId = id; navigate(20) },
                    )
                    0 -> homePageItems(
                        goals = goals,
                        accounts = accounts,
                        appearance = appearance,
                        deviceAccountName = deviceAccountName,
                        quoteShown = quoteEnabled && quotePlacement.showOnHome,
                        quoteText = hitokoto,
                        quoteLoading = quoteLoading,
                        quoteError = quoteError,
                        quoteStyle = quoteStyle,
                        quoteTapToRefresh = quoteInteraction.tapToRefresh,
                        quoteAuthor = quoteAuthor,
                        quoteSource = quoteSource,
                        quoteTranslation = quoteTranslation,
                        onRefreshQuote = { scope.launch { loadQuote() } },
                        onQuoteLongClick = {
                            quoteActionTarget = it
                            quoteActionVisible = true
                        },
                        captureStatusShown = captureStatusShown,
                        captureStatus = captureStatus,
                        // Same entry as the accounts page's 重新读取 WebDAV 数据 button: it only needs
                        // WebDAV to be enabled, not an already confirmed connection.
                        onRefresh = when {
                            starroadActive -> ({ starroad.readAccounts() })
                            webDavActive -> ({ webDav.readWebDav(chooseAccounts = false) })
                            else -> null
                        },
                        refreshBusy = webDav.busy || starroad.busy,
                        rates = rates,
                        rateStatus = rateStatus,
                        onOpenVault = { navigate(9) }, onOpenSort = { navigate(6) },
                        onAdd = { editingGoalId = null; goalEditor = true },
                        allTags = homeTags,
                        selectedTag = homeTag,
                        onSelectTag = { homeTag = it },
                        onOpenGoal = { detailGoalId = it.id; navigate(18) },
                        onEdit = { editingGoalId = it.id; goalEditor = true },
                        onDelete = { deletingGoal = it; deletingGoalVisible = true },
                        onSync = if (readerActive) ::updateGoalBalances else null,
                        onArchive = { archivingGoal = it; archivingVisible = true },
                    )
                    9 -> vaultPageItems(
                        goals, accounts, appearance,
                        allTags = vaultTags,
                        selectedTag = vaultTag,
                        onSelectTag = { vaultTag = it },
                        onOpen = { detailGoalId = it.id; navigate(18) },
                        onRestore = { removingGoal = it; removingVisible = true },
                        onDelete = { deletingGoal = it; deletingGoalVisible = true },
                    )
                    15 -> settingsFavoritesGridContent()
                    else -> accountPageItems(
                        accounts, appearance.collapseCardActions,
                        captureStatusShown, captureStatus,
                        readerCard = when (ledgerReaderApp) {
                            LedgerReaderApp.XIAOXING -> {
                                {
                                    XiaoxingReaderCard(
                                        readerEnabled = enabled,
                                        webDavActive = webDavActive,
                                        webDavConnected = webDavConnected,
                                        webDavBusy = webDav.busy,
                                        onReaderSettings = {
                                            if (enabled) {
                                                openReaderSettings()
                                                notify(tr("accessibility.disable_in_settings"))
                                            } else disclosure = true
                                        },
                                        onConnectWebDav = { webDav.beginWebDavRead() },
                                        // A reread refreshes the accounts already on the phone and asks for
                                        // confirmation; picking accounts (including new ones) stays with 通过 WebDAV 读取.
                                        onRereadWebDav = { webDav.readWebDav(chooseAccounts = false) },
                                    )
                                }
                            }
                            LedgerReaderApp.STARROAD -> {
                                {
                                    StarroadReaderCard(
                                        installed = starroadInstalled,
                                        busy = starroad.busy,
                                        hasLocalAccounts = accounts.isNotEmpty(),
                                        onImportAccounts = { starroad.openPicker() },
                                        onRefreshMatched = { starroad.readAccounts() },
                                    )
                                }
                            }
                            LedgerReaderApp.NONE -> null
                        },
                        onReadBalance = if (readerActive) {
                            { account ->
                                when {
                                    starroadActive -> starroad.readAccounts(listOf(account.id))
                                    webDavActive -> {
                                        if (webDavConnected) webDav.readWebDav(listOf(account.id))
                                        else webDav.beginWebDavRead(listOf(account.id))
                                    }
                                    else -> capture(account)
                                }
                            }
                        } else null,
                        readBalanceLabel = readBalanceLabel,
                        onOpenSort = { navigate(7) },
                        onAdd = { editingAccountId = null; accountEditor = true },
                        onOpen = { detailAccountId = it.id; navigate(20) },
                        onEdit = { editingAccountId = it.id; accountEditor = true },
                        onDelete = { deletingAccount = it; deletingAccountVisible = true },
                        allTags = allAccountTags,
                        selectedTag = accountTag,
                        onSelectTag = { accountTag = it },
                    )
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        } else {
            Column(pageModifier
                .verticalScroll(pageScrollState, enabled = !navBarInteracting, overscrollEffect = null)
                .padding(scrollTrackPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(2.dp))
            CompositionLocalProvider(
                LocalSettingsScrollState provides pageScrollState,
                LocalSettingsViewportTop provides viewportTop,
                LocalSettingsViewportHeight provides viewportHeight,
            ) {
            when (displayedPage) {
                10 -> SortPage(
                    state = vaultSort, queue = vaultSortQueue,
                    scrollState = pageScrollState, viewportTop = viewportTop, viewportHeight = viewportHeight,
                    row = { id -> goalsById[id]?.let { SortRow(it.title, it.target, it.currency) } },
                    onPersist = { ids -> saveManualSort(vaultSort, SortList.VAULT, ids) },
                )
                6 -> SortPage(
                    state = goalSort, queue = goalSortQueue,
                    scrollState = pageScrollState, viewportTop = viewportTop, viewportHeight = viewportHeight,
                    row = { id -> goalsById[id]?.let { SortRow(it.title, it.target, it.currency) } },
                    onPersist = { ids -> saveManualSort(goalSort, SortList.GOALS, ids) },
                )
                7 -> SortPage(
                    state = accountSort, queue = accountSortQueue,
                    scrollState = pageScrollState, viewportTop = viewportTop, viewportHeight = viewportHeight,
                    row = { id -> accountsById[id]?.let { SortRow(it.name, it.balance, it.currency) } },
                    onPersist = { ids -> saveManualSort(accountSort, SortList.ACCOUNTS, ids) },
                )
                3 -> settingsDirectoryContent(null)
                18 -> {
                    val goal = goals.firstOrNull { it.id == detailGoalId }
                    if (goal == null) {
                        Panel { Note(tr("goal.detail_missing")) }
                    } else {
                        GoalDetailPage(
                            goal = goal,
                            accounts = accounts,
                            rates = rates,
                            decimals = appearance.bannerDecimals,
                            onUpdateBalance = if (readerActive) ({ updateGoalBalances(goal) }) else null,
                            onArchive = {
                                archivingGoal = goal
                                archivingVisible = true
                            },
                            onRestore = {
                                removingGoal = goal
                                removingVisible = true
                            },
                            onSaveNote = { note ->
                                mutate { store.saveGoal(goal.copy(note = note)) }
                            },
                            onOpenAccount = { id ->
                                detailAccountId = id
                                navigate(20)
                            },
                        )
                    }
                }
                20 -> {
                    val account = accounts.firstOrNull { it.id == detailAccountId }
                    if (account == null) {
                        Panel { Note(tr("account.detail_missing")) }
                    } else {
                        AccountDetailPage(
                            account = account,
                            goals = goals,
                            accounts = accounts,
                            rates = rates,
                            decimals = appearance.bannerDecimals,
                            onReadBalance = if (readerActive) {
                                {
                                    when {
                                        starroadActive -> starroad.readAccounts(listOf(account.id))
                                        webDavActive -> {
                                            if (webDavConnected) webDav.readWebDav(listOf(account.id))
                                            else webDav.beginWebDavRead(listOf(account.id))
                                        }
                                        else -> capture(account)
                                    }
                                }
                            } else null,
                            readBalanceLabel = readBalanceLabel,
                            onSaveNote = { note ->
                                mutate { store.saveAccount(account.copy(note = note)) }
                            },
                            onSaveCardImage = { url ->
                                mutate {
                                    store.saveAccount(
                                        account.copy(cardImageUrl = url)
                                    )
                                }
                            },
                            onRemoveCardImage = {
                                val previous = account.cardImageUrl
                                if (mutate {
                                        store.saveAccount(account.copy(cardImageUrl = ""))
                                    } && previous.isNotBlank()
                                ) {
                                    AccountCardImages.delete(context, previous)
                                }
                            },
                            onOpenGoal = { id ->
                                detailGoalId = id
                                navigate(18)
                            },
                        )
                    }
                }
                else -> settingsDetailContent(
                    displayedPage,
                    pageScrollState,
                    viewportHeight,
                    aboutBackdrop,
                ) { aboutHeaderHeight = it }
            }
            }
            Spacer(Modifier.height(8.dp))
        }
        }
        VerticalScrollBar(
            adapter = scrollAdapter,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            trackPadding = scrollTrackPadding,
            topAppBarScrollBehavior = contentScrollBehavior,
        )
        }
        }
        }
        }
        }
        Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()
            .then(if (bottomBackdrop != null) Modifier.layerBackdrop(bottomBackdrop) else Modifier)
            .then(if (liquidBottomBackdrop != null) Modifier.liquidLayerBackdrop(liquidBottomBackdrop) else Modifier)) {
                if (route.page >= 4) pageContent(route.page)
                else HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().pagerGestureOverride(
                        pagerState = pagerState,
                        flingBehavior = pagerFlingBehavior,
                        mode = pagerMode,
                    ),
                    userScrollEnabled = pagerMode != PagerInterceptionMode.CrossAxis,
                    pageNestedScrollConnection = if (pagerMode == PagerInterceptionMode.CrossAxis) {
                        PagerGestureNestedScrollConnection
                    } else {
                        PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal)
                    },
                    flingBehavior = pagerFlingBehavior,
                    verticalAlignment = Alignment.Top,
                    beyondViewportPageCount = 0,
                    // Each page scrolls on its own; a pager-level overscroll would
                    // stretch a second time over the lists' own edge effect.
                    overscrollEffect = null,
                ) { displayedPage -> pageContent(displayedPage) }
            }
        }
        webDav.Sheets(modalBackdrop, accounts.size)
        starroad.Sheets(modalBackdrop, accounts.size)
        QuoteActionSheet(
            show = quoteActionVisible,
            quote = quoteActionTarget,
            saved = quoteActionTarget?.let { target -> favorites.any { it.text == target.text.trim() } } == true,
            backdrop = modalBackdrop,
            onToggleFavorite = { target ->
                val existing = favorites.firstOrNull { it.text == target.text.trim() }
                if (existing != null) {
                    favoriteRemoveTarget = existing
                    favoriteRemovePending = true
                } else {
                    var added = false
                    if (mutate { added = store.addFavoriteQuote(savedQuoteOf(target)) }) {
                        notifyShort(tr(if (added) "favorite.added" else "favorite.already_saved"))
                    }
                }
                quoteActionVisible = false
            },
            onCopy = { target, copyScope ->
                copySavedQuote(savedQuoteOf(target), copyScope)
                quoteActionVisible = false
            },
            onDismissRequest = { quoteActionVisible = false },
            onDismissFinished = {
                quoteActionTarget = null
                if (favoriteRemovePending) {
                    favoriteRemovePending = false
                    favoriteRemoveVisible = true
                }
            },
        )
        FavoriteItemSheet(
            show = favoriteActionVisible,
            favorite = favoriteActionTarget,
            backdrop = modalBackdrop,
            onCopy = { target, copyScope ->
                copySavedQuote(target, copyScope)
                favoriteActionVisible = false
            },
            onSetCurrent = { target ->
                setSavedQuoteCurrent(target)
                favoriteActionVisible = false
            },
            onDelete = { target ->
                favoriteDeleteTarget = target
                favoriteDeletePending = true
                favoriteActionVisible = false
            },
            onDismissRequest = { favoriteActionVisible = false },
            onDismissFinished = {
                favoriteActionTarget = null
                if (favoriteDeletePending) {
                    favoriteDeletePending = false
                    favoriteDeleteVisible = true
                }
            },
        )
        }
      }
    }
    }
    }
    }
    if (useGlassRail) {
        GlassNavigationRail(
            items = navItems.mapIndexed { index, item ->
                GlassNavigationItem(item.second, item.first, item.first,
                    badge = navBadges[index])
            },
            selectedIndex = railPage,
            onSelect = { navigate(it) },
            backdrop = railBackdrop,
            state = glassRailState,
            expandContentDescription = tr("nav.expand"),
            collapseContentDescription = tr("nav.collapse"),
        )
    }
    }
    this@menuLayer.MoreMenuHost(moreMenuState, modalBackdrop)
    val searchOverlayExpanded = settingsSearchExpanded && backStack.size == 1 && selectedTab == 3
    InterceptBack(enabled = searchOverlayExpanded) {
        settingsSearchExpanded = false
    }
    SettingsSearchOverlay(
        expanded = searchOverlayExpanded,
        onDismissRequest = { settingsSearchExpanded = false },
        scope = settingsSearchScope,
        blurEnabled = blurActive,
        wideLayout = wideLayout,
        onEntryClick = { entry ->
            settingsSearchExpanded = false
            PreferenceFlash.trigger(entry.flashKey)
            if (wideLayout) {
                settingsPaneStack = listOf(entry.targetPage)
                settingsPaneUserSelected = true
            } else {
                navigate(entry.targetPage)
            }
        },
    )
    BackupOptionsSheet(
        visible = exportOptionsVisible,
        initial = store.backupOptions(),
        busy = backupBusy,
        confirmLabel = tr("common.next"),
        onDismiss = { if (!backupBusy) exportOptionsVisible = false },
        onConfirm = { options ->
            store.saveBackupOptions(options)
            exportPendingOptions = options
            exportOptionsVisible = false
            exportPasswordError = ""
            exportPasswordVisible = true
        },
    )
    BackupPasswordSheet(
        visible = exportPasswordVisible,
        title = tr("backup.export_password_title"),
        note = tr("backup.export_password_note"),
        confirmLabel = tr("backup.export"),
        allowEmpty = true,
        busy = backupBusy,
        error = exportPasswordError,
        onDismiss = { if (!backupBusy) exportPasswordVisible = false },
        onConfirm = { password ->
            val options = exportPendingOptions ?: store.backupOptions()
            awaitingExport = options to password.takeIf { it.isNotEmpty() }
            exportPasswordVisible = false
            exportLauncher.launch(
                "starswish-backup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())}.zip",
            )
        },
    )
    BackupPasswordSheet(
        visible = passwordPromptVisible,
        title = tr("backup.webdav_decrypt_title"),
        note = tr("backup.password_note_read"),
        confirmLabel = tr("common.confirm"),
        busy = backupBusy,
        error = passwordPromptError,
        onDismiss = {
            if (!backupBusy) {
                (passwordRequest as? BackupPasswordRequest.CloudBackup)?.let { QuickSync.defer(store, it.backup) }
                passwordPromptVisible = false
                passwordRequest = null
                passwordPromptError = ""
            }
        },
        onConfirm = { password ->
            val request = passwordRequest
            if (request != null) scope.launch {
                backupBusy = true
                passwordPromptError = ""
                try {
                    when (request) {
                        is BackupPasswordRequest.LocalFile -> submitImportUri(request.uri, password)
                        is BackupPasswordRequest.CloudBackup -> restoreQuickSync(request.backup, password)
                    }
                } finally {
                    backupBusy = false
                }
            }
        },
    )
    fun deferConflict() {
        if (backupBusy) return
        quickSyncConflict?.let { QuickSync.defer(store, it) }
        quickSyncConflictVisible = false
    }
    DialogHost(quickSyncConflictVisible) { finished ->
        val conflict = quickSyncConflict
        if (conflict != null) {
            AppDialog(
                show = quickSyncConflictVisible,
                title = when (conflictReason) {
                    CloudConflictReason.NEWER -> tr("backup.quick_sync_conflict_title")
                    CloudConflictReason.DIVERGED -> tr("backup.sync_different")
                    CloudConflictReason.UNKNOWN -> tr("backup.sync_unknown")
                },
                onDismiss = ::deferConflict,
                onDismissFinished = {
                    if (!quickSyncConflictVisible) quickSyncConflict = null
                    finished()
                },
                actionSpacing = 16.dp,
                actions = {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DialogAction(
                                text = tr("common.cancel"),
                                onClick = ::deferConflict,
                                enabled = !backupBusy,
                                modifier = Modifier.weight(1f),
                            )
                            DialogAction(
                                text = tr("backup.quick_sync_discard"),
                                onClick = {
                                    quickSyncConflictVisible = false
                                    discardQuickSync()
                                },
                                enabled = !backupBusy,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        DialogAction(
                            text = tr("backup.quick_sync_restore"),
                            onClick = {
                                scope.launch {
                                    backupBusy = true
                                    try {
                                        restoreQuickSync(conflict, null)
                                    } finally {
                                        backupBusy = false
                                    }
                                }
                            },
                            enabled = !backupBusy,
                            modifier = Modifier.fillMaxWidth(),
                            role = GlassDialogButtonRole.Primary,
                        )
                    }
                },
            ) {
                Note(conflict.name)
                if (conflict.modified > 0L) Note(tr("backup.cloud_modified", formatWebDavBackupTime(conflict.modified)))
                Note(tr("backup.quick_sync_conflict_detail"))
                if (backupBusy) Note(tr("backup.processing"))
            }
        }
    }
    BackupImportDialog(
        visible = importVisible,
        backup = pendingBackup,
        busy = backupBusy,
        onDismiss = { importVisible = false },
        onDismissFinished = { pendingImport = null; cloudSource = null },
        onConfirm = { _ ->
            val payload = pendingImport
            if (payload != null) {
                scope.launch {
                    backupBusy = true
                    try {
                        val result = importPayload(payload)
                        importVisible = false
                        showRestoreResult(result)
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        notify(tr("backup.import_failed", error.message ?: tr("common.save_failed")))
                    } finally { backupBusy = false }
                }
            }
        },
    )
    DialogHost(goalEditor) { finished ->
        GoalEditor(
            show = goalEditor,
            existing = editingGoal,
            accounts = accounts,
            allTags = allTags,
            onDismiss = { goalEditor = false },
            onDismissFinished = {
                editingGoalId = null
                finished()
                if (openAccountAfterGoal) {
                    openAccountAfterGoal = false
                    navigate(1)
                    editingAccountId = null
                    accountEditor = true
                }
            },
            onSave = { goal ->
                if (mutate { store.saveGoal(goal) }) {
                    goalEditor = false
                    // Saving without an account is allowed, but the read action needs one.
                    if (goal.accountIds.isEmpty()) notify(tr("goal.no_accounts_notice"))
                }
            },
            onAddAccount = { openAccountAfterGoal = true; goalEditor = false },
        )
    }
    DialogHost(accountEditor) { finished ->
        AccountEditor(
            show = accountEditor,
            existing = editingAccount,
            onDismiss = { accountEditor = false },
            onDismissFinished = { editingAccountId = null; finished() },
            goals = goals,
            allTags = allAccountTags,
            onSave = { account, updatedGoals, blankBalance ->
                if (mutate {
                        store.saveAccount(account)
                        updatedGoals.forEach { store.saveGoal(it) }
                    }) {
                    accountEditor = false
                    // Say it out loud: a saved 0 is easy to mistake for a failed read.
                    if (blankBalance) notify(tr("account.balance_blank_notice"))
                }
            },
        )
    }
    DialogHost(disclosure) { finished ->
        AppDialog(
            show = disclosure,
            title = tr("accessibility.read_ledger_balance"),
            onDismiss = { disclosure = false },
            onDismissFinished = finished,
            actionSpacing = 24.dp,
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.not_now"), onClick = { disclosure = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("accessibility.learn_and_open_settings"), onClick = {
                        disclosure = false
                        openReaderSettings()
                    }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
                }
            },
        ) {
            Note(tr("accessibility.enable_in_settings_note"))
            Note(tr("accessibility.permission_summary"))
            Note(tr("accessibility.privacy_detail"))
        }
    }
    var milestoneEvent by remember { mutableStateOf<GoalMilestones.Event?>(null) }
    var milestoneVisible by remember { mutableStateOf(false) }
    var milestoneOpenDetail by remember { mutableStateOf(false) }
    LaunchedEffect(milestoneQueue.firstOrNull()) {
        if (!milestoneVisible) {
            milestoneEvent = milestoneQueue.firstOrNull()
            milestoneVisible = milestoneEvent != null
        }
    }
    // The milestone dialog lives in its own popup window above the activity, so the in-app lock
    // gate cannot cover it and FLAG_SECURE on the activity window does not reach it. Keep the
    // host unmounted while locked: the queue waits, and the dialog reappears after the unlock
    // instead of leaking wish titles over the gate. Unmounting (rather than show=false) skips
    // the hide animation, so no unlocked frame survives above the gate either.
    if (!appLocked) DialogHost(milestoneVisible) { finished ->
        milestoneEvent?.let { event ->
            AppDialog(
                show = milestoneVisible,
                title = tr(
                    if (event.milestone >= 100) "notify.done_title" else "notify.half_title",
                    event.title,
                ),
                onDismiss = { milestoneVisible = false },
                onDismissFinished = {
                    milestoneQueue.remove(event)
                    milestoneEvent = null
                    milestoneVisible = false
                    finished()
                    if (milestoneOpenDetail) {
                        milestoneOpenDetail = false
                        detailGoalId = event.goalId
                        navigate(18)
                    }
                },
                actions = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DialogAction(text = tr("common.close"), onClick = {
                            milestoneOpenDetail = false
                            milestoneVisible = false
                        }, modifier = Modifier.weight(1f))
                        DialogAction(text = tr("notify.open_goal"), onClick = {
                            milestoneOpenDetail = true
                            milestoneVisible = false
                        }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
                    }
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile("star")
                    Text(
                        tr(
                            if (event.milestone >= 100) "notify.done_body" else "notify.half_body",
                        ),
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
            }
        }
    }
    DialogHost(archivingVisible) { finished ->
        archivingGoal?.let { goal ->
            AppDialog(
                show = archivingVisible,
                title = tr("goal.bittersweet"),
                onDismiss = { archivingVisible = false },
                onDismissFinished = { archivingGoal = null; finished() },
            ) {
                // The congratulations gets its own line at title size; the instruction stays a
                // muted note so the two do not compete.
                Text(tr("goal.bittersweet_congrats"), style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold)
                Note(if (webDavActive || starroadActive) tr("goal.bittersweet_webdav") else tr("goal.bittersweet_local"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { archivingVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("goal.cheer"), onClick = {
                        if (mutate { store.archiveGoal(goal, rates) }) {
                            archivingVisible = false
                            if (webDavActive) webDav.requestVaultRefresh()
                            else if (starroadActive) starroad.requestVaultRefresh()
                        }
                    }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
                }
            }
        }
    }
    DialogHost(removingVisible) { finished ->
        removingGoal?.let { goal ->
            AppDialog(
                show = removingVisible,
                title = tr("vault.remove_title"),
                onDismiss = { removingVisible = false },
                onDismissFinished = {
                    removingGoal = null
                    finished()
                    if (restoringMissingGoal != null) restoringMissingVisible = true
                },
            ) {
                Note(tr("vault.remove_message", goal.title))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { removingVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("vault.remove_title"), onClick = {
                        val missingIds = goal.accountIds.filter { id -> accounts.none { it.id == id } }
                        val legacyNames = store.deletedAccountNames(missingIds)
                        val deletedNames = goal.deletedLinkedAccounts + missingIds.associateWith { id ->
                            legacyNames[id] ?: tr("vault.restore_missing_unknown")
                        }
                        if (deletedNames.isEmpty()) {
                            if (mutate { store.saveGoal(restoreGoalFromVault(goal, emptySet())) }) {
                                removingVisible = false
                            }
                        } else {
                            restoringMissingGoal = goal
                            restoringMissingAccounts = deletedNames
                            removingVisible = false
                        }
                    }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
                }
            }
        }
    }
    DialogHost(restoringMissingVisible) { finished ->
        restoringMissingGoal?.let { goal ->
            AppDialog(
                show = restoringMissingVisible,
                title = tr("vault.restore_missing_title"),
                onDismiss = { restoringMissingVisible = false },
                onDismissFinished = { restoringMissingGoal = null; finished() },
            ) {
                Note(tr("vault.restore_missing_message", restoringMissingAccounts.values.joinToString("、")))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { restoringMissingVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("vault.restore_confirm"), onClick = {
                        // Only legacy links still need to be detached.
                        val ids = restoringMissingAccounts.keys.intersect(goal.accountIds)
                        val restored = restoreGoalFromVault(goal, ids)
                        // Another vaulted wish may still link the same deleted account, so keep the
                        // name it was recorded under until no archived wish refers to it.
                        val stillLinked = goals.filter { it.id != goal.id && it.archived }
                            .flatMap { it.accountIds }.toSet()
                        if (mutate { store.saveGoal(restored); store.forgetDeletedAccountNames(ids - stillLinked) }) {
                            restoringMissingVisible = false
                        }
                    }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
                }
            }
        }
    }
    DialogHost(deletingGoalVisible) { finished ->
        deletingGoal?.let { goal ->
            AppDialog(
                show = deletingGoalVisible,
                title = tr("goal.delete_title"),
                onDismiss = { deletingGoalVisible = false },
                onDismissFinished = { deletingGoal = null; finished() },
            ) {
                Note(tr("goal.delete_message", goal.title))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { deletingGoalVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("common.delete"), onClick = {
                        if (mutate { store.deleteGoal(goal.id) }) {
                            deletingGoalVisible = false
                            if (topRoute == 18 && detailGoalId == goal.id) popRoute()
                        }
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
            }
        }
    }
    DialogHost(deletingAccountVisible) { finished ->
        deletingAccount?.let { account ->
            AppDialog(
                show = deletingAccountVisible,
                title = tr("account.delete_title"),
                onDismiss = { deletingAccountVisible = false },
                onDismissFinished = {
                    // A linked account moves on to the second confirmation instead of finishing.
                    if (accountDeletePending) {
                        accountDeletePending = false
                        accountDeleteStep2 = true
                    } else {
                        deletingAccount = null
                    }
                    finished()
                },
            ) {
                val linkedCount = goals.count { account.id in it.accountIds }
                Note(tr("account.delete_plain_message", account.name))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { deletingAccountVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("common.delete"), onClick = {
                        if (linkedCount > 0) {
                            accountDeletePending = true
                            deletingAccountVisible = false
                        } else if (mutate { store.deleteAccount(account.id, rates) }) {
                            deletingAccountVisible = false
                            if (topRoute == 20 && detailAccountId == account.id) popRoute()
                        }
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
            }
        }
    }
    DialogHost(favoriteRemoveVisible) { finished ->
        favoriteRemoveTarget?.let { quote ->
            AppDialog(
                show = favoriteRemoveVisible,
                title = tr("favorite.remove_title"),
                onDismiss = { favoriteRemoveVisible = false },
                onDismissFinished = { favoriteRemoveTarget = null; finished() },
            ) {
                Note(tr("favorite.remove_message"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { favoriteRemoveVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("favorite.remove"), onClick = {
                        if (mutate { store.removeFavoriteQuote(quote.text) }) favoriteRemoveVisible = false
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
            }
        }
    }
    DialogHost(favoriteDeleteVisible) { finished ->
        favoriteDeleteTarget?.let { quote ->
            AppDialog(
                show = favoriteDeleteVisible,
                title = tr("favorite.delete_title"),
                onDismiss = { favoriteDeleteVisible = false },
                onDismissFinished = { favoriteDeleteTarget = null; finished() },
            ) {
                Note(tr("favorite.delete_message"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { favoriteDeleteVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("common.delete"), onClick = {
                        if (mutate { store.removeFavoriteQuote(quote.text) }) favoriteDeleteVisible = false
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
            }
        }
    }
    DialogHost(favoriteClearVisible) { finished ->
        AppDialog(
            show = favoriteClearVisible,
            title = tr("favorite.clear_title"),
            onDismiss = { favoriteClearVisible = false },
            onDismissFinished = { finished() },
        ) {
            Note(tr("favorite.clear_message", favorites.size))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(text = tr("common.cancel"), onClick = { favoriteClearVisible = false },
                    modifier = Modifier.weight(1f))
                DialogAction(text = tr("favorite.clear_all"), onClick = {
                    if (mutate { store.clearFavoriteQuotes() }) favoriteClearVisible = false
                }, modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Destructive)
            }
        }
    }
    // Second confirmation, only for an account that wishes still link: the balance it holds is
    // about to leave those wishes, so name the account and the number of affected wishes.
    DialogHost(accountDeleteStep2) { finished ->
        deletingAccount?.let { account ->
            val linkedCount = goals.count { account.id in it.accountIds }
            AppDialog(
                show = accountDeleteStep2,
                title = tr("account.delete_confirm_title"),
                onDismiss = { accountDeleteStep2 = false },
                onDismissFinished = { deletingAccount = null; finished() },
            ) {
                Note(tr("account.delete_linked_message", account.name, linkedCount))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { accountDeleteStep2 = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("account.delete_confirm_label"), onClick = {
                        if (mutate { store.deleteAccount(account.id, rates) }) accountDeleteStep2 = false
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
            }
        }
    }
    DialogHost(updateDialogVisible) { finished ->
        updateDialogTarget?.let { release ->
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            val changelog = remember(release.body, Languages.current) {
                AppUpdates.extractChangelog(release.body, chinese = Languages.current.isChinese)
            }
            // Hiding keeps a running download going; the card and the notification take over.
            val dismiss = {
                updateDialogVisible = false
                AppUpdates.dismissDialog()
            }
            AppDialog(
                show = updateDialogVisible,
                title = tr("about.update_dialog_title", release.versionName),
                onDismiss = dismiss,
                onDismissFinished = {
                    if (!updateDialogVisible) updateDialogTarget = null
                    finished()
                },
                contentSpacing = 10.dp,
                actions = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (val download = updateDownload) {
                            is AppUpdates.Download.Running -> {
                                DialogAction(
                                    text = tr("about.update_background"),
                                    onClick = dismiss,
                                    modifier = Modifier.weight(1f),
                                )
                                DialogProgressAction(download.progress, Modifier.weight(1f))
                            }
                            is AppUpdates.Download.Done -> {
                                DialogAction(
                                    text = tr("common.cancel"),
                                    onClick = dismiss,
                                    modifier = Modifier.weight(1f),
                                )
                                DialogAction(
                                    text = tr("about.update_install"),
                                    onClick = { installUpdate() },
                                    modifier = Modifier.weight(1f),
                                    role = GlassDialogButtonRole.Primary,
                                )
                            }
                            else -> {
                                DialogAction(
                                    text = tr("common.cancel"),
                                    onClick = dismiss,
                                    modifier = Modifier.weight(1f),
                                )
                                DialogAction(
                                    text = if (download is AppUpdates.Download.Failed) {
                                        tr("common.retry")
                                    } else {
                                        tr("about.update_download")
                                    },
                                    onClick = {
                                        if (release.canDownloadInApp) {
                                            startUpdateDownload(release)
                                        } else {
                                            // No APK asset: the release page is the only download.
                                            try {
                                                uriHandler.openUri(release.downloadUrl)
                                            } catch (_: Exception) {
                                                notifyShort(tr("common.operation_failed"))
                                            }
                                            dismiss()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    role = GlassDialogButtonRole.Primary,
                                )
                            }
                        }
                    }
                },
            ) {
                if (!changelog.headline.isNullOrBlank()) {
                    Text(
                        text = changelog.headline,
                        style = MiuixTheme.textStyles.headline2,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
                if (changelog.paragraphs.isEmpty() && changelog.headline.isNullOrBlank()) {
                    Note(tr("about.update_empty_notes"))
                } else {
                    changelog.paragraphs.forEach { paragraph ->
                        Note(paragraph)
                    }
                }
            }
        }
    }
}
}
}
}
