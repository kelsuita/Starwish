package com.kelsuita.starswish

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
 *
 * @param originBarAlpha fades the origin bar's own background in with the scroll, 0 keeping the bar
 *   transparent and 1 painting the solid band. The About page needs it with blur off: its bar sits
 *   on a transparent background so the static gradient stays visible while the bar is expanded, and
 *   the band then closes over that gradient as the bar collapses instead of popping in at a
 *   threshold the way a plain switch does.
 * @param originBarColor the colour the band paints, normally the page background the origin bar
 *   uses everywhere else; it cannot reuse [pageBackground] there because the About page makes it
 *   transparent.
 */
@Composable
internal fun StarwishTopAppBar(
    title: String,
    glass: Boolean,
    pageBackground: Color,
    backdrop: Backdrop?,
    isContentScrolled: Boolean,
    progressiveBlur: Boolean,
    bandBrush: Brush,
    originBarAlpha: Float = 0f,
    originBarColor: Color = pageBackground,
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
        val titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha())
        TopAppBar(
            title = title,
            modifier = Modifier
                .background(pageBackground)
                .then(
                    if (originBarAlpha > 0f) {
                        Modifier.drawBehind {
                            drawRect(color = originBarColor.copy(alpha = originBarAlpha))
                        }
                    } else {
                        Modifier
                    },
                )
                .then(contentModifier),
            expandable = true,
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
