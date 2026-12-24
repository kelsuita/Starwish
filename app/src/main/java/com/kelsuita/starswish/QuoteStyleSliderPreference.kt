package com.kelsuita.starswish

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import java.util.Locale
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SliderPreference

private val NumberInputPattern = Regex("-?\\d*(\\.\\d*)?")

/** A slider row whose value can also be typed in by tapping the row. */
@Composable
internal fun QuoteStyleSliderPreference(
    title: String,
    summary: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    rangeHint: String,
    decimals: Int,
    allowNegative: Boolean,
    onValueChange: (Float) -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    fun normalize(next: Float): Float {
        val factor = if (decimals <= 0) 1f else 10f
        return (next * factor).roundToInt() / factor
    }

    fun commit(next: Float?) {
        val requested = next ?: defaultValue
        val clamped = requested.coerceIn(valueRange.start, valueRange.endInclusive)
        onValueChange(normalize(clamped))
    }

    SliderPreference(
        title = title,
        modifier = Modifier.preferenceFlashTarget(title),
        summary = summary,
        valueText = valueText,
        value = value,
        valueRange = valueRange,
        steps = steps,
        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
        onValueChange = { next -> onValueChange(normalize(next)) },
        onClick = {
            input.setTextAndPlaceCursorAtEnd(inputText(value, decimals))
            holdDown = true
            showDialog = true
        },
        holdDownState = holdDown,
    )
    AppDialog(
        show = showDialog,
        title = title,
        summary = rangeHint,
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
                        commit(input.text.toString().toFloatOrNull())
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
                val text = asCharSequence().toString()
                if (text.length > 6 || !NumberInputPattern.matches(text)) revertAllChanges()
            },
            modifier = Modifier.fillMaxWidth(),
            label = title,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = when {
                    allowNegative -> KeyboardType.Text
                    decimals <= 0 -> KeyboardType.Number
                    else -> KeyboardType.Decimal
                },
            ),
        )
    }
}

private fun inputText(value: Float, decimals: Int): String =
    String.format(Locale.ROOT, "%.${decimals}f", value)