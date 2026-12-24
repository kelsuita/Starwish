package com.kelsuita.starswish

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.LIQUID_BAR_BLUR_DEFAULT_PX
import com.kelsuita.starswish.data.LIQUID_BAR_BLUR_MAX_PX
import com.kelsuita.starswish.data.tr
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun LiquidBarBlurPreference(
    enabled: Boolean,
    radius: Int,
    onRadiusChange: (Int) -> Unit,
    onRadiusChangeFinished: () -> Unit,
) {
    val title = tr("settings.liquid_bar_blur")
    val valueText = "$radius/${LIQUID_BAR_BLUR_MAX_PX}f"
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        if (enabled) {
            SliderPreference(
                title = title,
                modifier = Modifier.preferenceFlashTarget(title),
                summary = tr("settings.liquid_bar_blur_summary"),
                valueText = valueText,
                value = radius.toFloat(),
                valueRange = 0f..LIQUID_BAR_BLUR_MAX_PX.toFloat(),
                steps = LIQUID_BAR_BLUR_MAX_PX - 1,
                onValueChange = { onRadiusChange(it.roundToInt()) },
                onValueChangeFinished = onRadiusChangeFinished,
                onClick = {
                    input.setTextAndPlaceCursorAtEnd(radius.toString())
                    holdDown = true
                    showDialog = true
                },
                holdDownState = holdDown,
            )
        } else {
            ArrowPreference(
                title = title,
                summary = tr("settings.liquid_bar_blur_unavailable"),
                enabled = false,
                endActions = {
                    Text(
                        valueText,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                    )
                },
            )
        }
    }
    AppDialog(
        show = enabled && showDialog,
        title = tr("settings.liquid_bar_blur_adjust"),
        summary = tr("settings.liquid_bar_blur_input_hint"),
        onDismiss = { showDialog = false },
        onDismissFinished = { holdDown = false },
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(
                    text = tr("common.cancel"),
                    onClick = { showDialog = false },
                    modifier = Modifier.weight(1f),
                )
                DialogAction(
                    text = tr("common.confirm"),
                    onClick = {
                        onRadiusChange(input.text.toString().toIntOrNull() ?: LIQUID_BAR_BLUR_DEFAULT_PX)
                        onRadiusChangeFinished()
                        showDialog = false
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                )
            }
        },
    ) {
        GlassTextField(
            state = input,
            inputTransformation = InputTransformation {
                val digits = asCharSequence().mapNotNull { it.digitToIntOrNull() }.joinToString("")
                val normalized = if (digits.isEmpty()) "" else {
                    (digits.toIntOrNull() ?: LIQUID_BAR_BLUR_MAX_PX)
                        .coerceAtMost(LIQUID_BAR_BLUR_MAX_PX).toString()
                }
                if (normalized != asCharSequence().toString()) replace(0, length, normalized)
            },
            modifier = Modifier.fillMaxWidth(),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}