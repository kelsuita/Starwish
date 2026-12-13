package com.kelsuita.starswish

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AccountCardImages
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.FieldError
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The card-face sheet: a live preview, the link field and the remove action.
 *
 * The preview is debounced so typing a long URL does not fire a request per keystroke, and it is
 * loaded with `persist = false`: only "保存" writes the file the card will keep offline.
 */
@Composable
internal fun CardImageSheet(
    show: Boolean,
    account: BankAccount,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val backdrop = LocalModalBackdrop.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val urlState = remember { TextFieldState("") }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val url = urlState.text.toString().trim()

    // Reopening starts from what is stored, not from a previous, abandoned draft.
    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        urlState.edit { replace(0, length, account.cardImageUrl) }
        error = ""
    }

    LaunchedEffect(show, url) {
        if (!show) return@LaunchedEffect
        if (url.isEmpty()) {
            preview = null
            return@LaunchedEffect
        }
        if (!AccountCardImages.isSupported(url)) {
            preview = null
            error = tr("account.card_image_invalid")
            return@LaunchedEffect
        }
        error = ""
        loading = true
        delay(600)
        preview = AccountCardImages.load(context, url, persist = false)?.asImageBitmap()
        loading = false
    }

    fun save() {
        // One save at a time: repeated taps must not launch parallel ensure() writes.
        if (saving) return
        if (url.isEmpty() || !AccountCardImages.isSupported(url)) {
            error = tr("account.card_image_invalid")
            return
        }
        saving = true
        scope.launch {
            val stored = AccountCardImages.ensure(context, url)
            saving = false
            if (stored) onSave(url) else error = tr("account.card_image_failed")
        }
    }

    GlassBottomSheet(
        backdrop = backdrop,
        progressiveBlur = true,
        show = show,
        title = tr("account.card_image"),
        startAction = {
            GlassIconButton(onClick = onDismiss) {
                Icon(iconClose, contentDescription = tr("common.cancel"), tint = MiuixTheme.colorScheme.onBackground)
            }
        },
        endAction = {
            GlassIconButton(onClick = { save() }) {
                Icon(iconOk, contentDescription = tr("common.save"), tint = MiuixTheme.colorScheme.onBackground)
            }
        },
        onDismissRequest = { if (!saving) onDismiss() },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
                .navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.586f)
                    .squircleClip(16.dp)
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                val image = preview
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        text = if (loading) tr("account.card_image_loading") else tr("account.card_image_preview"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            GlassTextField(
                state = urlState,
                inputTransformation = InputTransformation.maxLengthTrim(AccountCardImages.MAX_URL_LENGTH),
                label = tr("account.card_image_url"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            FieldError(error)
            if (account.cardImageUrl.isNotBlank()) {
                TextButton(
                    text = tr("account.card_image_remove"),
                    onClick = onRemove,
                    modifier = Modifier.fillMaxWidth(),
                    // Removing the card face is destructive, so the label carries the same error
                    // role Miuix uses for GlassDialogButtonRole.Destructive, including its
                    // disabled alpha.
                    colors = ButtonDefaults.textButtonColors(
                        textColor = MiuixTheme.colorScheme.error,
                        disabledTextColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
                    ),
                )
            }
        }
    }
}
