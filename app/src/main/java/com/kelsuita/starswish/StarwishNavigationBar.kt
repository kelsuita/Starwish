// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.kelsuita.starswish

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop as IosBackdrop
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
    iosBackdrop: IosBackdrop? = null,
    isBlurActive: Boolean,
    isDark: Boolean,
    iosBarBlurRadiusPx: Float,
    modifier: Modifier = Modifier,
    defaultWindowInsetsPadding: Boolean = true,
    iosBottomPadding: Dp? = null,
    /** Preview-only: clip the iOS pressed pill to the bar so its rounded end cannot show inside it. */
    iosClipPillToBar: Boolean = false,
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

        style == 2 -> IosLiquidGlassNavigationBar(
            items = items,
            badges = badges,
            selectedIndex = selectedIndex,
            onItemClick = onSelect,
            backdrop = iosBackdrop,
            isBlurActive = isBlurActive && iosBackdrop != null,
            isDark = isDark,
            barBlurRadiusPx = iosBarBlurRadiusPx,
            modifier = modifier.fillMaxWidth(),
            bottomPadding = iosBottomPadding,
            clipPillToBar = iosClipPillToBar,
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

// Cap the capsule on wider windows and leave 28 dp on each side on narrow ones.
internal fun floatingGlassBarWidth(availableWidth: Dp): Dp =
    (availableWidth - 56.dp).coerceIn(0.dp, 300.dp)