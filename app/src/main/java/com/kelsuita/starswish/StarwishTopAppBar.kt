package com.kelsuita.starswish

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import androidx.compose.ui.unit.Dp
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The page top bar in either of Miuix 0.9.5's two official styles. [glass] selects the OS4 glass
 * bar; otherwise the origin style is used, which is the plain [TopAppBar] branch of the demo's
 * AdaptiveTopAppBar: the page colour painted behind a transparent bar, the same scroll behavior
 * and the same obstruction wiring. The glass band only reads with blur behind it, so turning
 * blur off falls back to the origin bar instead of showing a flat glass surface.
 */
@Composable
internal fun StarwishTopAppBar(
    title: String,
    subtitle: String = "",
    expandable: Boolean = true,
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
            subtitle = subtitle,
            expandable = expandable,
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
        val titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha())
        TopAppBar(
            title = title,
            subtitle = subtitle,
            modifier = Modifier
                .background(pageBackground)
                .then(contentModifier),
            expandable = expandable,
            color = Color.Transparent,
            titleColor = titleColor,
            largeTitleColor = titleColor,
            scrollBehavior = scrollBehavior,
            centerObstructionStart = centerObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}
