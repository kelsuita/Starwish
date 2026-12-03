package com.kelsuita.starswish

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
import androidx.navigationevent.NavigationEvent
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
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
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.unit.Dp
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
import com.kelsuita.starswish.ui.iconBack
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.iconBankCards
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconHome
import com.kelsuita.starswish.ui.LocalMoreMenu
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.ui.MoreMenuHost
import com.kelsuita.starswish.ui.DialogAction
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import com.kelsuita.starswish.ui.isMiuixWideWindow
import com.kelsuita.starswish.ui.MoreMenuState
import com.kelsuita.starswish.ui.iconOk
import com.kelsuita.starswish.ui.iconSettings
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
import com.kelsuita.starswish.ui.AccountEditor
import com.kelsuita.starswish.ui.AnimatedPercentText
import com.kelsuita.starswish.ui.AnimatedProgressBar
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.EmptyCard
import com.kelsuita.starswish.ui.FieldError
import com.kelsuita.starswish.ui.GoalCard
import com.kelsuita.starswish.ui.GoalEditor
import com.kelsuita.starswish.ui.HelpStep
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.XiaoxingIconTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Overview
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.SortCard
import com.kelsuita.starswish.ui.ThemeModePicker
import com.kelsuita.starswish.ui.SortDragState
import com.kelsuita.starswish.ui.SortPageState
import com.kelsuita.starswish.ui.SortSnapshot
import com.kelsuita.starswish.ui.SortWriteQueue
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.Symbol
import com.kelsuita.starswish.ui.achievedDate
import com.kelsuita.starswish.ui.formatBannerPercent
import com.kelsuita.starswish.ui.timeLabel

private val Blue = Color(0xFF3975F6)
private val AccentColors = listOf(Blue, Color(0xFF2EAA8C), Color(0xFFB6573B), Color(0xFF8068C8))


// Cards sit 16dp inside the page edge, so a 16dp title inset keeps section headings one grid step
// to their right, like the Miuix settings examples. Shared so every page uses the same gutter.
// Miuix only applies the palette style and colour spec when Monet is given a key colour; without
// one it returns the platform palette as-is. Read the wallpaper seed the platform palette is built
// from so those two settings work for Monet too. Null means the device has no wallpaper palette
// (Android 8-11), where Monet falls back to the stock Miuix colours.
@SuppressLint("InlinedApi")
private fun monetSeedColor(context: Context): Color? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching {
        val json = Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages")
        val hex = json?.let { JSONObject(it).optString("android.theme.customization.system_palette") }.orEmpty()
        if (hex.isNotBlank()) {
            return Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
        }
    }
    return Color(context.resources.getColor(android.R.color.system_accent1_500, context.theme))
}
@Serializable
private data class AppRoute(val page: Int) : NavKey
private val NavIcons = listOf(iconHome, iconBankCards, iconSettings)
/** All transient notices share one short, consistent Snackbar duration. */
private val NoticeDuration = SnackbarDuration.Custom(durationMillis = 2000)
// A full backup can approach the Bundle transaction limit. Persist the pending import across
// recreation only when it is comfortably small; otherwise the user can pick the file again.
private const val PENDING_BACKUP_SAVE_LIMIT = 256 * 1024
private val PendingBackupSaver = Saver<String?, String>(
    save = { json -> json?.takeIf { it.length <= PENDING_BACKUP_SAVE_LIMIT } },
    restore = { it },
)

class MainActivity : ComponentActivity() {
    private var revision by mutableIntStateOf(0)
    private var confirmBalanceRequested by mutableStateOf(false)
    override fun onResume() { super.onResume(); revision++ }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        confirmBalanceRequested = intent.action == ACTION_CONFIRM_BALANCE
        revision++
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        confirmBalanceRequested = intent.action == ACTION_CONFIRM_BALANCE
        enableEdgeToEdge()
        val store = SavingsStore(this)
        // The language lives outside the appearance snapshot: every screen reads it through
        // Languages.tr while composing, so updating it here repaints without a restart.
        Languages.set(AppLanguage.entries[store.language()])
        // Upgrade goal links before the banner or cards read the stored wishes. This stays on the
        // main thread on purpose: the UI must not read goals before the migration finishes, and
        // after the first launch the two flag reads make it a no-op.
        store.migrateGoalLinks()
        setContent {
            val appearance = remember(revision) { store.appearance() }
            val dark = when (appearance.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            // Fixed accents derive their palette from the chosen seed. Monet derives it from the
            // wallpaper seed so the palette style and colour spec selections apply there as well;
            // without a seed Miuix would hand back the platform palette and ignore both settings.
            val monetSeed = remember { monetSeedColor(this@MainActivity) }
            val seed = if (appearance.accentIndex == 1) monetSeed else AccentColors.getOrNull(appearance.accentIndex - 2)
            val paletteStyle = ThemePaletteStyle.entries[appearance.paletteStyle]
            val colorSpec = ThemeColorSpec.entries[appearance.colorSpec]
            val controller = remember(seed, dark, paletteStyle, colorSpec, appearance.accentIndex) {
                ThemeController(
                    colorSchemeMode = when (appearance.accentIndex) {
                        0 -> if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light
                        1 -> ColorSchemeMode.MonetSystem
                        else -> if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
                    },
                    keyColor = seed,
                    paletteStyle = paletteStyle,
                    colorSpec = colorSpec,
                    isDark = dark,
                )
            }
            SideEffect {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MiuixTheme(controller = controller) {
                CompositionLocalProvider(
                    LocalContentColor provides MiuixTheme.colorScheme.onBackground,
                    LocalStockPalette provides (appearance.accentIndex == 0),
                ) {
                    SavingsApp(store, revision, { revision++ }, appearance, dark, monetSeed, ::isReaderEnabled, ::openReaderSettings, ::openXiaoxing,
                        confirmBalanceRequested, { confirmBalanceRequested = false; intent.action = null })
                }
            }
        }
    }
    private fun isReaderEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val component = ComponentName(this, XiaoxingAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }
    private fun openReaderSettings() { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    private fun openXiaoxing(): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(XiaoxingAccessibilityService.XIAOXING_PACKAGE)
        return if (intent != null) {
            runCatching { startActivity(intent); true }.getOrDefault(false)
        } else false
    }
    companion object {
        const val ACTION_CONFIRM_BALANCE = "com.kelsuita.starswish.action.CONFIRM_BALANCE"
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (enabled) {
        GlassIconButton(onClick = onClick) {
            Icon(icon, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface)
        }
    } else {
        // The rc03 glass icon button does not expose an enabled parameter.
        IconButton(onClick = onClick, enabled = false) {
            Icon(icon, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        }
    }
}

@SuppressLint("NewApi")
@Composable
private fun SavingsApp(
    store: SavingsStore, revision: Int, refresh: () -> Unit,
    appearance: Appearance,
    dark: Boolean,
    monetSeed: Color?,
    readerEnabled: () -> Boolean, openReaderSettings: () -> Unit, openXiaoxing: () -> Boolean,
    confirmBalanceRequested: Boolean, onConfirmationOpened: () -> Unit,
) {
    val context = LocalContext.current
    val backStack = rememberNavBackStack<AppRoute>(AppRoute(0))
    val pagerState = rememberPagerState(pageCount = { 3 })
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
    val selectedTab = pagerState.targetPage
    // Compact/medium/expanded breakpoints follow the Miuix adaptive shell: phones keep the
    // bottom bar, landscape phones and tablets switch to a side rail, and the widest windows
    // expand the rail. Content stays centred instead of stretching across a large window.
    val configuration = LocalConfiguration.current
    val wideLayout = isMiuixWideWindow()
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val useFloatingNav = appearance.floatingNavBar
    val useGlassBar = useFloatingNav && appearance.floatingNavBarStyle == 1
    val useIosBar = useFloatingNav && appearance.floatingNavBarStyle == 2
    var iosBarBlurRadius by remember(store) { mutableIntStateOf(store.iosBarBlurRadius()) }
    val useGlassRail = wideLayout && useGlassBar
    val expandedNavigation = configuration.screenWidthDp >= 1200
    val railState = rememberNavigationRailState(
        initialValue = if (expandedNavigation) NavigationRailValue.Expanded else NavigationRailValue.Collapsed,
    )
    val glassRailState = rememberGlassNavigationRailState(initialExpanded = expandedNavigation)
    LaunchedEffect(expandedNavigation) {
        if (expandedNavigation) railState.expand() else railState.collapse()
        glassRailState.expanded = expandedNavigation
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
    // The quote is a Chinese-only extra. A null choice follows the language default (on for
    // Chinese); once the user toggles it, that stored choice is kept across language switches.
    // Switching away from Chinese hides and effectively disables the quote without overwriting
    // the user's choice, so returning to Chinese can restore it unless it was manually disabled.
    var quoteChoice by remember { mutableStateOf(store.quoteEnabled()) }
    val quoteEnabled = quoteChoice ?: Languages.current.isChinese
    val quoteShown = Languages.current.isChinese && quoteEnabled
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
            val fetched = fetchHitokoto()
            if (fetched != null) {
                store.saveHitokoto(fetched)
                hitokoto = fetched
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
        if (!quoteShown || hitokoto != null) return@LaunchedEffect
        loadQuote()
    }
    fun navigate(page: Int) {
        if (page >= 3) {
            if (backStack.lastOrNull() != AppRoute(page)) backStack.add(AppRoute(page))
        }
        else {
            while (backStack.size > 1) backStack.removeLastOrNull()
            navigationJob?.cancel()
            navigationJob = scope.launch { pagerState.springAnimateToPage(page) }
        }
    }
    fun popRoute() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }
    var editingGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var goalEditor by rememberSaveable { mutableStateOf(false) }
    var editingAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var accountEditor by rememberSaveable { mutableStateOf(false) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    var webDavSheet by remember { mutableStateOf(false) }
    var webDavBusy by remember { mutableStateOf(false) }
    // Keep the request pending across Activity recreation until it gets a terminal result.
    var vaultRefreshRequest by rememberSaveable { mutableStateOf(0L) }
    var vaultRefreshHandled by rememberSaveable { mutableStateOf(0L) }
    var vaultRefreshInConfirmation by remember { mutableStateOf<Long?>(null) }
    val webDavUrl = rememberTextFieldState()
    val webDavAccount = rememberTextFieldState()
    val webDavPassword = remember { TextFieldState() }
    // True once the user edits the password field. Used to keep the stored "connected" flag
    // only when the credentials really changed, and to avoid overwriting typing during a
    // background decrypt.
    var webDavPasswordEdited by remember { mutableStateOf(false) }
    // Accounts the pending read is limited to; empty means the whole backup. A goal card fills
    // it with that goal's linked accounts so the read touches nothing else.
    var webDavAccountIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var webDavPlan by remember { mutableStateOf<WebDavImportPlan?>(null) }
    var webDavChangesVisible by remember { mutableStateOf(false) }
    // Kept aside until the credential sheet has finished hiding: stacking two bottom sheets
    // leaves the outgoing one visible behind the confirmation and both disappear on drag.
    var pendingWebDavPlan by remember { mutableStateOf<WebDavImportPlan?>(null) }
    // The account picker opens only for the panel buttons, which have no target local account:
    // it lists the accounts found in the backup after the connection succeeds.
    var webDavPicker by remember { mutableStateOf<List<WebDavPickerAccount>>(emptyList()) }
    var webDavPickerVisible by remember { mutableStateOf(false) }
    var webDavPickerSelection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    // Same reason as [pendingWebDavPlan]: the picker must wait for the credentials sheet to
    // finish hiding before it can animate in.
    var pendingWebDavPicker by remember { mutableStateOf<List<WebDavPickerAccount>?>(null) }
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
    // The pending import is kept as JSON so the confirmation survives recreation.
    var pendingBackupJson by rememberSaveable(stateSaver = PendingBackupSaver) { mutableStateOf<String?>(null) }
    var importVisible by rememberSaveable { mutableStateOf(false) }
    // The banner decimal count is edited in a sheet, so the draft only hits storage on confirm.
    var bannerDecimalsSheet by remember { mutableStateOf(false) }
    var bannerDecimalsDraft by remember { mutableIntStateOf(0) }
    // Account ids a goal card still has to read through the accessibility service, in order. The
    // queue keeps 「更新余额」 on the goal card instead of sending the user to the accounts page.
    var captureQueue by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var captureTotal by rememberSaveable { mutableIntStateOf(0) }
    val hapticFeedback = LocalHapticFeedback.current
    val pendingBackup = remember(pendingBackupJson) {
        pendingBackupJson?.let { runCatching { BackupData.fromJson(it) }.getOrNull() }
    }
    // A backup too large for saved state is intentionally dropped on recreation; close the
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
    val developerMode = remember(revision) { store.developerModeEnabled() }
    val webDavMode = remember(revision) { store.webDavBalanceEnabled() }
    val webDavConnected = remember(revision) { store.webDavConnected() }
    val webDavActive = developerMode && webDavMode
    val editingGoal = goals.firstOrNull { it.id == editingGoalId }
    val editingAccount = accounts.firstOrNull { it.id == editingAccountId }
    val candidate = remember(revision) { store.candidate() }
    val request = remember(revision) { store.request() }
    val enabled = remember(revision) { readerEnabled() }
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
    fun mutate(block: () -> Unit): Boolean = runCatching { block(); refresh(); true }
        .getOrElse { notify(it.message ?: tr("common.operation_failed")); false }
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
        val sorted = if (sortingGoals) {
            val wishes = current.mapNotNull(goalsById::get)
            when (index) {
                0 -> wishes.sortedWith(goalNameOrder)
                1 -> wishes.sortedBy { it.createdAt }
                2 -> wishes.sortedBy { it.target }
                3 -> wishes.sortedByDescending { it.progress(accounts) }
                4 -> wishes.sortedBy { it.remaining(accounts) }
                6 -> wishes.sortedBy { it.archivedAt }
                else -> wishes.sortedWith(compareBy<SavingGoal> { it.deadline.isEmpty() }.thenBy { it.deadline })
            }.map { it.id }
        } else {
            val linkedAccounts = current.mapNotNull(accountsById::get)
            when (index) {
                0 -> linkedAccounts.sortedWith(accountNameOrder)
                1 -> linkedAccounts.sortedBy { it.createdAt }
                2 -> linkedAccounts.sortedBy { it.balance }
                else -> linkedAccounts.sortedByDescending { account -> goals.count { account.id in it.accountIds } }
            }.map { it.id }
        }
        val next = if (!descending) sorted else if (sortingGoals && index == 5) {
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
    var backupBusy by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            backupBusy = true
            try {
                val text = withContext(Dispatchers.IO) { store.exportBackup().toJson() }
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { tr("backup.error_write_selected") }
                        .bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                }
                notify(tr("backup.exported"))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                notify(tr("backup.export_failed", error.message ?: tr("backup.error_write")))
            } finally { backupBusy = false }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            backupBusy = true
            try {
                pendingBackupJson = withContext(Dispatchers.IO) {
                    val bytes = checkNotNull(context.contentResolver.openInputStream(uri)) { tr("backup.error_read_selected") }
                        .use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                require(output.size() + count <= BackupData.MAX_BYTES) { tr("backup.error_over_1mb") }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        }
                    require(bytes.size <= BackupData.MAX_BYTES) { tr("backup.error_over_1mb") }
                    bytes.toString(Charsets.UTF_8).also { BackupData.fromJson(it) }
                }
                importVisible = true
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                notify(tr("backup.import_failed", error.message ?: tr("backup.error_read")))
            } finally { backupBusy = false }
        }
    }
    fun capture(account: BankAccount) {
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
    fun webDavReadBlocked(): Boolean = webDavBusy || webDavChangesVisible || webDavPickerVisible ||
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
    fun presentWebDavPicker(options: List<WebDavPickerAccount>) {
        webDavPicker = options
        webDavPickerSelection = WebDavAccountSelection.defaultSelection(options)
        webDavPickerVisible = true
    }
    /** Applies a plan in one store mutation; returns false when the store rejected it. */
    fun applyWebDavPlan(plan: WebDavImportPlan): Boolean {
        val now = System.currentTimeMillis()
        val applied = mutate { store.applyWebDavPlan(plan, now) }
        if (applied) notify(when {
            plan.changes.isEmpty() && plan.additions.isEmpty() -> tr("webdav.no_changes")
            plan.additions.isEmpty() -> tr("webdav.success", plan.changes.size)
            else -> tr("webdav.success_with_new", plan.changes.size, plan.additions.size)
        })
        return applied
    }
    /** The picker is the last step of a panel read, so the chosen plan is applied right away. */
    fun confirmWebDavPicker() {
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
        webDavBusy = true
        if (!saveCredentials && vaultRequest == null) notify(tr("webdav.reading_toast"))
        scope.launch {
            val temp = File(context.cacheDir, "webdav-${UUID.randomUUID()}").apply { mkdirs() }
            var client: WebDavClient? = null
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
                    if (match.currency != 0) throw SyncError("webdav.error_currency", account.name)
                    matched++
                    if (match.cents == account.balance) null
                    else WebDavBalanceChange(account.id, account.name, account.balance, match.cents)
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
                client?.close()
                temp.deleteRecursively()
                webDavBusy = false
            }
        }
    }

    // Several archives before the next read can share one full refresh.
    val vaultRefreshBlocked = archivingGoal != null || webDavSheet || webDavReadBlocked()
    LaunchedEffect(vaultRefreshRequest, vaultRefreshHandled, vaultRefreshBlocked, webDavActive) {
        if (vaultRefreshRequest == vaultRefreshHandled) return@LaunchedEffect
        if (!webDavActive) {
            vaultRefreshHandled = vaultRefreshRequest
        } else if (!vaultRefreshBlocked) {
            if (store.accounts().isEmpty()) vaultRefreshHandled = vaultRefreshRequest
            else readWebDav(chooseAccounts = false, vaultRequest = vaultRefreshRequest)
        }
    }
    /**
     * Refreshes the balances of the accounts linked to [goal] from the same source the account
     * page uses, without leaving the page: the WebDAV backup when it is on, the reader otherwise.
     */
    fun updateGoalBalances(goal: SavingGoal) {
        val ids = store.accounts().filter { it.id in goal.accountIds }.map { it.id }
        // Never let a leftover accessibility queue from an earlier read bleed into this one.
        captureQueue = emptyList()
        captureTotal = 0
        if (ids.isEmpty()) {
            notify(tr("goal.no_linked_accounts"))
            return
        }
        if (webDavActive) {
            if (webDavConnected) {
                readWebDav(ids)
            } else beginWebDavRead(ids)
        } else {
            captureTotal = ids.size
            captureQueue = ids
            startNextCapture()
        }
    }
    fun closeWebDavChanges() {
        vaultRefreshInConfirmation?.let { vaultRefreshHandled = it }
        vaultRefreshInConfirmation = null
        webDavChangesVisible = false
    }
    fun confirmWebDavChanges() {
        if (!webDavChangesVisible) return
        val plan = webDavPlan ?: return
        if (applyWebDavPlan(plan)) closeWebDavChanges()
    }

    fun webDavPickerRemainingSlots(): Int = WebDavAccountSelection.newAccountSlots(accounts.size) -
        webDavPicker.count { it.creates && it.id in webDavPickerSelection }
    val accent = MiuixTheme.colorScheme.primary
    // Grouped cards use surfaceContainer; surface keeps their boundary visible in
    // the stock palette too (background and surfaceContainer are both white).
    val pageBackground = if (dark && appearance.pureBlackBackground) Color.Black else MiuixTheme.colorScheme.surface
    // Pager destinations share a single root route. Register their back handler above NavDisplay
    // so the entry's own navigation-event bridge cannot take priority over it.
    val pagerBackState = rememberNavigationEventState(NavigationEventInfo.None)
    val backDialogsOpen = goalEditor || accountEditor || disclosure ||
        deletingGoalVisible || deletingAccountVisible || importVisible || bannerDecimalsSheet ||
        archivingVisible || removingVisible || restoringMissingVisible || accountDeleteStep2
    // At home, leave predictive back to Android so it can preview the launcher. Use the settled
    // tab for in-app back: an interrupted pager animation can still point at another target.
    val rootBackEnabled = backStack.size == 1 && !backDialogsOpen
    // The pager renders targetPage as the selected tab while its spring is still settling.
    // Include that target so a back gesture started during the transition is not handed to Android
    // as an app-exit gesture while the settings/accounts page is already visible.
    val pagerBackEnabled = rootBackEnabled &&
        (pagerState.settledPage != 0 || pagerState.targetPage != 0)
    val rootBackActivity = context as? ComponentActivity
    fun handleRootBack() {
        if (pagerState.settledPage != 0 || pagerState.targetPage != 0) navigate(0)
        else rootBackActivity?.finish()
    }
    if (appearance.predictiveBackEnabled) {
        NavigationBackHandler(
            state = pagerBackState,
            isBackEnabled = pagerBackEnabled,
            onBackCompleted = { navigate(0) },
        )
    } else {
        // Keep normal back navigation while opting out of the predictive transition.
        BackHandler(enabled = rootBackEnabled) { handleRootBack() }
    }
    val pagerBackInProgress = pagerBackState.transitionState as? NavigationEventTransitionState.InProgress
    val backProgress = if (appearance.predictiveBackEnabled && pagerBackEnabled) {
        pagerBackInProgress?.latestEvent?.progress ?: 0f
    } else 0f

    // NavDisplay has its own predictive handler for pushed routes, and the activity can animate
    // to home as well. When the preference is off, take over back with a plain high-priority
    // callback so no predictive gesture starts anywhere in the app. Dialogs keep their own
    // handlers; the pager root uses BackHandler below on older APIs.
    val blockPredictive = !appearance.predictiveBackEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !backDialogsOpen
    if (blockPredictive) {
        DisposableEffect(rootBackActivity, backStack.size, pagerState.settledPage, backDialogsOpen) {
            val callback = OnBackInvokedCallback {
                when {
                    backStack.size > 1 -> popRoute()
                    else -> handleRootBack()
                }
            }
            rootBackActivity?.onBackInvokedDispatcher?.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback,
            )
            onDispose {
                rootBackActivity?.onBackInvokedDispatcher?.unregisterOnBackInvokedCallback(callback)
            }
        }
    }
    // Miuix owns the cross-cutting effect layer: the device screen corner clips the sliding page on
    // a phone, while a wide-shell pane is not a screen edge and keeps square corners. The backdrop
    // fills whatever the scaled-down layers reveal so it reads as the page background.
    val navCornerRadius = rememberNavSystemCornerRadius()
    val navEffects = remember(wideLayout, navCornerRadius, pageBackground) {
        NavDisplayEffects(
            cornerClipRadius = if (wideLayout) 0.dp else navCornerRadius,
            backdropColor = pageBackground,
        )
    }
    // Secondary pages keep the rail visible and map back to the tab that owns them, so the
    // window-size change does not introduce a second navigation state. Tab destinations all
    // live in the pager under AppRoute(0), so only a pushed secondary route overrides the tab.
    val topRoute = (backStack.lastOrNull() as? AppRoute)?.page ?: 0
    val railPage = if (backStack.size > 1 && topRoute >= 3) when (topRoute) {
        6 -> 0
        7 -> 1
        9 -> 0
        10 -> 0
        else -> 2
    } else selectedTab
    val blurActive = appearance.blurEnabled && android.os.Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported()
    val modalBackdrop = if (blurActive) rememberLayerBackdrop() else null
    // The pane leaves empty space behind the expanded rail. Record the page color there too.
    val railBackdrop = if (blurActive && useGlassRail) rememberLayerBackdrop(backgroundColor = pageBackground) else null
    val moreMenuState = remember { MoreMenuState() }
    val useBackFix = appearance.predictiveBackEnabled && appearance.predictiveBackFix && Build.VERSION.SDK_INT >= 34
    if (useBackFix && rootBackActivity != null && !backDialogsOpen &&
        (pagerBackEnabled || backStack.size > 1 || moreMenuState.show) &&
        WindowInsets.ime.getBottom(LocalDensity.current) == 0
    ) {
        StarwishBackPreview(rootBackActivity)
    }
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
            listOf(tr("nav.home") to NavIcons[0], tr("account.title") to NavIcons[1], tr("settings.title") to NavIcons[2]).forEachIndexed { index, item ->
                NavigationRailItem(
                    selected = railPage == index,
                    onClick = { navigate(index) },
                    icon = item.second,
                    label = item.first,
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
      // cancellation and settling. Physical swipe directions must be selected explicitly for RTL.
      entry<AppRoute>(
          swipeDismiss = when {
              !appearance.predictiveBackEnabled -> NavSwipeDirection.None
              layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
              else -> NavSwipeDirection.LeftToRight
          },
      ) { route ->
        val page = if (route.page >= 3) route.page else selectedTab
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
        val backdrops = List(if (route.page < 3) 3 else 1) {
            if (blurActive) rememberLayerBackdrop {
                drawRect(pageBackground)
                drawContent()
            } else null
        }
        // The bottom bar samples the pager's stable parent, not an individual page.
        // A page's layer can be detached during tab animation or a rapid second tap.
        val bottomBackdrop = if (blurActive && !wideLayout && route.page < 3) rememberLayerBackdrop {
            drawRect(pageBackground)
            drawContent()
        } else null
        // The stock palette's primary is Miuix blue. In the default theme the selected tab stays
        // neutral instead, so the bottom bar matches the rest of the chrome (this reads as black in
        // the light theme and white in the dark one). Other accents keep colouring the selection.
        val navSelectedColor = if (appearance.accentIndex == 0) MiuixTheme.colorScheme.onBackground else accent
        val barColor = if (bottomBackdrop != null) Color.Transparent else pageBackground
        Scaffold(
          bottomBar = {
            val showBottomBar = !wideLayout && page < 3
            if (showBottomBar) {
                val navItems = listOf(tr("nav.home") to NavIcons[0], tr("account.title") to NavIcons[1],
                    tr("settings.title") to NavIcons[2])
                val navIndex = page
                when {
                    !useFloatingNav -> Box(Modifier.fillMaxWidth()
                        .then(if (bottomBackdrop != null) Modifier.textureBlur(bottomBackdrop, RectangleShape, BlurDefaults.BlurRadius,
                            colors = BlurDefaults.blurColors(blendColors = listOf(BlendColorEntry(pageBackground.copy(alpha = .8f))))) else Modifier)
                        .background(barColor)) {
                        NavigationBar(color = barColor) {
                            navItems.forEachIndexed { index, item ->
                                // NavigationBarItem already applies weight(1f) inside its RowScope.
                                NavigationBarItem(selected = navIndex == index, onClick = { navigate(index) },
                                    icon = item.second, label = item.first,
                                    colors = NavigationBarDefaults.navigationBarItemColors(selectedContentColor = navSelectedColor))
                            }
                        }
                    }
                    appearance.floatingNavBarStyle == 0 -> FloatingNavigationBar {
                        navItems.forEachIndexed { index, item ->
                            FloatingNavigationBarItem(selected = navIndex == index, onClick = { navigate(index) },
                                icon = item.second, label = item.first,
                                colors = NavigationBarDefaults.navigationBarItemColors(selectedContentColor = navSelectedColor))
                        }
                    }
                    useIosBar -> IosLiquidGlassNavigationBar(
                        items = navItems,
                        selectedIndex = navIndex,
                        onItemClick = { navigate(it) },
                        backdrop = bottomBackdrop,
                        isBlurActive = bottomBackdrop != null,
                        isDark = dark,
                        barBlurRadiusPx = iosBarBlurRadius.toFloat(),
                    )
                    else -> BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassNavigationBar(
                            items = navItems.map { (label, icon) -> GlassNavigationItem(icon, label, label) },
                            selectedIndex = navIndex,
                            onSelect = { navigate(it) },
                            backdrop = bottomBackdrop,
                            selectedColor = navSelectedColor,
                            modifier = Modifier.width(floatingGlassBarWidth(maxWidth)),
                        )
                    }
                }
            }
          },
          snackbarHost = { SnackbarHost(snackbarHostState) },
          containerColor = pageBackground,
          // Each page's TopAppBar owns the status-bar inset. Do not offset the pager.
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { padding ->
            val pageContent: @Composable (Int) -> Unit = { displayedPage ->
        val backdrop = backdrops[if (route.page < 3) displayedPage else 0]
        val contentScrollBehavior = MiuixScrollBehavior()
        val topBarScrollState = contentScrollBehavior.state
        val usesLazyList = displayedPage == 0 || displayedPage == 1 || displayedPage == 9
        val listState = if (usesLazyList) key(displayedPage) { rememberLazyListState() } else null
        val pageScrollState = key(displayedPage) { rememberScrollState() }
        val hasTopBarMenu = displayedPage in 6..7 || displayedPage in 9..10
        val contentUnderTopBar by remember(listState, pageScrollState, topBarScrollState, hasTopBarMenu) {
            derivedStateOf {
                val scrolled = listState?.canScrollBackward ?: pageScrollState.canScrollBackward
                // Short vault and sort lists can collapse the header without scrolling any rows.
                scrolled || topBarScrollState.overscrollOffset < -1f ||
                    (hasTopBarMenu && topBarScrollState.collapsedFraction > 0f)
            }
        }
        val onOverscrollChanged: (Float) -> Unit = remember(topBarScrollState) {
            { topBarScrollState.overscrollOffset = it }
        }
        var viewportTop by remember { mutableFloatStateOf(0f) }
        var viewportHeight by remember { mutableFloatStateOf(0f) }
        Scaffold(topBar = {
                StarwishTopAppBar(
                    glass = blurActive,
                    pageBackground = pageBackground,
                    title = when (displayedPage) { 0 -> tr("app.name"); 1 -> tr("account.title"); 2 -> tr("settings.title"); 4 -> tr("theme.title"); 5 -> tr("settings.import_export"); 6 -> tr("sort.goals_title"); 7 -> tr("sort.accounts_title"); 8 -> tr("settings.developer_options"); 9 -> tr("vault.title"); 10 -> tr("vault.sort_title"); else -> tr("about.title") },
                    backdrop = backdrop,
                    isContentScrolled = contentUnderTopBar,
                    progressiveBlur = backdrop != null,
                    bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
                    scrollBehavior = contentScrollBehavior,
                    titleAlpha = { if (useGlassRail) glassRailState.progress else 1f },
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
                            entries = listOf(DropdownEntry(listOf(DropdownItem(tr("sort.title"), onClick = { navigate(10) })))),
                            glassButton = blurActive,
                            floating = blurActive && contentUnderTopBar,
                        )
                    }
                },
                navigationIcon = {
                    if (displayedPage >= 3) {
                        val backDescription = if (displayedPage == 6 || displayedPage == 9) tr("common.back_to_goals")
                            else if (displayedPage == 10) tr("vault.back")
                            else if (displayedPage == 7) tr("common.back_to_accounts") else tr("common.back_to_settings")
                        val backContent: @Composable () -> Unit = {
                            Icon(iconBack, contentDescription = backDescription, modifier = Modifier.size(28.dp))
                        }
                        if (blurActive) GlassIconButton(onClick = { popRoute() }, content = backContent)
                        else IconButton(onClick = { popRoute() }, content = backContent)
                    }
                })
        }, containerColor = pageBackground) { pagePadding ->
        Box(Modifier.fillMaxSize().onGloballyPositioned {
            viewportTop = it.positionInWindow().y
            viewportHeight = it.size.height.toFloat()
        }
            .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
        // The wide layout pins content to an 880dp column, so it cannot use the page scaffold's
        // insets, yet a landscape camera cutout still occupies one edge. Take the largest of the
        // base margin, the scaffold inset and the cutout: the cutout is then applied exactly once
        // and the content never slides under the camera.
        val baseSide = if (wideLayout) 32.dp else 16.dp
        // The page itself stays edge-to-edge so it can scroll and slide past an expanded glass
        // rail; the centred 880dp column is produced by this padding instead of by narrowing the
        // scrollable, which keeps the cards exactly where they sat when the rail took a column.
        val columnGutter = ((contentPaneWidth - 880.dp) * 0.5f).coerceAtLeast(0.dp)
        val sideStart = railInset + columnGutter +
            maxOf(baseSide, pagePadding.calculateStartPadding(layoutDirection), cutoutStart)
        val sideEnd = columnGutter +
            maxOf(baseSide, pagePadding.calculateEndPadding(layoutDirection), cutoutEnd)
        // A balance read can start from a goal card, so its status and confirmation are shared by
        // the home page and the accounts page instead of living only where the read used to start.
        // The lazy lists need to know beforehand whether the panel draws anything: an empty item
        // would still take its arrangement spacing.
        val captureStatusShown = candidate != null ||
            (!webDavActive && request != null && request.expiresAt > System.currentTimeMillis())
        val captureStatus: @Composable () -> Unit = {
            val shown = candidate
            if (shown != null) {
                val account = accounts.firstOrNull { it.id == shown.accountId }
                Panel {
                    StatusPill(tr("accessibility.waiting_confirm"))
                    Text(account?.name ?: tr("account.error_already_deleted"), style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
                    Text("¥ ${Money.format(shown.balance)}", style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
                    if (captureTotal > 1) Note(tr("accessibility.queue_progress",
                        (captureTotal - captureQueue.size + 1).coerceAtLeast(1), captureTotal))
                    Note(tr("accessibility.recognized_at", timeLabel(shown.capturedAt)))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(text = tr("common.ignore"), onClick = { cancelCaptureQueue(); mutate { store.clearCandidate() } },
                            modifier = Modifier.weight(1f))
                        TextButton(text = tr("accessibility.confirm_sync"), onClick = { acceptCapturedBalance() },
                            enabled = account != null, modifier = Modifier.weight(1f),
                            colors = primaryTextButtonColors())
                    }
                }
            }
            if (!webDavActive && request != null && request.expiresAt > System.currentTimeMillis()) {
                Panel {
                    Text(tr("accessibility.waiting_page"), style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
                    if (captureTotal > 1) Note(tr("accessibility.queue_progress",
                        (captureTotal - captureQueue.size + 1).coerceAtLeast(1), captureTotal))
                    Note(tr("accessibility.read_steps_detail"))
                    TextButton(text = tr("accessibility.cancel_read"),
                        onClick = { cancelCaptureQueue(); mutate { store.cancelCapture() } })
                }
            }
        }
        // Full pane width: the glass rail is an overlay, so the scrollable must be able to run
        // under it. sideStart/sideEnd carry the rail inset and the wide column centring.
        val pageModifier = Modifier.fillMaxSize()
            .background(pageBackground)
            .overScrollVertical(onOffsetChanged = onOverscrollChanged)
            .nestedScroll(contentScrollBehavior.nestedScrollConnection)
        // The three card pages can hold 100 wishes or 50 accounts, so they build only the rows that
        // fit on screen. The other pages are short forms, and the sort pages keep the shared
        // ScrollState because their drag maths is expressed in scroll offsets.
        if (listState != null) {
            LazyColumn(modifier = pageModifier, state = listState,
                contentPadding = PaddingValues(start = sideStart, end = sideEnd,
                    top = pagePadding.calculateTopPadding(),
                    bottom = maxOf(padding.calculateBottomPadding(), pagePadding.calculateBottomPadding())),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Spacer(Modifier.height(2.dp)) }
                when (displayedPage) {
                    0 -> {
                        // 珍藏馆 keeps the finished wishes out of the active list (and the banner).
                        val activeGoals = goals.filter { !it.archived }
                        val goalCard: @Composable (SavingGoal) -> Unit = { goal ->
                            GoalCard(goal, accounts,
                                onEdit = { editingGoalId = goal.id; goalEditor = true },
                                onDelete = { deletingGoal = goal; deletingGoalVisible = true },
                                onSync = { updateGoalBalances(goal) },
                                onArchive = { archivingGoal = goal; archivingVisible = true },
                                collapseActions = appearance.collapseCardActions,
                                decimals = appearance.bannerDecimals)
                        }
                        item {
                            Overview(activeGoals, accounts, appearance, accent, deviceAccountName,
                                onOpenVault = { navigate(9) })
                        }
                        if (captureStatusShown) item { captureStatus() }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                SmallTitle(tr("home.goal_list"), insideMargin = SectionTitlePadding)
                                MoreMenu(description = tr("goal.menu"), entries = listOf(DropdownEntry(listOf(
                                    DropdownItem(tr("goal.new_goal"), onClick = { editingGoalId = null; goalEditor = true }),
                                    DropdownItem(tr("sort.title"), onClick = { navigate(6) }),
                                ))))
                            }
                        }
                        if (activeGoals.isEmpty()) {
                            item {
                                EmptyCard("star", tr("home.first_wish_here"), tr("goal.create_intro"), tr("goal.create_my_goal")) {
                                    editingGoalId = null; goalEditor = true
                                }
                            }
                        }
                        if (goalGrid) {
                            // Wider windows use two card columns; the sort page remains a single
                            // column because its drag maths is slot based.
                            items(activeGoals.chunked(2), key = { pair -> pair.first().id }) { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { goal -> Box(Modifier.weight(1f)) { goalCard(goal) } }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(activeGoals, key = { it.id }) { goal -> goalCard(goal) }
                        }
                    }
                    9 -> {
                        val vaultGoals = goals.filter { it.archived }
                        // While the vault is empty the caption sits under the large title (it is
                        // drawn by the top bar); the body then stays blank.
                        if (vaultGoals.isNotEmpty()) {
                            val vaultCard: @Composable (SavingGoal) -> Unit = { goal ->
                                GoalCard(goal, accounts,
                                    onEdit = { removingGoal = goal; removingVisible = true },
                                    onDelete = { deletingGoal = goal; deletingGoalVisible = true },
                                    onSync = {},
                                    onArchive = {},
                                    collapseActions = appearance.collapseCardActions,
                                    decimals = appearance.bannerDecimals)
                            }
                            if (goalGrid) {
                                items(vaultGoals.chunked(2), key = { pair -> pair.first().id }) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        pair.forEach { goal -> Box(Modifier.weight(1f)) { vaultCard(goal) } }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(vaultGoals, key = { it.id }) { goal -> vaultCard(goal) }
                            }
                        }
                    }
                    else -> {
                        val accountCard: @Composable (BankAccount) -> Unit = { account ->
                            // 读取小星余额 / 编辑 / 删除 live here in both layouts; the corner menu only
                            // decides whether they are rendered inline or folded away.
                            val readBalance = {
                                if (webDavActive) {
                                    if (webDavConnected) {
                                        readWebDav(listOf(account.id))
                                    } else beginWebDavRead(listOf(account.id))
                                } else capture(account)
                            }
                            Panel {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    IconTile("bank")
                                    Column(Modifier.weight(1f)) {
                                        Text(account.name, style = MiuixTheme.textStyles.title4.copy(fontSize = 19.sp), fontWeight = FontWeight.Bold, maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Text(tr(account.source), style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    }
                                    if (appearance.collapseCardActions) {
                                        MoreMenu(
                                            description = tr("account.menu"),
                                            iconSize = 20.dp,
                                            entries = listOf(DropdownEntry(listOf(
                                                DropdownItem(tr("accessibility.read_balance"), onClick = readBalance),
                                                DropdownItem(tr("common.edit"), onClick = { editingAccountId = account.id; accountEditor = true }),
                                                DropdownItem(tr("common.delete"), onClick = { deletingAccount = account; deletingAccountVisible = true }),
                                            ))),
                                        )
                                    }
                                }
                                Text("¥ ${Money.format(account.balance)}", style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
                                Text(tr("account.updated_at", timeLabel(account.updatedAt)), style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                if (!appearance.collapseCardActions) {
                                    // The read action names the source page, so it is longer than the other
                                    // two in every language: give it a full row and share the second row.
                                    TextButton(text = tr("accessibility.read_balance"), onClick = readBalance,
                                        modifier = Modifier.fillMaxWidth(), colors = primaryTextButtonColors())
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TextButton(text = tr("common.edit"), onClick = { editingAccountId = account.id; accountEditor = true },
                                            modifier = Modifier.weight(1f))
                                        TextButton(text = tr("common.delete"), onClick = { deletingAccount = account; deletingAccountVisible = true },
                                            modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        if (captureStatusShown) item { captureStatus() }
                        item {
                            Panel {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    XiaoxingIconTile()
                                    Column(Modifier.weight(1f)) {
                                        Text(tr("app.xiaoxing"), style = MiuixTheme.textStyles.title4.copy(fontSize = 19.sp), fontWeight = FontWeight.Bold)
                                        Text(when {
                                            webDavActive -> tr("account.webdav_read_summary")
                                            enabled -> tr("accessibility.read_enabled")
                                            else -> tr("accessibility.enable_read_summary")
                                        }, style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    }
                                    StatusPill(when {
                                        webDavActive -> if (webDavConnected) tr("account.webdav_connected")
                                            else tr("account.webdav_not_connected")
                                        enabled -> tr("accessibility.granted")
                                        else -> tr("accessibility.not_granted")
                                    })
                                }
                                if (!webDavActive) {
                                    Note(tr("accessibility.no_public_api_note"))
                                    Button(onClick = {
                                        if (enabled) {
                                            openReaderSettings()
                                            notify(tr("accessibility.disable_in_settings"))
                                        } else {
                                            disclosure = true
                                        }
                                    }, modifier = Modifier.fillMaxWidth(),
                                        colors = if (enabled) primaryButtonColors()
                                        else ButtonDefaults.buttonColors()) {
                                        Text(if (enabled) tr("accessibility.disable_service") else tr("accessibility.set_up_permission"))
                                    }
                                } else {
                                    Button(onClick = { beginWebDavRead() }, modifier = Modifier.fillMaxWidth(),
                                        colors = primaryButtonColors(), enabled = !webDavBusy) {
                                        Text(tr("webdav.button"))
                                    }
                                    if (webDavConnected) {
                                        Button(onClick = { readWebDav(chooseAccounts = false) }, modifier = Modifier.fillMaxWidth(), enabled = !webDavBusy) {
                                            Text(tr("webdav.reread"))
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                SmallTitle(tr("account.my_accounts"), insideMargin = SectionTitlePadding)
                                MoreMenu(description = tr("account.menu"), entries = listOf(DropdownEntry(listOf(
                                    DropdownItem(tr("account.add"), onClick = { editingAccountId = null; accountEditor = true }),
                                    DropdownItem(tr("sort.title"), onClick = { navigate(7) }),
                                ))))
                            }
                        }
                        if (accounts.isEmpty()) {
                            item {
                                EmptyCard("bank", tr("goal.connect_first"), tr("account.empty_intro"), tr("account.add_first_account")) {
                                    editingAccountId = null; accountEditor = true
                                }
                            }
                        }
                        if (accountGrid) {
                            items(accounts.chunked(2), key = { pair -> pair.first().id }) { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { account -> Box(Modifier.weight(1f)) { accountCard(account) } }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(accounts, key = { it.id }) { account -> accountCard(account) }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        } else {
            Column(pageModifier
                .verticalScroll(pageScrollState)
                .padding(start = sideStart, end = sideEnd,
                    top = pagePadding.calculateTopPadding(),
                    bottom = maxOf(padding.calculateBottomPadding(), pagePadding.calculateBottomPadding())),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(2.dp))
            when (displayedPage) {
                10 -> {
                    DisposableEffect(vaultSortQueue, vaultSort) {
                        onDispose {
                            vaultSort.finishDrag()
                            vaultSortQueue.flush()
                        }
                    }
                    vaultSort.order.value.forEach { id -> key(id) {
                        val goal = goalsById[id]
                        if (goal != null) {
                            SortCard(goal.title, Money.format(goal.target), goal.id, vaultSort.order,
                                pageScrollState, viewportTop, viewportHeight, vaultSort.drag,
                                onPersist = { ids -> saveManualSort(vaultSort, SortList.VAULT, ids) })
                        }
                    } }
                }
                6 -> {
                    DisposableEffect(goalSortQueue, goalSort) {
                        onDispose {
                            goalSort.finishDrag()
                            goalSortQueue.flush()
                        }
                    }
                    goalSort.order.value.forEach { id -> key(id) {
                        val goal = goalsById[id]
                        if (goal != null) {
                            SortCard(goal.title, Money.format(goal.target), goal.id, goalSort.order,
                                pageScrollState, viewportTop, viewportHeight, goalSort.drag,
                                onPersist = { ids -> saveManualSort(goalSort, SortList.GOALS, ids) })
                        }
                    } }
                }
                7 -> {
                    DisposableEffect(accountSortQueue, accountSort) {
                        onDispose {
                            accountSort.finishDrag()
                            accountSortQueue.flush()
                        }
                    }
                    accountSort.order.value.forEach { id -> key(id) {
                        val account = accountsById[id]
                        if (account != null) {
                            SortCard(account.name, Money.format(account.balance), account.id, accountSort.order,
                                pageScrollState, viewportTop, viewportHeight, accountSort.drag,
                                onPersist = { ids -> saveManualSort(accountSort, SortList.ACCOUNTS, ids) })
                        }
                    } }
                }
                2 -> {
                    if (quoteShown) {
                        // Tapping refreshes the quote, so the card carries Miuix's own press
                        // feedback (Card defaults to none) and says what it is doing: the
                        // sentence being read stays put while the new one loads, and a failed
                        // refresh is reported instead of looking like the tap did nothing.
                        Card(
                            Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            pressFeedbackType = PressFeedbackType.Sink,
                            showIndication = true,
                            onClick = if (quoteLoading) null else { { scope.launch { loadQuote() } } },
                        ) {
                            Text(
                                text = hitokoto ?: tr("settings.quote_loading"),
                                modifier = Modifier.fillMaxWidth(),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                            if (quoteLoading || quoteError) {
                                Text(
                                    text = if (quoteLoading) tr("settings.quote_refreshing")
                                        else tr("settings.quote_failed"),
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = if (quoteLoading) MiuixTheme.colorScheme.onSurfaceVariantSummary
                                        else MiuixTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    SmallTitle(text = tr("settings.language"), insideMargin = SectionTitlePadding)
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        GlassDropdownPreference(backdrop = modalBackdrop, title = tr("settings.language"),
                            summary = if (Languages.choice == AppLanguage.FollowSystem)
                                tr("settings.follow_system_language", Languages.current.nativeName)
                            else tr("settings.choose_language"),
                            items = AppLanguage.entries.map {
                                if (it == AppLanguage.FollowSystem) tr("settings.follow_system") else it.nativeName
                            },
                            selectedIndex = Languages.choice.ordinal,
                            onSelectedIndexChange = { value -> mutate {
                                store.saveLanguage(value)
                                Languages.set(AppLanguage.entries[value])
                            } })
                    }
                    SmallTitle(text = tr("settings.appearance"), insideMargin = SectionTitlePadding)
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        ArrowPreference(title = tr("theme.title"), summary = tr("settings.theme_summary"), onClick = { navigate(4) })
                        if (Languages.current.isChinese) {
                            SwitchPreference(title = tr("settings.quote_enable"), summary = tr("settings.quote_summary"),
                                checked = quoteEnabled,
                                onCheckedChange = { value -> mutate {
                                    store.saveQuoteEnabled(value)
                                    quoteChoice = value
                                } })
                        }
                    }
                    SmallTitle(text = tr("settings.backup"), insideMargin = SectionTitlePadding)
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        ArrowPreference(title = tr("settings.import_export"), summary = tr("settings.import_export_summary"), onClick = { navigate(5) })
                    }
                    SmallTitle(text = tr("settings.app"), insideMargin = SectionTitlePadding)
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        ArrowPreference(title = tr("about.title"), summary = tr("about.help_and_privacy"), onClick = { navigate(3) })
                        if (developerMode) {
                            ArrowPreference(title = tr("settings.developer_options"),
                                summary = tr("settings.developer_options_summary"), onClick = { navigate(8) })
                        }
                    }
                }
                4 -> {
                    ThemeModePicker(
                        wide = wideLayout,
                        dark = dark,
                        followSystem = appearance.themeMode == 0,
                        onSelectMode = { value -> mutate { store.saveAppearance(store.appearance().copy(themeMode = value)) } },
                    )
                    SmallTitle(text = tr("settings.theme"), insideMargin = SectionTitlePadding)
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        SwitchPreference(title = tr("theme.pure_black"), summary = tr("theme.pure_black_summary"),
                            checked = appearance.pureBlackBackground,
                            onCheckedChange = { value -> mutate { store.saveAppearance(store.appearance().copy(pureBlackBackground = value)) } })
                        SwitchPreference(title = tr("theme.blur"), summary = if (android.os.Build.VERSION.SDK_INT >= 33) tr("settings.blur_summary") else tr("theme.needs_android13"),
                            enabled = android.os.Build.VERSION.SDK_INT >= 33,
                            checked = appearance.blurEnabled,
                            onCheckedChange = { value -> mutate { store.saveAppearance(store.appearance().copy(blurEnabled = value)) } })
                        GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.accent"), summary = tr("theme.choose_accent"),
                            items = listOf(tr("theme.palette_default"), tr("theme.monet"), tr("theme.color_blue"), tr("theme.color_green"), tr("theme.color_orange"), tr("theme.color_purple")),
                            selectedIndex = appearance.accentIndex,
                            onSelectedIndexChange = { value -> mutate { store.saveAppearance(store.appearance().copy(accentIndex = value)) } })
                        AnimatedVisibility(
                            visible = appearance.accentIndex != 0,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            Column {
                                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.palette_style"), summary = tr("theme.monet_summary"),
                                    enabled = appearance.accentIndex >= 2 || (appearance.accentIndex == 1 && monetSeed != null),
                                    items = ThemePaletteStyle.entries.map { it.name }, selectedIndex = appearance.paletteStyle,
                                    onSelectedIndexChange = { value -> mutate { store.saveAppearance(store.appearance().copy(paletteStyle = value)) } })
                                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.color_spec"), summary = tr("theme.material3_palette"),
                                    enabled = appearance.accentIndex >= 2 || (appearance.accentIndex == 1 && monetSeed != null),
                                    items = listOf("2021", "2025"), selectedIndex = appearance.colorSpec,
                                    onSelectedIndexChange = { value -> mutate { store.saveAppearance(store.appearance().copy(colorSpec = value)) } })
                            }
                        }
                        SwitchPreference(title = tr("settings.floating_bar_enabled"), summary = tr("settings.floating_bar_summary"),
                            checked = appearance.floatingNavBar,
                            onCheckedChange = { value -> mutate { store.saveAppearance(store.appearance().copy(floatingNavBar = value)) } })
                        AnimatedVisibility(visible = appearance.floatingNavBar) {
                            Column {
                                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("settings.floating_bar_style"),
                                    items = listOf(tr("theme.nav_style_miuix"), tr("theme.nav_style_glass"), tr("theme.nav_style_ios")),
                                    selectedIndex = appearance.floatingNavBarStyle,
                                    onSelectedIndexChange = { value -> mutate { store.saveAppearance(store.appearance().copy(floatingNavBarStyle = value)) } })
                            }
                        }
                    }
                    SmallTitle(text = tr("nav.home"), insideMargin = SectionTitlePadding)
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        GlassDropdownPreference(backdrop = modalBackdrop, title = tr("home.banner"), items = listOf(tr("theme.light"), tr("theme.dark")),
                            selectedIndex = appearance.bannerStyle,
                            onSelectedIndexChange = { value -> mutate { store.saveAppearance(store.appearance().copy(bannerStyle = value)) } })
                        ArrowPreference(title = tr("settings.banner_decimals"),
                            summary = tr("settings.banner_decimals_summary", appearance.bannerDecimals),
                            onClick = {
                                bannerDecimalsDraft = appearance.bannerDecimals
                                bannerDecimalsSheet = true
                            })
                        // Keep the entry visible while the aggregate is on even if every wish was
                        // deleted; otherwise the user would have no way back to 自动选择.
                        if (goals.any { !it.archived } || appearance.bannerAllGoals) GlassDropdownPreference(backdrop = modalBackdrop, title = tr("home.banner_goal"),
                            items = listOf(tr("theme.auto"), tr("theme.all_goals")) + goals.filter { !it.archived }.map { it.title },
                            selectedIndex = when {
                                appearance.bannerAllGoals -> 1
                                else -> goals.filter { !it.archived }.indexOfFirst { it.id == appearance.featuredGoalId }
                                    .let { if (it < 0) 0 else it + 2 }
                            },
                            onSelectedIndexChange = { value ->
                                mutate {
                                    store.saveAppearance(store.appearance().copy(
                                        bannerAllGoals = value == 1,
                                        featuredGoalId = if (value >= 2) goals[value - 2].id else ""))
                                }
                            })
                        SwitchPreference(title = tr("settings.collapse_card_actions"), summary = tr("settings.collapse_card_actions_summary"),
                            checked = appearance.collapseCardActions,
                            onCheckedChange = { value -> mutate { store.saveAppearance(store.appearance().copy(collapseCardActions = value)) } })
                        SwitchPreference(title = tr("settings.predictive_back"), summary = tr("settings.predictive_back_summary"),
                            checked = appearance.predictiveBackEnabled,
                            onCheckedChange = { value -> mutate { store.saveAppearance(store.appearance().copy(predictiveBackEnabled = value)) } })
                        if (appearance.predictiveBackEnabled && Build.VERSION.SDK_INT >= 34) {
                            SwitchPreference(title = tr("settings.predictive_back_fix"), summary = tr("settings.predictive_back_fix_summary"),
                                checked = appearance.predictiveBackFix,
                                onCheckedChange = { value -> mutate { store.saveAppearance(store.appearance().copy(predictiveBackFix = value)) } })
                        }
                    }
                    GlassBottomSheet(
                        backdrop = modalBackdrop,
                        progressiveBlur = true,
                        show = bannerDecimalsSheet,
                        title = tr("settings.banner_decimals"),
                        startAction = {
                            GlassIconButton(onClick = { bannerDecimalsSheet = false }) {
                                Icon(iconClose, contentDescription = tr("common.cancel"),
                                    tint = MiuixTheme.colorScheme.onBackground)
                            }
                        },
                        endAction = {
                            GlassIconButton(onClick = {
                                mutate { store.saveAppearance(store.appearance().copy(bannerDecimals = bannerDecimalsDraft)) }
                                bannerDecimalsSheet = false
                            }) {
                                Icon(iconOk, contentDescription = tr("common.confirm"),
                                    tint = MiuixTheme.colorScheme.onBackground)
                            }
                        },
                        onDismissRequest = { bannerDecimalsSheet = false },
                        insideMargin = DpSize(24.dp, 48.dp),
                    ) { innerPadding ->
                        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr("settings.banner_decimals_hint"), modifier = Modifier.weight(1f),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    Text(tr("settings.banner_decimals_value", bannerDecimalsDraft),
                                        style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = bannerDecimalsDraft.toFloat(),
                                    onValueChange = { raw ->
                                        val next = raw.roundToInt().coerceIn(0, 5)
                                        if (next != bannerDecimalsDraft) {
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            bannerDecimalsDraft = next
                                        }
                                    },
                                    modifier = Modifier.pointerInput(Unit) {
                                        val sliderSize = size
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                            waitForUpOrCancellation(pass = PointerEventPass.Initial) ?: return@awaitEachGesture
                                            val thumbRadius = sliderSize.height / 2f
                                            val available = (sliderSize.width - 2f * thumbRadius).coerceAtLeast(1f)
                                            val fraction = ((down.position.x - thumbRadius) / available).coerceIn(0f, 1f)
                                            val next = (fraction * 5f).roundToInt().coerceIn(0, 5)
                                            if (next != bannerDecimalsDraft) {
                                                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                bannerDecimalsDraft = next
                                            }
                                        }
                                    },
                                    valueRange = 0f..5f,
                                    steps = 4,
                                    showKeyPoints = true,
                                    keyPoints = listOf(0f, 1f, 2f, 3f, 4f, 5f),
                                    hapticEffect = SliderDefaults.SliderHapticEffect.None,
                                )
                            }
                        }
                        }
                    }
                }
                5 -> {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        ArrowPreference(title = tr("backup.export"), summary = tr("backup.export_summary"),
                            enabled = !backupBusy, onClick = {
                                exportLauncher.launch("starswish-backup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())}.json")
                            })
                        ArrowPreference(title = tr("backup.import"), summary = tr("settings.import_export_summary_short"),
                            enabled = !backupBusy, onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })
                    }
                    if (backupBusy) Note(tr("backup.processing"))
                    SmallTitle(tr("common.notice"), insideMargin = SectionTitlePadding)
                    Panel {
                        Note(tr("backup.plain_json_note"))
                        Note(tr("backup.excludes_note"))
                    }
                }
                3 -> {
                    Panel {
                        Box(Modifier.squircleClip(cornerRadius = 15.dp).clickable {
                            aboutIconTaps++
                            if (aboutIconTaps >= 10 && !store.developerModeEnabled()) {
                                aboutIconTaps = 0
                                if (mutate { store.setDeveloperMode(true) }) notify(tr("webdav.developer_enabled"))
                            }
                        }) { IconTile("star") }
                        Text(tr("app.name_full"), style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
                        Text("$versionName  /  ${tr("about.made_by_kelsuita")}",
                            style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        ArrowPreference(title = tr("about.github_link"), summary = tr("about.project_note"), onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/kelsuita/Starwish")))
                        })
                        ArrowPreference(title = tr("about.donate"), summary = tr("about.donate_summary"), onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://afdian.com/a/kelsuita")))
                        })
                    }
                    SmallTitle(tr("accessibility.steps"), insideMargin = SectionTitlePadding)
                    Panel {
                        HelpStep("01", tr("account.add"), tr("account.name_must_match"))
                        HelpStep("02", tr("goal.create_wish"), tr("goal.form_intro"))
                        HelpStep("03", tr("accessibility.read_and_confirm"), tr("accessibility.read_help"))
                    }
                    SmallTitle(tr("about.data_stays_local"), insideMargin = SectionTitlePadding)
                    Panel {
                        Note(tr("about.privacy_note"))
                        Note(tr("accessibility.read_privacy_note"))
                        TextButton(text = tr("accessibility.manage_permission"), onClick = { disclosure = true },
                            modifier = Modifier.fillMaxWidth())
                    }
                    SmallTitle(tr("goal.how_progress_works"), insideMargin = SectionTitlePadding)
                    Panel {
                        Note(tr("goal.calc_help_balance"))
                        Note(tr("goal.edit_help"))
                    }
                    Button(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://cxincx.com/support/scheme.html")))
                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("about.xiaoxing_docs")) }
                }
                8 -> {
                    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        SwitchPreference(title = tr("settings.developer_options"),
                            summary = tr("settings.developer_options_summary"),
                            checked = developerMode,
                            onCheckedChange = { value -> mutate { store.setDeveloperMode(value) } })
                    }
                    if (developerMode) {
                        SmallTitle(text = tr("settings.developer_accounts"), insideMargin = SectionTitlePadding)
                        Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                            SwitchPreference(title = tr("settings.webdav_balance"),
                                summary = tr("settings.webdav_balance_summary"),
                                checked = webDavMode,
                                onCheckedChange = { value -> mutate { store.setWebDavBalanceEnabled(value) } })
                        }
                        SmallTitle(text = tr("settings.developer_interface"), insideMargin = SectionTitlePadding)
                        IosBarBlurPreference(
                            enabled = useIosBar && !wideLayout && blurActive,
                            radius = iosBarBlurRadius,
                            onRadiusChange = { iosBarBlurRadius = it },
                            onRadiusChangeFinished = { store.setIosBarBlurRadius(iosBarBlurRadius) },
                        )
                        SmallTitle(text = tr("settings.developer_more_info"), insideMargin = SectionTitlePadding)
                        Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                            // Informational only: which branch and commit this copy was built from.
                            BasicComponent(
                                title = tr("settings.developer_branch"),
                                endActions = {
                                    Text(BuildConfig.BUILD_CHANNEL, style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                },
                            )
                            BasicComponent(
                                title = tr("settings.developer_commit"),
                                endActions = {
                                    Text(BuildConfig.BUILD_COMMIT, style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        }
        }
        }
        }
        Box(Modifier.fillMaxSize()
            .then(if (route.page < 3 && selectedTab != 0) Modifier.graphicsLayer {
                translationX = size.width * (if (useBackFix) 0.32f else 0.06f) * backProgress *
                    (if (useBackFix && pagerBackInProgress?.latestEvent?.swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1)
                scaleX = 1f - (if (useBackFix) 0.12f else 0.04f) * backProgress
                scaleY = scaleX
            } else Modifier)) {
        Box(Modifier.fillMaxSize()
            .then(if (bottomBackdrop != null) Modifier.layerBackdrop(bottomBackdrop) else Modifier)) {
                if (route.page >= 3) pageContent(route.page)
                else HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().pagerGestureOverride(pagerState, pagerFlingBehavior),
                    userScrollEnabled = false,
                    pageNestedScrollConnection = PagerGestureNestedScrollConnection,
                    flingBehavior = pagerFlingBehavior,
                    verticalAlignment = Alignment.Top,
                    beyondViewportPageCount = 0,
                ) { displayedPage -> pageContent(displayedPage) }
            }
        }
        GlassBottomSheet(
            backdrop = modalBackdrop,
            progressiveBlur = true,
            show = webDavSheet,
            title = tr("webdav.title"),
            startAction = { SheetAction(iconClose, tr("common.cancel")) { webDavSheet = false } },
            endAction = { SheetAction(iconOk, tr("common.confirm"), enabled = !webDavBusy) { readWebDav() } },
            onDismissRequest = { if (!webDavBusy) webDavSheet = false },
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
            insideMargin = DpSize(24.dp, 48.dp),
        ) { innerPadding ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)) {
                SmallTitle(text = tr("webdav.account_config"), insideMargin = SectionTitlePadding)
                GlassCard(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                    ),
                ) {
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
                if (webDavBusy) Text(tr("webdav.reading"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
            insideMargin = DpSize(24.dp, 48.dp),
        ) { innerPadding ->
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("webdav.picker_summary"), modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                GlassCard(Modifier.fillMaxWidth()) {
                    val remainingSlots = webDavPickerRemainingSlots()
                    webDavPicker.forEach { option ->
                        val note = WebDavAccountSelection.selectionNote(option, webDavPickerSelection, remainingSlots)
                        val amount = "¥ ${Money.format(option.cents)}"
                        CheckboxPreference(
                            title = option.name,
                            summary = when {
                                note != null -> "$amount · ${tr(note)}"
                                option.creates -> "$amount · ${tr("webdav.picker_create")}"
                                else -> amount
                            },
                            checked = option.id in webDavPickerSelection,
                            enabled = note == null,
                        onCheckedChange = { checked ->
                                if (!checked) webDavPickerSelection -= option.id
                                else if (WebDavAccountSelection.selectionNote(option, webDavPickerSelection,
                                        webDavPickerRemainingSlots()) == null) {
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
            insideMargin = DpSize(24.dp, 48.dp),
        ) { innerPadding ->
            val plan = webDavPlan
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()).padding(innerPadding),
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
                                Text("¥ ${Money.format(change.before)} → ¥ ${Money.format(change.after)}",
                                    style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold)
                            }
                        }
                        plan?.additions?.forEach { addition ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(addition.name, style = MiuixTheme.textStyles.body1, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f))
                                Text("${tr("webdav.new_account")} ¥ ${Money.format(addition.cents)}",
                                    style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        }
      }
    }
    }
    }
    }
    if (useGlassRail) {
        val navItems = listOf(tr("nav.home"), tr("account.title"), tr("settings.title"))
        GlassNavigationRail(
            items = navItems.mapIndexed { index, label -> GlassNavigationItem(NavIcons[index], label, label) },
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
    DialogHost(importVisible) { finished ->
        pendingBackup?.let { backup ->
            AppDialog(
                show = importVisible,
                title = tr("backup.import_title"),
                onDismiss = { if (!backupBusy) importVisible = false },
                onDismissFinished = { pendingBackupJson = null; finished() },
            ) {
                Note(tr("backup.confirm_summary", backup.accounts.size, backup.goals.size))
                if (backup.exportedAt > 0L) {
                    val date = java.text.DateFormat.getDateTimeInstance().format(Date(backup.exportedAt))
                    Note(tr("backup.created_at", date))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { importVisible = false },
                        enabled = !backupBusy, modifier = Modifier.weight(1f))
                    DialogAction(text = tr("backup.confirm_import"), onClick = {
                        scope.launch {
                            backupBusy = true
                            try {
                                invalidateSortUndo()
                                goalSortQueue.flush()
                                vaultSortQueue.flush()
                                accountSortQueue.flush()
                                sortCommitLock.withLock {
                                    withContext(Dispatchers.IO) { store.importBackup(backup) }
                                    goalSortQueue.revision++
                                    vaultSortQueue.revision++
                                    accountSortQueue.revision++
                                }
                                sortDataVersion++
                                iosBarBlurRadius = store.iosBarBlurRadius()
                                hitokoto = backup.hitokoto
                                quoteChoice = backup.quoteEnabled
                                Languages.set(AppLanguage.entries[backup.language])
                                importVisible = false
                                refresh()
                                notify(tr("backup.imported"))
                            } catch (error: Exception) {
                                if (error is CancellationException) throw error
                                notify(tr("backup.import_failed", error.message ?: tr("common.save_failed")))
                            } finally { backupBusy = false }
                        }
                    }, enabled = !backupBusy, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary)
                }
            }
        }
    }
    DialogHost(goalEditor) { finished ->
        GoalEditor(
            show = goalEditor,
            existing = editingGoal,
            accounts = accounts,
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
        ) {
            Note(tr("accessibility.enable_in_settings_note"))
            Note(tr("accessibility.permission_summary"))
            Note(tr("accessibility.privacy_detail"))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(text = tr("common.not_now"), onClick = { disclosure = false }, modifier = Modifier.weight(1f))
                DialogAction(text = tr("accessibility.learn_and_open_settings"), onClick = {
                    disclosure = false
                    openReaderSettings()
                }, modifier = Modifier.weight(1f), role = GlassDialogButtonRole.Primary)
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
                Note(if (webDavActive) tr("goal.bittersweet_webdav") else tr("goal.bittersweet_local"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = { archivingVisible = false },
                        modifier = Modifier.weight(1f))
                    DialogAction(text = tr("goal.cheer"), onClick = {
                        if (mutate {
                                store.saveGoal(goal.copy(archived = true, archivedAt = System.currentTimeMillis()))
                            }) {
                            archivingVisible = false
                            if (webDavActive) vaultRefreshRequest++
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
                        if (mutate { store.deleteGoal(goal.id) }) deletingGoalVisible = false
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
                        } else if (mutate { store.deleteAccount(account.id) }) {
                            deletingAccountVisible = false
                        }
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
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
                        if (mutate { store.deleteAccount(account.id) }) accountDeleteStep2 = false
                    }, modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive)
                }
            }
        }
    }
}
}
}
}

/**
 * The page top bar in either of Miuix 0.9.5's two official styles. [glass] selects the OS4 glass
 * bar; otherwise the origin style is used, which is the plain [TopAppBar] branch of the demo's
 * AdaptiveTopAppBar: the page colour painted behind a transparent bar, the same scroll behavior
 * and the same obstruction wiring. The glass band only reads with blur behind it, so turning
 * blur off falls back to the origin bar instead of showing a flat glass surface.
 */
@Composable
private fun StarwishTopAppBar(
    title: String,
    glass: Boolean,
    pageBackground: Color,
    backdrop: Backdrop?,
    isContentScrolled: Boolean,
    progressiveBlur: Boolean,
    bandBrush: Brush,
    scrollBehavior: ScrollBehavior,
    titleAlpha: () -> Float,
    centerObstructionStart: Dp,
    contentModifier: Modifier,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    bottomContent: @Composable () -> Unit,
) {
    if (glass) {
        GlassTopAppBar(
            title = title,
            backdrop = backdrop,
            isContentScrolled = isContentScrolled,
            progressiveBlur = progressiveBlur,
            bandBrush = bandBrush,
            scrollBehavior = scrollBehavior,
            titleAlpha = titleAlpha,
            centerObstructionStart = centerObstructionStart,
            contentModifier = contentModifier,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            title = title,
            modifier = Modifier.background(pageBackground).then(contentModifier),
            expandable = true,
            color = Color.Transparent,
            scrollBehavior = scrollBehavior,
            centerObstructionStart = centerObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}
