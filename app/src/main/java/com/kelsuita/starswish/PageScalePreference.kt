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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.UI_SCALE_DEFAULT
import com.kelsuita.starswish.data.UI_SCALE_MAX
import com.kelsuita.starswish.data.UI_SCALE_MIN
import com.kelsuita.starswish.data.normalizeUiScale
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val PageScaleKeyPoints = listOf(80f, 90f, 100f, 110f)

@Composable
internal fun PageScalePreference(
    scale: Float,
    onScaleChange: (Float) -> Unit,
) {
    var draft by remember { mutableFloatStateOf((scale * 100f).roundToInt().toFloat()) }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    LaunchedEffect(scale) {
        draft = (scale * 100f).roundToInt().toFloat()
    }

    fun commit(percent: Float) {
        val nextPercent = percent.roundToInt().coerceIn(
            (UI_SCALE_MIN * 100f).roundToInt(),
            (UI_SCALE_MAX * 100f).roundToInt(),
        )
        val nextScale = normalizeUiScale(nextPercent / 100f)
        draft = nextScale * 100f
        onScaleChange(nextScale)
    }

    ArrowPreference(
        title = tr("settings.page_scale"),
        modifier = Modifier.preferenceFlashTarget(tr("settings.page_scale")),
        summary = tr("settings.page_scale_summary"),
        endActions = {
            Text(
                text = "${draft.roundToInt()}%",
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        bottomAction = {
            Slider(
                value = draft.coerceIn(UI_SCALE_MIN * 100f, UI_SCALE_MAX * 100f),
                onValueChange = { value -> draft = value },
                modifier = Modifier.fillMaxWidth(),
                valueRange = (UI_SCALE_MIN * 100f)..(UI_SCALE_MAX * 100f),
                onValueChangeFinished = { commit(draft) },
                showKeyPoints = true,
                keyPoints = PageScaleKeyPoints,
                magnetThreshold = 0.01f,
                hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            )
        },
        onClick = {
            input.setTextAndPlaceCursorAtEnd(draft.roundToInt().toString())
            holdDown = true
            showDialog = true
        },
        holdDownState = holdDown,
    )
    AppDialog(
        show = showDialog,
        title = tr("settings.page_scale"),
        summary = tr(
            "settings.page_scale_range",
            (UI_SCALE_DEFAULT * 100f).roundToInt(),
            (UI_SCALE_MIN * 100f).roundToInt(),
            (UI_SCALE_MAX * 100f).roundToInt(),
        ),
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
                        commit(
                            input.text.toString().toFloatOrNull()
                                ?: (UI_SCALE_DEFAULT * 100f).roundToInt().toFloat(),
                        )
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
                if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
            },
            modifier = Modifier.fillMaxWidth(),
            label = tr("settings.page_scale_percent"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}