package com.kelsuita.starswish.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/** One option of [ChoiceDropdownPreference]; [note] explains why a disabled option is unavailable. */
internal data class DropdownChoice(
    val label: String,
    val enabled: Boolean = true,
    val note: String? = null,
)

/**
 * A glass dropdown row that can disable individual options.
 *
 * Miuix's `GlassDropdownPreference` takes plain labels and only disables the whole row, so entries
 * that need a version gate cannot say why they are off. This row reuses the same pieces — the
 * `BasicComponent` row, the `GlassDropdownPopup` panel and the `GlassPopupItem` option (which
 * already supports `enabled` and `summary`) — and follows the font menu's popup host rules: stay
 * composed through the exit animation, anchor from the row's window bounds, and let the shell's
 * back interceptor close the menu before the page pops.
 */
@Composable
internal fun ChoiceDropdownPreference(
    title: String,
    choices: List<DropdownChoice>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    // The popup places itself from the row's window bounds; the anchor is frozen when it opens so
    // a selection change cannot make the open panel jump under the user's finger.
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }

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

    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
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
                modifier = Modifier.onGloballyPositioned { rowBounds = it.boundsInWindow() },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                choices.getOrNull(selectedIndex)?.let { choice ->
                    Text(
                        text = choice.label,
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
                ) {
                    choices.forEachIndexed { index, choice ->
                        GlassPopupItem(
                            text = choice.label,
                            summary = choice.note,
                            selected = selectedIndex == index,
                            enabled = choice.enabled,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                expanded = false
                                onSelectedIndexChange(index)
                            },
                        )
                    }
                }
            }
        }
    }
}