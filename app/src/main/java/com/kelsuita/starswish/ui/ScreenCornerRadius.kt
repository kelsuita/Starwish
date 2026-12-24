package com.kelsuita.starswish.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import android.view.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reactively reads the physical screen corner radius in dp.
 *
 * Unlike a one-shot read of `view.rootWindowInsets`, this re-queries once the view attaches and
 * whenever layout/configuration updates (e.g. rotation or foldable posture changes), so early
 * compositions when `rootWindowInsets` is still null do not stick on a 0dp or stale fallback.
 */
@Composable
internal fun rememberSystemScreenCornerRadius(): Dp {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current.density
    val configuration = LocalConfiguration.current
    var radiusPx by remember(context, view) {
        mutableIntStateOf(resolveScreenCornerRadiusPx(context, view.rootWindowInsets))
    }

    DisposableEffect(view, context, configuration) {
        fun refresh() {
            val next = resolveScreenCornerRadiusPx(context, view.rootWindowInsets)
            if (next != radiusPx) radiusPx = next
        }
        refresh()
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = refresh()
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            refresh()
        }
        view.addOnAttachStateChangeListener(attachListener)
        view.addOnLayoutChangeListener(layoutListener)
        onDispose {
            view.removeOnAttachStateChangeListener(attachListener)
            view.removeOnLayoutChangeListener(layoutListener)
        }
    }

    return if (radiusPx > 0 && density > 0f) (radiusPx / density).dp else 0.dp
}

private fun resolveScreenCornerRadiusPx(context: Context, insets: WindowInsets?): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && insets != null) {
        val corners = intArrayOf(
            RoundedCorner.POSITION_BOTTOM_LEFT,
            RoundedCorner.POSITION_BOTTOM_RIGHT,
            RoundedCorner.POSITION_TOP_LEFT,
            RoundedCorner.POSITION_TOP_RIGHT,
        )
        for (position in corners) {
            val r = insets.getRoundedCorner(position)?.radius ?: 0
            if (r > 0) return r
        }
    }
    return systemCornerRadiusFromResources(context)
}

@SuppressLint("DiscouragedApi")
private fun systemCornerRadiusFromResources(context: Context): Int {
    val bottomId = context.resources.getIdentifier("rounded_corner_radius_bottom", "dimen", "android")
    if (bottomId > 0) {
        val px = context.resources.getDimensionPixelSize(bottomId)
        if (px > 0) return px
    }
    val genericId = context.resources.getIdentifier("rounded_corner_radius", "dimen", "android")
    return if (genericId > 0) context.resources.getDimensionPixelSize(genericId).coerceAtLeast(0) else 0
}
