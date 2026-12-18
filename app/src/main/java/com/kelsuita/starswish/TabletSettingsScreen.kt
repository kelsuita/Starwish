@file:OptIn(ExperimentalScrollBarApi::class)

package com.kelsuita.starswish

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AboutBackground
import com.kelsuita.starswish.ui.LocalSettingsScrollState
import com.kelsuita.starswish.ui.LocalSettingsViewportHeight
import com.kelsuita.starswish.ui.LocalSettingsViewportTop
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.ui.fullWidthItem
import com.kelsuita.starswish.ui.iconBack
import com.kelsuita.starswish.ui.iconRefresh
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val SETTINGS_SECONDARY_ROOTS = setOf(4, 13, 5, 22, 17, 21, 16, 8)

private val SETTINGS_PARENT_ROOT = mapOf(
    11 to 4,
    12 to 4,
    15 to 13,
    19 to 22,
    23 to 22,
    14 to 16,
)

internal fun isSettingsRoute(page: Int): Boolean =
    page in SETTINGS_SECONDARY_ROOTS || page in SETTINGS_PARENT_ROOT

internal fun settingsRootFor(page: Int): Int =
    SETTINGS_PARENT_ROOT[page] ?: if (page in SETTINGS_SECONDARY_ROOTS) page else 4

internal fun settingsStackForTarget(targetPage: Int): List<Int> = when {
    targetPage in SETTINGS_PARENT_ROOT -> listOf(SETTINGS_PARENT_ROOT.getValue(targetPage), targetPage)
    targetPage in SETTINGS_SECONDARY_ROOTS -> listOf(targetPage)
    else -> listOf(4)
}

@Composable
internal fun settingsPageTitle(page: Int): String = when (page) {
    4 -> tr("theme.title")
    5 -> tr("settings.import_export")
    8 -> tr("settings.developer_options")
    11 -> tr("theme.font")
    12 -> tr("settings.navigation")
    13 -> tr("settings.quote")
    14 -> tr("about.credits")
    15 -> tr("settings.favorite_quotes")
    16 -> tr("about.title")
    17 -> tr("notify.title")
    19 -> tr("backup.webdav_title")
    21 -> tr("settings.security_privacy")
    22 -> tr("settings.backup_sync")
    23 -> tr("backup.local_title")
    else -> tr("settings.title")
}

@Composable
internal fun TabletSettingsScreen(
    paneStack: List<Int>,
    settingsSearchState: SettingsSearchState,
    settingsSearchScope: SettingsSearchScope,
    outerPadding: PaddingValues,
    railInset: Dp,
    contentPaneWidth: Dp,
    cutoutStart: Dp,
    cutoutEnd: Dp,
    useGlassRail: Boolean,
    glassRailExpanded: Boolean,
    glassRailProgress: Float,
    glassRailCollapsedWidth: Dp,
    glassRailCollapsedStart: Dp,
    pageBackground: Color,
    blurActive: Boolean,
    dynamicBackground: Boolean,
    dark: Boolean,
    navBarInteracting: Boolean,
    paneBackEnabled: Boolean,
    searchBackEnabled: Boolean,
    hasFavoriteQuotes: Boolean,
    quoteLoading: Boolean,
    onRefreshQuote: () -> Unit,
    onClearFavorites: () -> Unit,
    onPopRight: () -> Unit,
    onCollapseSearch: () -> Unit,
    onSelectSearchEntry: (SettingsSearchEntry) -> Unit,
    directoryContent: @Composable ColumnScope.(selectedRoute: Int?) -> Unit,
    favoritesGridContent: LazyGridScope.() -> Unit,
    detailContent: @Composable ColumnScope.(
        page: Int,
        scrollState: ScrollState,
        viewportHeight: Float,
        aboutBackdrop: LayerBackdrop?,
        onAboutHeaderHeightChange: (Int) -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Register pane back before search back so BackInterceptor's LIFO stack closes active search first.
    InterceptBack(enabled = paneBackEnabled, onBack = onPopRight)
    InterceptBack(enabled = searchBackEnabled, onBack = onCollapseSearch)

    val leftPaneWidth = (contentPaneWidth * 0.36f).coerceIn(260.dp, 360.dp)
    val selectedRoot = settingsRootFor(paneStack.firstOrNull() ?: 4)

    Row(modifier = modifier.fillMaxSize().background(pageBackground)) {
        TabletSettingsLeftPane(
            selectedRoot = selectedRoot,
            leftPaneWidth = leftPaneWidth,
            settingsSearchState = settingsSearchState,
            settingsSearchScope = settingsSearchScope,
            outerPadding = outerPadding,
            railInset = railInset,
            cutoutStart = cutoutStart,
            useGlassRail = useGlassRail,
            glassRailExpanded = glassRailExpanded,
            glassRailProgress = glassRailProgress,
            glassRailCollapsedWidth = glassRailCollapsedWidth,
            glassRailCollapsedStart = glassRailCollapsedStart,
            pageBackground = pageBackground,
            blurActive = blurActive,
            dark = dark,
            navBarInteracting = navBarInteracting,
            onSelectSearchEntry = onSelectSearchEntry,
            directoryContent = directoryContent,
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(MiuixTheme.colorScheme.dividerLine),
        )
        TabletSettingsRightPane(
            paneStack = paneStack,
            outerPadding = outerPadding,
            cutoutEnd = cutoutEnd,
            pageBackground = pageBackground,
            blurActive = blurActive,
            dynamicBackground = dynamicBackground,
            dark = dark,
            navBarInteracting = navBarInteracting,
            hasFavoriteQuotes = hasFavoriteQuotes,
            quoteLoading = quoteLoading,
            onRefreshQuote = onRefreshQuote,
            onClearFavorites = onClearFavorites,
            onPopRight = onPopRight,
            favoritesGridContent = favoritesGridContent,
            detailContent = detailContent,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun TabletSettingsLeftPane(
    selectedRoot: Int,
    leftPaneWidth: Dp,
    settingsSearchState: SettingsSearchState,
    settingsSearchScope: SettingsSearchScope,
    outerPadding: PaddingValues,
    railInset: Dp,
    cutoutStart: Dp,
    useGlassRail: Boolean,
    glassRailExpanded: Boolean,
    glassRailProgress: Float,
    glassRailCollapsedWidth: Dp,
    glassRailCollapsedStart: Dp,
    pageBackground: Color,
    blurActive: Boolean,
    dark: Boolean,
    navBarInteracting: Boolean,
    onSelectSearchEntry: (SettingsSearchEntry) -> Unit,
    directoryContent: @Composable ColumnScope.(selectedRoute: Int?) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val leftBackdrop = if (blurActive) rememberLayerBackdrop(backgroundColor = pageBackground) else null
    val leftScrollBehavior = MiuixScrollBehavior()
    val leftTopBarState = leftScrollBehavior.state
    val leftScrollState = rememberScrollState()

    val leftUnderTopBar by remember(leftScrollState, leftTopBarState) {
        derivedStateOf {
            leftScrollState.canScrollBackward || leftTopBarState.overscrollOffset < -1f
        }
    }
    val searchContentAlpha by animateFloatAsState(
        targetValue = if (settingsSearchState.expanded) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "tabletSettingsSearchContentAlpha",
    )

    LaunchedEffect(settingsSearchState.expanded) {
        if (settingsSearchState.expanded) {
            leftScrollBehavior.state.heightOffset = leftScrollBehavior.state.heightOffsetLimit
        } else {
            settingsSearchState.query = ""
        }
    }
    val searchMaterialThresholdPx = with(density) { 10.dp.roundToPx() }
    LaunchedEffect(leftScrollState, searchMaterialThresholdPx) {
        snapshotFlow {
            leftScrollState.value > searchMaterialThresholdPx || leftTopBarState.overscrollOffset < -1f
        }.collect { settingsSearchState.listScrolled = it }
    }

    val leftSidePadding = 20.dp
    val leftTitleExtra = (leftSidePadding - TopAppBarDefaults.TitlePadding).coerceAtLeast(0.dp)

    Box(
        modifier = Modifier
            .width(railInset + leftPaneWidth)
            .fillMaxHeight()
            .clipToBounds()
            .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.End)),
    ) {
        Scaffold(
            topBar = {
                StarwishTopAppBar(
                    glass = blurActive,
                    pageBackground = pageBackground,
                    title = tr("settings.title"),
                    subtitle = "",
                    expandable = false,
                    backdrop = leftBackdrop,
                    isContentScrolled = leftUnderTopBar,
                    progressiveBlur = leftBackdrop != null,
                    bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
                    scrollBehavior = leftScrollBehavior,
                    titleAlpha = { if (useGlassRail) glassRailProgress else 1f },
                    centerObstructionStart = if (useGlassRail && !glassRailExpanded && glassRailCollapsedWidth > 0.dp) {
                        glassRailCollapsedStart
                    } else Dp.Unspecified,
                    contentModifier = Modifier.padding(start = railInset + leftTitleExtra),
                    navigationIcon = {},
                    actions = {},
                    bottomContent = {},
                )
            },
            containerColor = pageBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { leftPadding ->
            val sideStart = railInset + maxOf(leftSidePadding, leftPadding.calculateStartPadding(layoutDirection), cutoutStart)
            val sideEnd = 16.dp
            val contentPadding = PaddingValues(
                start = sideStart,
                end = sideEnd,
                top = leftPadding.calculateTopPadding(),
                bottom = maxOf(outerPadding.calculateBottomPadding(), leftPadding.calculateBottomPadding()),
            )
            val onOverscrollChanged: (Float) -> Unit = remember(leftTopBarState) {
                { leftTopBarState.overscrollOffset = it }
            }
            val leftScrollAdapter = rememberScrollBarAdapter(leftScrollState)

            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (leftBackdrop != null) Modifier.layerBackdrop(leftBackdrop) else Modifier),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBackground)
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = onOverscrollChanged)
                            .nestedScroll(leftScrollBehavior.nestedScrollConnection)
                            .graphicsLayer { alpha = searchContentAlpha }
                            .verticalScroll(leftScrollState, enabled = !navBarInteracting, overscrollEffect = null)
                            .padding(contentPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(SettingsSearchBarBlockHeight))
                        directoryContent(selectedRoot)
                        Spacer(Modifier.height(8.dp))
                    }
                    VerticalScrollBar(
                        adapter = leftScrollAdapter,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        trackPadding = contentPadding,
                    )
                }

                val searchResults = if (settingsSearchState.expanded) {
                    searchSettings(settingsSearchState.query, settingsSearchIndex(settingsSearchScope))
                } else {
                    emptyList()
                }
                if (settingsSearchState.expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent().changes.forEach { it.consume() }
                                    }
                                }
                            },
                    )
                }
                SettingsSearchOverlay(
                    visible = settingsSearchState.expanded,
                    groups = searchResults,
                    query = settingsSearchState.query,
                    contentPadding = PaddingValues(
                        start = sideStart,
                        end = sideEnd,
                        top = leftPadding.calculateTopPadding() + SettingsSearchBarBlockHeight + 4.dp,
                        bottom = maxOf(outerPadding.calculateBottomPadding(), leftPadding.calculateBottomPadding()) + 16.dp,
                    ),
                    onEntryClick = { entry ->
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onSelectSearchEntry(entry)
                    },
                )
                SettingsSearchHeader(
                    state = settingsSearchState,
                    backdrop = leftBackdrop,
                    blurActive = blurActive,
                    isDark = dark,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = leftPadding.calculateTopPadding(),
                            start = sideStart,
                            end = sideEnd,
                        ),
                )
            }
        }
    }
}

@Composable
private fun TabletSettingsRightPane(
    paneStack: List<Int>,
    outerPadding: PaddingValues,
    cutoutEnd: Dp,
    pageBackground: Color,
    blurActive: Boolean,
    dynamicBackground: Boolean,
    dark: Boolean,
    navBarInteracting: Boolean,
    hasFavoriteQuotes: Boolean,
    quoteLoading: Boolean,
    onRefreshQuote: () -> Unit,
    onClearFavorites: () -> Unit,
    onPopRight: () -> Unit,
    favoritesGridContent: LazyGridScope.() -> Unit,
    detailContent: @Composable ColumnScope.(
        page: Int,
        scrollState: ScrollState,
        viewportHeight: Float,
        aboutBackdrop: LayerBackdrop?,
        onAboutHeaderHeightChange: (Int) -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .background(pageBackground)
            .clipToBounds()
            .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
    ) {
        val rightPaneWidth = maxWidth
        AnimatedContent(
            targetState = paneStack,
            transitionSpec = {
                val push = targetState.size > initialState.size
                val pop = targetState.size < initialState.size
                val spec = when {
                    push -> (slideInHorizontally(animationSpec = tween(220)) { it / 5 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(220)) { -it / 8 } + fadeOut(tween(180)))
                    pop -> (slideInHorizontally(animationSpec = tween(220)) { -it / 8 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(220)) { it / 5 } + fadeOut(tween(180)))
                    else -> fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                }
                spec using SizeTransform(clip = false)
            },
            label = "tabletSettingsRightPane",
        ) { stack ->
            val rightPage = stack.lastOrNull() ?: 4
            val rightBackdrop = if (blurActive) rememberLayerBackdrop(backgroundColor = pageBackground) else null
            val rightScrollBehavior = MiuixScrollBehavior()
            val rightTopBarState = rightScrollBehavior.state
            val rightGridState = if (rightPage == 15) rememberLazyGridState() else null
            val rightScrollState = rememberScrollState()
            val hasTopBarMenu = rightPage == 15 && hasFavoriteQuotes
            val rightUnderTopBar by remember(rightGridState, rightScrollState, rightTopBarState, hasTopBarMenu) {
                derivedStateOf {
                    val scrolled = rightGridState?.canScrollBackward ?: rightScrollState.canScrollBackward
                    scrolled || rightTopBarState.overscrollOffset < -1f ||
                        (hasTopBarMenu && rightTopBarState.collapsedFraction > 0f)
                }
            }
            val aboutTitleAlpha by remember(rightPage, rightScrollState, density) {
                derivedStateOf {
                    val start = with(density) { 144.dp.roundToPx() }
                    val fade = with(density) { 48.dp.roundToPx() }
                    ((rightScrollState.value - start).toFloat() / fade).coerceIn(0f, 1f)
                }
            }
            val onOverscrollChanged: (Float) -> Unit = remember(rightTopBarState) {
                { rightTopBarState.overscrollOffset = it }
            }
            var viewportTop by remember { mutableFloatStateOf(0f) }
            var viewportHeight by remember { mutableFloatStateOf(0f) }
            var aboutHeaderHeight by remember { mutableIntStateOf(0) }
            val aboutEffectActive = rightPage == 16 &&
                android.os.Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported()
            val aboutFadeDistance = aboutHeaderHeight + with(density) { 126.dp.roundToPx() }
            val aboutGradientGone by remember(rightScrollState, aboutFadeDistance) {
                derivedStateOf { aboutFadeDistance > 0 && rightScrollState.value >= aboutFadeDistance }
            }

            val columnGutter = ((rightPaneWidth - 880.dp) * 0.5f).coerceAtLeast(0.dp)
            val rightBarPadding = columnGutter + 24.dp
            val barExtra = (rightBarPadding - TopAppBarDefaults.TitlePadding).coerceAtLeast(0.dp)

            Scaffold(
                topBar = {
                    StarwishTopAppBar(
                        glass = blurActive,
                        pageBackground = when {
                            !aboutEffectActive || blurActive -> pageBackground
                            aboutGradientGone -> MiuixTheme.colorScheme.surface
                            else -> Color.Transparent
                        },
                        title = settingsPageTitle(rightPage),
                        subtitle = "",
                        expandable = false,
                        backdrop = rightBackdrop,
                        isContentScrolled = rightUnderTopBar,
                        progressiveBlur = rightBackdrop != null,
                        bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
                        scrollBehavior = rightScrollBehavior,
                        titleAlpha = { if (rightPage == 16) aboutTitleAlpha else 1f },
                        centerObstructionStart = Dp.Unspecified,
                        contentModifier = Modifier.padding(start = barExtra, end = barExtra),
                        navigationIcon = {
                            if (stack.size > 1) {
                                val parentRoot = stack[stack.lastIndex - 1]
                                val backDescription = when (parentRoot) {
                                    4 -> tr("common.back_to_theme")
                                    13 -> tr("common.back_to_quote")
                                    16 -> tr("common.back_to_about")
                                    22 -> tr("common.back_to_backup_sync")
                                    else -> tr("common.back_to_settings")
                                }
                                val backContent: @Composable () -> Unit = {
                                    Icon(iconBack, contentDescription = backDescription, modifier = Modifier.size(28.dp))
                                }
                                if (blurActive) GlassIconButton(onClick = onPopRight, content = backContent)
                                else IconButton(onClick = onPopRight, content = backContent)
                            }
                        },
                        actions = {
                            if (rightPage == 13) {
                                val refreshDescription = tr("common.refresh")
                                val refreshContent: @Composable () -> Unit = {
                                    Icon(iconRefresh, contentDescription = refreshDescription, modifier = Modifier.size(28.dp))
                                }
                                val refresh = { if (!quoteLoading) onRefreshQuote() }
                                if (blurActive) GlassIconButton(onClick = refresh, content = refreshContent)
                                else IconButton(onClick = refresh, content = refreshContent)
                            }
                            if (rightPage == 15 && hasFavoriteQuotes) {
                                MoreMenu(
                                    description = tr("favorite.menu"),
                                    entries = listOf(
                                        DropdownEntry(
                                            listOf(DropdownItem(tr("favorite.clear_all"), onClick = onClearFavorites)),
                                        ),
                                    ),
                                    glassButton = blurActive,
                                    floating = blurActive && rightUnderTopBar,
                                )
                            }
                        },
                        bottomContent = {},
                    )
                },
                containerColor = pageBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { rightPadding ->
                val sideStart = columnGutter + maxOf(24.dp, rightPadding.calculateStartPadding(layoutDirection))
                val sideEnd = columnGutter + maxOf(24.dp, rightPadding.calculateEndPadding(layoutDirection), cutoutEnd)
                val scrollTrackPadding = PaddingValues(
                    start = sideStart,
                    end = sideEnd,
                    top = rightPadding.calculateTopPadding(),
                    bottom = maxOf(outerPadding.calculateBottomPadding(), rightPadding.calculateBottomPadding()),
                )
                val scrollAdapter = if (rightGridState != null) rememberScrollBarAdapter(rightGridState)
                else rememberScrollBarAdapter(rightScrollState)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned {
                            viewportTop = it.positionInWindow().y
                            viewportHeight = it.size.height.toFloat()
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (rightBackdrop != null) Modifier.layerBackdrop(rightBackdrop) else Modifier),
                    ) {
                        val aboutBackdrop = if (aboutEffectActive && blurActive) {
                            rememberLayerBackdrop(backgroundColor = pageBackground)
                        } else null
                        if (aboutEffectActive) {
                            AboutBackground(
                                dynamicBackground = dynamicBackground,
                                isDarkTheme = dark,
                                isWide = true,
                                surface = pageBackground,
                                alpha = {
                                    if (aboutFadeDistance <= 0) 1f
                                    else 1f - (rightScrollState.value.toFloat() / aboutFadeDistance).coerceIn(0f, 1f)
                                },
                                modifier = if (aboutBackdrop != null) Modifier.layerBackdrop(aboutBackdrop) else Modifier,
                            )
                        }
                        val scrollModifier = Modifier
                            .fillMaxSize()
                            .background(if (aboutEffectActive) Color.Transparent else pageBackground)
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = onOverscrollChanged)
                            .nestedScroll(rightScrollBehavior.nestedScrollConnection)

                        if (rightGridState != null) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (rightPaneWidth >= 600.dp) 2 else 1),
                                state = rightGridState,
                                modifier = scrollModifier,
                                userScrollEnabled = !navBarInteracting,
                                contentPadding = scrollTrackPadding,
                                overscrollEffect = null,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                fullWidthItem { Spacer(Modifier.height(2.dp)) }
                                favoritesGridContent()
                                item { Spacer(Modifier.height(8.dp)) }
                            }
                        } else {
                            Column(
                                modifier = scrollModifier
                                    .verticalScroll(rightScrollState, enabled = !navBarInteracting, overscrollEffect = null)
                                    .padding(scrollTrackPadding),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Spacer(Modifier.height(2.dp))
                                CompositionLocalProvider(
                                    LocalSettingsScrollState provides rightScrollState,
                                    LocalSettingsViewportTop provides viewportTop,
                                    LocalSettingsViewportHeight provides viewportHeight,
                                ) {
                                    detailContent(
                                        rightPage,
                                        rightScrollState,
                                        viewportHeight,
                                        aboutBackdrop,
                                    ) { aboutHeaderHeight = it }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                        VerticalScrollBar(
                            adapter = scrollAdapter,
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                            trackPadding = scrollTrackPadding,
                        )
                    }
                }
            }
        }
    }
}
