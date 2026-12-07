// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.kelsuita.starswish

// The iOS-style bar is built on Kyant0's Backdrop / AndroidLiquidGlass library.
// Reference implementation: LiquidBottomTabs.kt in the library's own demo catalog.

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.kelsuita.starswish.iosnav.DampedDragAnimation
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val LocalIosTabScale = staticCompositionLocalOf<() -> Float> { { 1f } }

// The tinted glass pass already renders the selected tab; hiding the base copy keeps a pressed
// accent from showing as a second, lens-shifted label underneath it.
private val LocalIosHideActiveTab = staticCompositionLocalOf { false }
private val LocalIosShowBadges = staticCompositionLocalOf { true }
private val LocalIosSelectedContentColor = staticCompositionLocalOf<Color?> { null }
private val LocalIosInteractive = staticCompositionLocalOf { true }

@Composable
internal fun IosLiquidGlassNavigationBar(
    items: List<Pair<String, ImageVector>>,
    badges: List<(@Composable () -> Unit)?> = emptyList(),
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    backdrop: Backdrop?,
    isBlurActive: Boolean,
    isDark: Boolean,
    barBlurRadiusPx: Float,
    modifier: Modifier = Modifier,
    /** Overrides the system-navigation spacing when the bar is embedded in a preview card. */
    bottomPadding: Dp? = null,
    /**
     * Clips the pressed pill to the bar's own capsule. Only used by the settings preview:
     * there the pill would otherwise overhang into the card background and show the bar's
     * rounded end inside the magnified pill. The real bar draws the actual page behind it.
     */
    clipPillToBar: Boolean = false,
) {
    if (items.isEmpty()) return

    val accentColor = MiuixTheme.colorScheme.primary
    val tabContentColor = MiuixTheme.colorScheme.onSurface
    // Dark mode adds a touch of white so the glass doesn't read as flat grey.
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val containerBase =
        if (isDark) lerpColor(surfaceContainer, Color.White, 0.08f) else surfaceContainer
    val glassActive = isBlurActive && backdrop != null
    val containerColor = if (glassActive) containerBase.copy(alpha = 0.4f) else containerBase

    val tabsBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = if (glassActive) rememberCombinedBackdrop(backdrop!!, tabsBackdrop) else null
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val tabsCount = items.size

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffset by remember(rubberBandPx) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).coerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    // Haptics are queued only after the tab changes; the effect below fires once the indicator
    // slides onto that tab instead of ticking for every tab it passes on the way.
    var pendingHapticIndex by remember { mutableStateOf<Int?>(null) }
    val onItemClickUpdated by rememberUpdatedState(onItemClick)

    fun indexAt(positionX: Float): Int {
        if (tabWidthPx == 0f) return currentIndex
        val horizontalPaddingPx = with(density) { 4.dp.toPx() }
        val logicalX = if (isLtr) positionX else totalWidthPx - positionX
        return ((logicalX - horizontalPaddingPx) / tabWidthPx)
            .toInt()
            .coerceIn(0, tabsCount - 1)
    }

    val dampedDrag = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { position ->
                position.x in 0f..totalWidthPx
            },
            onDragStarted = { position ->
                updateValue(indexAt(position.x).toFloat())
            },
            onDragStopped = {
                val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                if (currentIndex != targetIndex) {
                    currentIndex = targetIndex
                    pendingHapticIndex = targetIndex
                    onItemClickUpdated(targetIndex)
                }
                updateValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDragCancelled = {
                updateValue(currentIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                if (tabWidthPx > 0f && dragAmount.x != 0f) {
                    updateValue(
                        (targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                            .coerceIn(0f, (tabsCount - 1).toFloat()),
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            },
        )
    }

    LaunchedEffect(selectedIndex) {
        if (currentIndex != selectedIndex) {
            currentIndex = selectedIndex
            dampedDrag.animateToValue(selectedIndex.toFloat())
            pendingHapticIndex = selectedIndex
        }
    }

    // One light toggle tick as soon as the indicator slides onto the new tab, not after the spring
    // finishes settling.
    LaunchedEffect(pendingHapticIndex) {
        val targetIndex = pendingHapticIndex ?: return@LaunchedEffect
        snapshotFlow { dampedDrag.value.roundToInt() }.first { it == targetIndex }
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOn)
        // A newer tab may have been queued while this one was reached; only clear our own request.
        if (pendingHapticIndex == targetIndex) pendingHapticIndex = null
    }

    fun activateTab(index: Int) {
        if (currentIndex != index) {
            currentIndex = index
            pendingHapticIndex = index
            onItemClickUpdated(index)
        }
        dampedDrag.animateToValue(index.toFloat())
    }

    val navBarBottomPadding =
        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues()
            .calculateBottomPadding()
    val bottomPaddingValue = bottomPadding ?: when (platform()) {
        Platform.IOS -> 20.dp

        else -> {
            if (navBarBottomPadding != 0.dp) 8.dp + navBarBottomPadding else 36.dp
        }
    }

    val tabsContent: @Composable RowScope.() -> Unit = {
        IosTabItems(
            items = items,
            badges = badges,
            selectedIndex = currentIndex,
            activeIndex = { dampedDrag.value.roundToInt() },
            hideActiveTab = LocalIosHideActiveTab.current,
            tabScale = LocalIosTabScale.current,
            contentColor = tabContentColor,
            selectedContentColor = LocalIosSelectedContentColor.current ?: tabContentColor,
            showBadges = LocalIosShowBadges.current,
            interactive = LocalIosInteractive.current,
            onActivate = { activateTab(it) },
        )
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val surfaceWidth = floatingGlassBarWidth(maxWidth)
        // Derive the pill geometry straight from the constraints so the indicator is present on the
        // very first frame, before onSizeChanged has reported the measured row width.
        val constraintTabWidthPx = with(density) { (surfaceWidth - 8.dp).toPx() / tabsCount }
        val indicatorTabWidthPx = if (tabWidthPx > 0f) tabWidthPx else constraintTabWidthPx
        Box(
            modifier = Modifier
                .padding(bottom = bottomPaddingValue)
                .width(surfaceWidth)
                .height(64.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Glass surface, or the flat fallback when blur is unavailable.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (glassActive) {
                            Modifier.drawBackdrop(
                                backdrop = backdrop!!,
                                shape = { Capsule() },
                                effects = {
                                    vibrancy()
                                    if (barBlurRadiusPx > 0f) blur(barBlurRadiusPx)
                                    lens(24.dp.toPx(), 24.dp.toPx())
                                },
                                layerBlock = {
                                    val progress = dampedDrag.pressProgress
                                    val width = size.width.coerceAtLeast(1f)
                                    val scale = lerp(1f, 1f + 16.dp.toPx() / width, progress)
                                    scaleX = scale
                                },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                        } else {
                            Modifier.background(containerColor, Capsule())
                        },
                    ),
            )

            CompositionLocalProvider(
                LocalContentColor provides tabContentColor,
                LocalIosHideActiveTab provides glassActive,
                LocalIosShowBadges provides true,
                LocalIosSelectedContentColor provides if (glassActive) null else accentColor,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .selectableGroup()
                        .onSizeChanged { coords ->
                            totalWidthPx = coords.width.toFloat()
                            val contentWidthPx = totalWidthPx - with(density) { 8.dp.toPx() }
                            tabWidthPx = (contentWidthPx / tabsCount).coerceAtLeast(0f)
                        }
                        .graphicsLayer { translationX = panelOffset }
                        .then(dampedDrag.modifier)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = tabsContent,
                )
            }

            if (glassActive) {
                // Invisible source layer for the tinted copy that the lensed pill samples.
                CompositionLocalProvider(
                    LocalIosTabScale provides { lerp(1f, 1.2f, dampedDrag.pressProgress) },
                    LocalIosHideActiveTab provides false,
                    LocalIosShowBadges provides false,
                    LocalIosSelectedContentColor provides null,
                    LocalIosInteractive provides false,
                    LocalContentColor provides tabContentColor,
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth()
                            .clearAndSetSemantics {}
                            .alpha(0f)
                            .layerBackdrop(tabsBackdrop)
                            .graphicsLayer { translationX = panelOffset }
                            .drawBackdrop(
                                backdrop = backdrop!!,
                                shape = { Capsule() },
                                effects = {
                                    val progress = dampedDrag.pressProgress
                                    vibrancy()
                                    if (barBlurRadiusPx > 0f) blur(barBlurRadiusPx)
                                    lens(
                                        24.dp.toPx() * progress,
                                        24.dp.toPx() * progress,
                                    )
                                },
                                highlight = {
                                    Highlight.Default.copy(alpha = dampedDrag.pressProgress)
                                },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                            .height(56.dp)
                            .padding(horizontal = 4.dp)
                            .graphicsLayer { colorFilter = ColorFilter.tint(accentColor) },
                        verticalAlignment = Alignment.CenterVertically,
                        content = tabsContent,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (clipPillToBar) Modifier.clip(Capsule()) else Modifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (indicatorTabWidthPx > 0f) {
                val tabWidthDp = with(density) { indicatorTabWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progressOffset = dampedDrag.value * indicatorTabWidthPx
                            translationX =
                                if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                        }
                        .then(
                            if (glassActive && combinedBackdrop != null) {
                                Modifier.drawBackdrop(
                                    backdrop = combinedBackdrop,
                                    shape = { Capsule() },
                                    effects = {
                                        val progress = dampedDrag.pressProgress
                                        lens(
                                            10.dp.toPx() * progress,
                                            14.dp.toPx() * progress,
                                            chromaticAberration = true,
                                        )
                                    },
                                    highlight = {
                                        Highlight.Default.copy(alpha = dampedDrag.pressProgress)
                                    },
                                    shadow = { Shadow(alpha = dampedDrag.pressProgress) },
                                    innerShadow = {
                                        InnerShadow(
                                            radius = 8.dp * dampedDrag.pressProgress,
                                            alpha = dampedDrag.pressProgress,
                                        )
                                    },
                                    layerBlock = {
                                        scaleX = dampedDrag.scaleX
                                        scaleY = dampedDrag.scaleY
                                        val velocity = dampedDrag.velocity / 10f
                                        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                                        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                                    },
                                    onDrawSurface = {
                                        val progress = dampedDrag.pressProgress
                                        drawRect(
                                            color = if (isDark) {
                                                Color.White.copy(alpha = 0.1f)
                                            } else {
                                                Color.Black.copy(alpha = 0.1f)
                                            },
                                            alpha = 1f - progress,
                                        )
                                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                                        if (progress > 0f) {
                                            // Press highlight lives on the magnified capsule only.
                                            drawRect(
                                                color = Color.White.copy(alpha = 0.08f * progress),
                                                blendMode = BlendMode.Plus,
                                            )
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = 0.15f * progress),
                                                        Color.Transparent,
                                                    ),
                                                    center = center,
                                                    radius = size.minDimension * 1.5f,
                                                ),
                                                blendMode = BlendMode.Plus,
                                            )
                                        }
                                    },
                                )
                            } else {
                                Modifier
                                    .clip(Capsule())
                                    .background(accentColor.copy(alpha = 0.15f))
                            },
                        )
                        .height(56.dp)
                        .width(tabWidthDp),
                )
                }
            }
        }
    }
}

@Composable
private fun RowScope.IosTabItems(
    items: List<Pair<String, ImageVector>>,
    badges: List<(@Composable () -> Unit)?>,
    selectedIndex: Int,
    activeIndex: () -> Int,
    hideActiveTab: Boolean,
    tabScale: () -> Float,
    contentColor: Color,
    selectedContentColor: Color,
    showBadges: Boolean,
    interactive: Boolean,
    onActivate: (Int) -> Unit,
) {
    items.forEachIndexed { index, item ->
        val isSelected = index == selectedIndex
        val itemColor = if (isSelected) selectedContentColor else contentColor
        // Read the drag position at draw time so the hidden copy follows the indicator while a new
        // tab is being pressed, without recomposing the whole bar every frame.
        val contentAlpha = {
            if (hideActiveTab && index == activeIndex()) 0f else 1f
        }
        // The tinted source layer is invisible and non-interactive; only the base row owns focus,
        // clicks and TalkBack.
        val interactionModifier = if (interactive) {
            Modifier
                .semantics(mergeDescendants = true) {
                    selected = isSelected
                    role = Role.Tab
                    onClick {
                        onActivate(index)
                        true
                    }
                }
                .onKeyEvent { event ->
                    val isActivationKey = event.key == Key.Enter ||
                        event.key == Key.NumPadEnter ||
                        event.key == Key.Spacebar
                    if (isActivationKey) {
                        if (event.type == KeyEventType.KeyUp) onActivate(index)
                        true
                    } else {
                        false
                    }
                }
                .focusable()
        } else {
            Modifier
        }

        Column(
            modifier = interactionModifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    val scale = tabScale()
                    scaleX = scale
                    scaleY = scale
                },
            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
            horizontalAlignment = CenterHorizontally,
        ) {
            CompositionLocalProvider(LocalContentColor provides itemColor) {
                BadgedBox(badge = { if (showBadges) badges.getOrNull(index)?.invoke() }) {
                    Icon(
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { alpha = contentAlpha() },
                        imageVector = item.second,
                        // Decorative: the adjacent label names the item; avoids TalkBack double-read.
                        contentDescription = null,
                        tint = itemColor,
                    )
                }
                Text(
                    modifier = Modifier.graphicsLayer { alpha = contentAlpha() },
                    text = item.first,
                    color = itemColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
