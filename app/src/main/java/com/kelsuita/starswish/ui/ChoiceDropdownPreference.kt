package com.kelsuita.starswish.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassPopupItem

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
 * `GlassMenuPreference` row shell, the `GlassDropdownPopup` panel and the `GlassPopupItem` option
 * (which already supports `enabled` and `summary`) — so it shares the official 0.9.5 animation.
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
    GlassMenuPreference(
        title = title,
        valueText = choices.getOrNull(selectedIndex)?.label,
        backdrop = backdrop,
        modifier = modifier,
        summary = summary,
        enabled = enabled,
    ) { dismiss ->
        val haptic = LocalHapticFeedback.current
        choices.forEachIndexed { index, choice ->
            GlassPopupItem(
                text = choice.label,
                summary = choice.note,
                selected = selectedIndex == index,
                enabled = choice.enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    dismiss()
                    onSelectedIndexChange(index)
                },
            )
        }
    }
}
