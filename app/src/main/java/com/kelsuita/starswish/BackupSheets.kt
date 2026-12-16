package com.kelsuita.starswish

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.BackupOptions
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun BackupSheetAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .semantics { if (!enabled) disabled() },
    ) {
        Icon(icon, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface)
    }
}

/** Bottom sheet letting the user choose which optional attachments go into a backup archive. */
@Composable
internal fun BackupOptionsSheet(
    visible: Boolean,
    initial: BackupOptions,
    busy: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (BackupOptions) -> Unit,
) {
    val backdrop = LocalModalBackdrop.current
    var draft by remember { mutableStateOf(initial) }
    LaunchedEffect(visible) { if (visible) draft = initial }
    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = visible,
        title = tr("backup.options_title"),
        startAction = { BackupSheetAction(iconClose, tr("common.cancel")) { if (!busy) onDismiss() } },
        endAction = { BackupSheetAction(iconOk, confirmLabel, enabled = !busy) { if (!busy) onConfirm(draft) } },
        onDismissRequest = { if (!busy) onDismiss() },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = tr("backup.options_core"),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            GlassCard(Modifier.fillMaxWidth()) {
                SwitchPreference(
                    title = tr("backup.option_images"),
                    summary = tr("backup.option_images_summary"),
                    checked = draft.cardImages,
                    onCheckedChange = { draft = draft.copy(cardImages = it) },
                )
                SwitchPreference(
                    title = tr("backup.option_app_lock"),
                    summary = tr("backup.option_app_lock_summary"),
                    checked = draft.appLock,
                    onCheckedChange = { draft = draft.copy(appLock = it) },
                )
                SwitchPreference(
                    title = tr("backup.option_webdav"),
                    summary = tr("backup.option_webdav_summary"),
                    checked = draft.webDavConfig,
                    onCheckedChange = { draft = draft.copy(webDavConfig = it) },
                )
                SwitchPreference(
                    title = tr("backup.option_read_config"),
                    summary = tr("backup.option_read_config_summary"),
                    checked = draft.accountReadConfig,
                    onCheckedChange = { draft = draft.copy(accountReadConfig = it) },
                )
                SwitchPreference(
                    title = tr("backup.option_fonts"),
                    summary = tr("backup.option_fonts_summary"),
                    checked = draft.customFonts,
                    onCheckedChange = { draft = draft.copy(customFonts = it) },
                )
            }
        }
    }
}

/**
 * Optional archive password prompt. [allowEmpty] is for creating backups (blank means no
 * encryption); restore prompts pass false so an empty answer is rejected.
 */
@Composable
internal fun BackupPasswordSheet(
    visible: Boolean,
    title: String,
    note: String,
    confirmLabel: String = tr("common.confirm"),
    allowEmpty: Boolean = false,
    busy: Boolean = false,
    error: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val backdrop = LocalModalBackdrop.current
    val input = rememberTextFieldState("")
    var localError by remember { mutableStateOf("") }
    LaunchedEffect(visible) {
        if (visible) {
            input.edit { replace(0, length, "") }
            localError = ""
        }
    }
    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = visible,
        title = title,
        startAction = { BackupSheetAction(iconClose, tr("common.cancel")) { if (!busy) onDismiss() } },
        endAction = {
            BackupSheetAction(iconOk, confirmLabel, enabled = !busy) {
                if (busy) return@BackupSheetAction
                val text = input.text.toString()
                if (!allowEmpty && text.isEmpty()) {
                    localError = tr("backup.password_required")
                } else {
                    localError = ""
                    onConfirm(text)
                }
            }
        },
        onDismissRequest = { if (!busy) onDismiss() },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().padding(innerPadding).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = note,
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    GlassTextField(
                        state = input,
                        label = tr("backup.password_field"),
                        outputTransformation = { replace(0, length, "•".repeat(length)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
            }
            val message = error.ifEmpty { localError }
            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (busy) {
                Text(
                    text = tr("backup.processing"),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
