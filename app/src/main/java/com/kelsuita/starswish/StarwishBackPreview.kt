package com.kelsuita.starswish

import android.animation.ValueAnimator
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent

/** Supplies a short, held preview on devices that report gesture boundaries but no movement. */
@RequiresApi(34)
@Composable
internal fun StarwishBackPreview(activity: ComponentActivity) {
    DisposableEffect(activity) {
        val dispatcher = activity.navigationEventDispatcher
        val input = DirectNavigationEventInput()
        dispatcher.addInput(input)
        var active = false
        var receivingProgress = false
        var animation: ValueAnimator? = null
        fun cancel() {
            animation?.cancel()
            if (active) input.backCancelled()
            active = false
        }
        val callback = object : OnBackAnimationCallback {
            override fun onBackStarted(event: BackEvent) {
                cancel()
                fun frame(progress: Float) = NavigationEvent(swipeEdge = event.swipeEdge,
                    touchX = event.touchX, touchY = event.touchY, progress = progress)
                active = true
                receivingProgress = false
                input.backStarted(frame(0f))
                animation = ValueAnimator.ofFloat(0f, 0.42f).apply {
                    duration = 220
                    addUpdateListener { input.backProgressed(frame(it.animatedValue as Float)) }
                    start()
                }
            }

            override fun onBackProgressed(event: BackEvent) {
                if (!active || (!receivingProgress && event.progress == 0f)) return
                receivingProgress = true
                animation?.cancel()
                input.backProgressed(NavigationEvent(swipeEdge = event.swipeEdge,
                    touchX = event.touchX, touchY = event.touchY, progress = event.progress))
            }

            override fun onBackCancelled() = cancel()

            override fun onBackInvoked() {
                animation?.cancel()
                active = false
                input.backCompleted()
            }
        }
        activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback,
        )
        onDispose {
            activity.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
            cancel()
            dispatcher.removeInput(input)
        }
    }
}
