package com.kelsuita.starswish

import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.kelsuita.starswish.data.Appearance

/** Register in the app shell, above NavDisplay, so its root entry leaves tab back to the pager. */
@Composable
internal fun RootBackCoordinator(
    activity: ComponentActivity?,
    appearance: Appearance,
    backStackSize: Int,
    backDialogsOpen: Boolean,
    visibleTab: Int,
    pagerState: PagerState,
    menuOpen: Boolean,
    onReturnHome: () -> Unit,
    onPopRoute: () -> Unit,
) {
    val pagerBackState = rememberNavigationEventState(NavigationEventInfo.None)
    val rootBackEnabled = backStackSize == 1 && !backDialogsOpen
    val interceptor = LocalBackInterceptor.current
    val interceptActive = interceptor?.isActive == true
    fun handleRootBack() {
        if (pagerState.settledPage != 0 || pagerState.targetPage != 0) onReturnHome()
        else activity?.finish()
    }

    // Android 14+ switches predictive back at the application level (ApplicationInfo), exactly
    // like KernelSU; the platform then decides whether a gesture animates, so the app always uses
    // the predictive-aware handler there. Where the flag cannot be changed, keep the in-app
    // fallback below.
    val systemPredictiveBack = PredictiveBack.isAvailable
    if (systemPredictiveBack || appearance.predictiveBackEnabled) {
        NavigationBackHandler(
            state = pagerBackState,
            isBackEnabled = interceptActive || (rootBackEnabled && visibleTab != 0),
            onBackCompleted = { if (interceptor?.intercept() != true) onReturnHome() },
        )
    } else {
        BackHandler(enabled = interceptActive || rootBackEnabled) {
            if (interceptor?.intercept() != true) handleRootBack()
        }
    }

    // An unanimated platform callback also opts the NavDisplay routes out of predictive back.
    // Only used before Android 14, where the app-level switch is not available.
    if (!systemPredictiveBack && !appearance.predictiveBackEnabled && !backDialogsOpen && activity != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
        val onBack by rememberUpdatedState<() -> Unit> {
            if (backStackSize > 1) onPopRoute() else handleRootBack()
        }
        DisposableEffect(activity, backStackSize, pagerState.settledPage) {
            val dispatcher = activity.onBackInvokedDispatcher
            val callback = OnBackInvokedCallback {
                if (interceptor?.intercept() != true) onBack()
            }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
            onDispose { dispatcher.unregisterOnBackInvokedCallback(callback) }
        }
    }

    if (appearance.predictiveBackEnabled && appearance.predictiveBackFix &&
        activity != null && Build.VERSION.SDK_INT >= 34 && !backDialogsOpen &&
        (backStackSize > 1 || menuOpen) && WindowInsets.ime.getBottom(LocalDensity.current) == 0
    ) {
        StarwishBackPreview(activity)
    }
}
