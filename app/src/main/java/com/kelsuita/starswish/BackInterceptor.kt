package com.kelsuita.starswish

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState

/**
 * Back requests that belong to whatever sits on top of the current page — an open dropdown menu,
 * for instance — so the shell asks them before it pops a route. The newest entry answers first.
 *
 * The app routes every back press through [RootBackCoordinator] (and, when predictive back is
 * off, an `OnBackInvokedCallback` at `PRIORITY_OVERLAY`), so a plain `BackHandler` inside a page
 * never sees one; layers that want back register here instead.
 */
@Stable
internal class BackInterceptor {
    private val handlers = mutableStateListOf<() -> Unit>()

    val isActive: Boolean get() = handlers.isNotEmpty()

    fun push(handler: () -> Unit) {
        handlers.add(handler)
    }

    fun remove(handler: () -> Unit) {
        handlers.remove(handler)
    }

    /** Returns true when something on the page consumed the back request. */
    fun intercept(): Boolean {
        val handler = handlers.lastOrNull() ?: return false
        handler()
        return true
    }
}

internal val LocalBackInterceptor = compositionLocalOf<BackInterceptor?> { null }

/** Routes back presses to [onBack] while [enabled], ahead of the shell's own route handling. */
@Composable
internal fun InterceptBack(enabled: Boolean, onBack: () -> Unit) {
    val interceptor = LocalBackInterceptor.current ?: return
    val latestOnBack by rememberUpdatedState(onBack)
    DisposableEffect(interceptor, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val handler: () -> Unit = { latestOnBack() }
        interceptor.push(handler)
        onDispose { interceptor.remove(handler) }
    }
}