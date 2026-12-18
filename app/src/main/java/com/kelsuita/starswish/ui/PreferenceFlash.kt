package com.kelsuita.starswish.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal object PreferenceFlash {
    var targetKey by mutableStateOf<String?>(null)
    var nonce by mutableIntStateOf(0)

    fun trigger(key: String) {
        targetKey = key
        nonce++
    }

    fun consumeIfMatching(key: String): Boolean {
        if (targetKey != key) return false
        targetKey = null
        return true
    }
}

internal val LocalSettingsScrollState = compositionLocalOf<ScrollState?> { null }
internal val LocalSettingsViewportTop = compositionLocalOf { 0f }
internal val LocalSettingsViewportHeight = compositionLocalOf { 0f }

/**
 * Marks a settings row/card as a search-jump highlight target: waits briefly for route transition
 * and layout to settle, scrolls the target comfortably into view, and flashes a soft primary tint.
 */
internal fun Modifier.preferenceFlashTarget(key: String): Modifier = composed {
    val scrollState = LocalSettingsScrollState.current
    val viewportTop = LocalSettingsViewportTop.current
    val viewportHeight = LocalSettingsViewportHeight.current
    var nodeTopY by remember { mutableFloatStateOf(Float.NaN) }
    var nodeHeightPx by remember { mutableFloatStateOf(0f) }
    val flashAlpha = remember { Animatable(0f) }
    val highlightColor = MiuixTheme.colorScheme.primary

    LaunchedEffect(PreferenceFlash.targetKey, PreferenceFlash.nonce, key) {
        if (PreferenceFlash.targetKey != key) return@LaunchedEffect
        delay(180)
        if (!PreferenceFlash.consumeIfMatching(key)) return@LaunchedEffect
        if (scrollState != null && viewportHeight > 0f && !nodeTopY.isNaN()) {
            val desiredWindowTop = viewportTop + viewportHeight * 0.28f
            val delta = nodeTopY - desiredWindowTop
            if (abs(delta) > maxOf(nodeHeightPx * 0.25f, 12f)) {
                val next = (scrollState.value + delta.roundToInt()).coerceIn(0, scrollState.maxValue)
                scrollState.animateScrollTo(next)
            }
        }
        flashAlpha.snapTo(0f)
        flashAlpha.animateTo(0.22f, animationSpec = tween(150))
        flashAlpha.animateTo(0.04f, animationSpec = tween(180))
        flashAlpha.animateTo(0.18f, animationSpec = tween(150))
        flashAlpha.animateTo(0f, animationSpec = tween(320))
    }

    onGloballyPositioned { coordinates ->
        nodeTopY = coordinates.positionInWindow().y
        nodeHeightPx = coordinates.size.height.toFloat()
    }.drawWithContent {
        drawContent()
        val alpha = flashAlpha.value
        if (alpha > 0.001f) {
            drawRect(highlightColor.copy(alpha = alpha))
        }
    }
}
