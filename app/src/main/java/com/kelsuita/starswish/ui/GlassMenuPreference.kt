package com.kelsuita.starswish.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.InterceptBack
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/** One selectable row inside a [GroupedChoiceDropdownPreference]. */
internal data class GlassMenuChoice(
    val text: String,
    val summary: String? = null,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * The shared shell for Miuix 0.9.5 glass dropdown rows.
 *
 * It follows the official `GlassDropdownPreference` scene: a `BasicComponent` row whose end
 * actions report the value bounds, a `GlassDropdownPopup` hosted through `PopupLayout`, and a
 * short mount window so the exit animation can finish. The caller supplies the menu rows, which
 * keeps both the single-choice and grouped multi-choice variants on the same animation.
 */
@Composable
internal fun GlassMenuPreference(
    title: String,
    valueText: String?,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    // The anchor API cannot expose its bounds outside the library, so keep a window-bounds copy for
    // GlassDropdownPopup's fallback placement.
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }

    // Close any open menu when the row becomes disabled (matches official GlassDropdownPreference).
    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }

    // Keep the popup host composed through its exit animation, then drop it: a composed host is a
    // full-screen window, and leaving it up would swallow taps on the rest of the settings page.
    LaunchedEffect(expanded) {
        if (!expanded) {
            delay(500)
            if (!expanded) mounted.value = false
        }
    }

    // The popup host closes itself on a back gesture; keep the menu state in step so the next tap
    // on the row opens it instead of toggling a menu that is already gone.
    LaunchedEffect(mounted.value) {
        if (!mounted.value) expanded = false
    }

    InterceptBack(enabled = expanded) { expanded = false }

    val actionColor = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }
    BasicComponent(
        title = title,
        summary = summary,
        modifier = modifier.fillMaxWidth(),
        holdDownState = mounted.value,
        enabled = enabled,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            if (expanded) {
                expanded = false
            } else {
                anchorBounds = rowBounds
                expanded = true
                mounted.value = true
            }
        },
        role = Role.DropdownList,
        endActions = {
            Row(
                modifier = Modifier
                    .glassPopupAnchorValue(anchor)
                    .onGloballyPositioned { rowBounds = it.boundsInWindow() },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!valueText.isNullOrEmpty()) {
                    Text(
                        text = valueText,
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
    )

    if (mounted.value && anchorBounds != Rect.Zero) {
        PopupLayout(
            visible = mounted,
            enableWindowDim = false,
            enableBackHandler = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
        ) {
            Box(Modifier.fillMaxSize()) {
                GlassDropdownPopup(
                    show = expanded,
                    onDismissRequest = { expanded = false },
                    anchorBounds = anchorBounds,
                    backdrop = backdrop,
                    anchor = anchor,
                ) {
                    content { expanded = false }
                }
            }
        }
    }
}

/**
 * A grouped, multi-select glass dropdown. Selection stays open so several rows can be toggled in
 * one visit; the caller updates [groups] after each tap.
 */
@Composable
internal fun GroupedChoiceDropdownPreference(
    title: String,
    groups: List<List<GlassMenuChoice>>,
    valueText: String?,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    GlassMenuPreference(
        title = title,
        valueText = valueText,
        backdrop = backdrop,
        modifier = modifier,
        summary = summary,
        enabled = enabled,
    ) {
        val haptic = LocalHapticFeedback.current
        groups.forEachIndexed { groupIndex, group ->
            group.forEach { choice ->
                GlassPopupItem(
                    text = choice.text,
                    summary = choice.summary,
                    selected = choice.selected,
                    enabled = choice.enabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        choice.onClick()
                    },
                )
            }
            if (groupIndex < groups.lastIndex) {
                GlassMenuDivider()
            }
        }
    }
}

@Composable
private fun GlassMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(
            horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
            vertical = GlassPopupDefaults.DividerPaddingVertical,
        ),
        thickness = GlassPopupDefaults.DividerThickness,
    )
}