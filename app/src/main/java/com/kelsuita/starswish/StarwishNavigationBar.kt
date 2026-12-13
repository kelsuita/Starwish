// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.kelsuita.starswish

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.liquidglass.LiquidGlassNavigationBar
import com.kyant.backdrop.Backdrop as LiquidBackdrop
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

/**
 * The bottom navigation bar, shared by the real Scaffold and the settings preview so both always
 * use the same Miuix component and the same selected/tint rules.
 *
 * [defaultWindowInsetsPadding] is true in the app, where the bar must clear the system navigation
 * bar. The in-page preview turns it off and supplies its own spacing instead.
 */
@Composable
internal fun StarwishNavigationBar(
    items: List<Pair<String, ImageVector>>,
    badges: List<(@Composable () -> Unit)?>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    floating: Boolean,
    style: Int,
    selectedColor: Color,
    background: Color,
    backdrop: LayerBackdrop?,
    liquidBackdrop: LiquidBackdrop? = null,
    isDark: Boolean,
    liquidBarBlurRadiusPx: Float,
    modifier: Modifier = Modifier,
    defaultWindowInsetsPadding: Boolean = true,
) {
    // With a backdrop the stock bar's own fill must stay clear; the texture blur sits underneath.
    val barColor = if (backdrop != null) Color.Transparent else background
    when {
        !floating -> Box(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (backdrop != null) {
                        Modifier.textureBlur(
                            backdrop,
                            RectangleShape,
                            BlurDefaults.BlurRadius,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(BlendColorEntry(background.copy(alpha = .8f))),
                            ),
                        )
                    } else {
                        Modifier
                    },
                )
                .background(barColor),
        ) {
            NavigationBar(
                color = barColor,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            ) {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        icon = item.second,
                        label = item.first,
                        badge = badges.getOrNull(index),
                        colors = NavigationBarDefaults.navigationBarItemColors(
                            selectedContentColor = selectedColor,
                        ),
                    )
                }
            }
        }

        style == 0 -> Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FloatingNavigationBar(defaultWindowInsetsPadding = defaultWindowInsetsPadding) {
                items.forEachIndexed { index, item ->
                    FloatingNavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        icon = item.second,
                        label = item.first,
                        badge = badges.getOrNull(index),
                        colors = NavigationBarDefaults.navigationBarItemColors(
                            selectedContentColor = selectedColor,
                        ),
                    )
                }
            }
        }

        style == 2 -> LiquidGlassNavigationBar(
            items = items,
            badges = badges,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            selectedColor = selectedColor,
            backdrop = liquidBackdrop,
            isDark = isDark,
            blurRadiusPx = liquidBarBlurRadiusPx,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            modifier = modifier.fillMaxWidth(),
        )

        else -> BoxWithConstraints(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            GlassNavigationBar(
                items = items.mapIndexed { index, (label, icon) ->
                    GlassNavigationItem(icon, label, label, badge = badges.getOrNull(index))
                },
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = backdrop,
                selectedColor = selectedColor,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                modifier = Modifier.width(floatingGlassBarWidth(maxWidth)),
            )
        }
    }
}

// Cap the capsule on wider windows and keep 4 tabs readable on narrow phones.
internal fun floatingGlassBarWidth(availableWidth: Dp): Dp =
    (availableWidth - 40.dp).coerceIn(0.dp, 356.dp)

/**
 * While the user is touching or dragging a bar indicator, temporarily block both horizontal
 * page swipe-back and vertical page scrolling. Shared by the settings preview and the real
 * liquid bar so the drag is protected in exactly the same way in both places.
 *
 * Down is observed in [PointerEventPass.Initial] (without consuming it) so parent gesture locks
 * engage immediately; move events are consumed in [PointerEventPass.Main] after the child bar
 * has read them so neither vertical scroll nor swipe-dismiss can hijack the drag.
 */
@Composable
internal fun Modifier.lockBarGestures(
    onInteractingChange: (Boolean) -> Unit,
): Modifier {
    val onInteractingUpdated by rememberUpdatedState(onInteractingChange)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onInteractingUpdated(true)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.position != change.previousPosition) {
                        change.consume()
                    }
                }
            } finally {
                onInteractingUpdated(false)
            }
        }
    }
}