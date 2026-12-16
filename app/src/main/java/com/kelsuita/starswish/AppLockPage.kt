package com.kelsuita.starswish

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AppLock
import com.kelsuita.starswish.data.AppLockMode
import com.kelsuita.starswish.data.AppLockSettings
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.FieldError
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.Symbol
import com.kelsuita.starswish.ui.dialogFieldColors
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.statusChipBackground
import com.kelsuita.starswish.ui.statusChipContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 设置 → 安全 → 应用锁. Two mutually exclusive unlock methods are offered: the device's own lock
 * screen (preferred, nothing secret is stored by Starwish) and a Starwish PIN for devices without
 * a secure lock screen.
 */
@Composable
internal fun ColumnScope.AppLockSettingsPage(
    settings: AppLockSettings,
    deviceSecure: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onModeChange: (AppLockMode) -> Unit,
    onAutoLockChange: (Int) -> Unit,
    onLockOnScreenOffChange: (Boolean) -> Unit,
    onAllowScreenshotsChange: (Boolean) -> Unit,
    onSavePin: (String) -> Unit,
    onClearPin: () -> Unit,
    onCheckPin: (String) -> Boolean,
    onLockNow: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    var pinDialog by remember { mutableStateOf(false) }
    // Lifting the switch turns the lock on only after a PIN exists, so the app can never end up
    // locked with no way in.
    var enablePending by remember { mutableStateOf(false) }
    // Fixed while the dialog is open: saving a first PIN must not grow a current-PIN field while
    // the panel is still playing its exit animation.
    var pinRequiresCurrent by remember { mutableStateOf(false) }
    if (pinDialog) pinRequiresCurrent = settings.hasPin
    var clearPinVisible by remember { mutableStateOf(false) }
    // Switching the lock off is not just a toggle: it asks first, and needs the Starwish PIN again
    // when that PIN is the only way in, so a borrowed unlocked phone cannot quietly disable it.
    var disableVisible by remember { mutableStateOf(false) }
    // The five delays live in one sheet instead of five radio rows, so the PIN section stays above
    // the fold on small screens.
    var autoLockVisible by remember { mutableStateOf(false) }
    val backdrop = LocalModalBackdrop.current

    fun requestEnable(enabled: Boolean) {
        if (!enabled) {
            disableVisible = true
            return
        }
        if (deviceSecure || settings.hasPin) onEnabledChange(true)
        else {
            enablePending = true
            pinDialog = true
        }
    }

    CardSection(title = tr("app_lock.section_security")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("app_lock.title"),
                summary = tr("app_lock.summary"),
                checked = settings.enabled,
                onCheckedChange = ::requestEnable,
            )
            AnimatedVisibility(
                visible = settings.enabled,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column {
                    ArrowPreference(
                        title = tr("app_lock.lock_now"),
                        summary = tr("app_lock.lock_now_summary"),
                        onClick = onLockNow,
                    )
                    SwitchPreference(
                        title = tr("app_lock.screen_off"),
                        summary = tr("app_lock.screen_off_summary"),
                        checked = settings.lockOnScreenOff,
                        onCheckedChange = onLockOnScreenOffChange,
                    )
                    SwitchPreference(
                        title = tr("app_lock.allow_screenshots"),
                        summary = tr("app_lock.allow_screenshots_summary"),
                        checked = settings.allowScreenshots,
                        onCheckedChange = onAllowScreenshotsChange,
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = !deviceSecure,
            // The warning is a card of its own under the security card; without the top gap the
            // two white surfaces touched and read as one broken card.
            modifier = Modifier.padding(top = 12.dp),
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
        ) {
            Panel { Note(tr("app_lock.device_not_secure")) }
        }
    }

    AnimatedVisibility(
        visible = settings.enabled,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AnimatedVisibility(
                visible = settings.hasPin && deviceSecure,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                CardSection(title = tr("app_lock.section_method")) {
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                        RadioButtonPreference(
                            title = tr("app_lock.method_device"),
                            summary = tr("app_lock.method_device_summary"),
                            selected = settings.mode == AppLockMode.DEVICE,
                            onClick = { onModeChange(AppLockMode.DEVICE) },
                        )
                        RadioButtonPreference(
                            title = tr("app_lock.method_pin"),
                            summary = tr("app_lock.method_pin_summary"),
                            selected = settings.mode == AppLockMode.PIN,
                            onClick = { onModeChange(AppLockMode.PIN) },
                        )
                    }
                }
            }
            CardSection(title = tr("app_lock.section_auto")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    ArrowPreference(
                        title = autoLockLabel(settings.autoLockSeconds),
                        summary = tr("app_lock.auto_summary"),
                        onClick = { autoLockVisible = true },
                    )
                }
            }
            CardSection(title = tr("app_lock.section_pin")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    ArrowPreference(
                        title = if (settings.hasPin) tr("app_lock.pin_change") else tr("app_lock.pin_set"),
                        summary = if (settings.hasPin) tr("app_lock.pin_set_summary")
                        else tr("app_lock.pin_missing_summary"),
                        onClick = {
                            enablePending = false
                            pinDialog = true
                        },
                    )
                    AnimatedVisibility(
                        // Removing the PIN also switches the lock off, so it is safe on devices
                        // without a keyguard too: a PIN-only user must still be able to clear it.
                        visible = settings.hasPin,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        Column {
                            ArrowPreference(
                                title = tr("app_lock.pin_clear"),
                                summary = tr("app_lock.pin_clear_summary"),
                                // The row is destructive, so it carries the same error role the
                                // removal dialog uses, including the disabled alpha.
                                titleColor = BasicComponentDefaults.titleColor(
                                    color = MiuixTheme.colorScheme.error,
                                    disabledColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
                                ),
                                onClick = { clearPinVisible = true },
                            )
                            // Without a keyguard the PIN is the only way in, and removing it needs
                            // the PIN: a forgotten one cannot be reset, so point at the backup
                            // while the user can still act on it.
                            AnimatedVisibility(
                                visible = !deviceSecure,
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                            ) {
                                ArrowPreference(
                                    title = tr("app_lock.forgot_title"),
                                    summary = tr("app_lock.forgot_summary"),
                                    onClick = onOpenBackup,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    GlassBottomSheet(
        backdrop = backdrop,
        show = autoLockVisible,
        enableNestedScroll = false,
        title = tr("app_lock.section_auto"),
        startAction = {
            GlassIconButton(onClick = { autoLockVisible = false }) {
                Icon(
                    iconClose,
                    contentDescription = tr("common.cancel"),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        onDismissRequest = { autoLockVisible = false },
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                AppLock.AutoLockChoices.forEach { seconds ->
                    RadioButtonPreference(
                        title = autoLockLabel(seconds),
                        selected = settings.autoLockSeconds == seconds,
                        onClick = {
                            onAutoLockChange(seconds)
                            autoLockVisible = false
                        },
                    )
                }
            }
        }
    }

    // Removing the PIN also switches the lock off (see SavingsStore.clearAppLockPin), which is a
    // bigger change than the row title suggests: confirm it first, and require the current PIN so a
    // borrowed unlocked phone cannot quietly strip the protection either.
    DialogHost(clearPinVisible) { finished ->
        AppLockConfirmDialog(
            show = clearPinVisible,
            title = tr("app_lock.pin_clear_confirm_title"),
            message = tr("app_lock.pin_clear_confirm_message"),
            actionText = tr("app_lock.pin_clear"),
            // The row is only offered while a PIN exists, so this always asks for it in practice.
            requirePin = settings.hasPin,
            onDismiss = { clearPinVisible = false },
            onDismissFinished = finished,
            onVerifyPin = onCheckPin,
            onConfirm = {
                onClearPin()
                clearPinVisible = false
            },
        )
    }

    DialogHost(disableVisible) { finished ->
        AppLockConfirmDialog(
            show = disableVisible,
            title = tr("app_lock.disable_confirm_title"),
            message = tr("app_lock.disable_confirm_message"),
            actionText = tr("app_lock.disable_confirm_action"),
            requirePin = settings.hasPin,
            onDismiss = { disableVisible = false },
            onDismissFinished = finished,
            onVerifyPin = onCheckPin,
            onConfirm = {
                onEnabledChange(false)
                disableVisible = false
            },
        )
    }

    // DialogHost keeps the panel composed while Miuix plays its exit spring; removing it with a
    // bare `if` used to cut the hide animation off and snap the sheet away.
    DialogHost(pinDialog) { finished ->
        AppPinDialog(
            show = pinDialog,
            requireCurrent = pinRequiresCurrent,
            // Only a device without its own lock screen can be locked out for good.
            noRecoveryWarning = !deviceSecure,
            onDismiss = {
                pinDialog = false
                enablePending = false
            },
            onDismissFinished = finished,
            onVerifyCurrent = onCheckPin,
            onSave = { pin ->
                onSavePin(pin)
                pinDialog = false
                if (enablePending) {
                    enablePending = false
                    onEnabledChange(true)
                }
            },
        )
    }
}

/** The label of one auto-lock delay, shared by the settings row and its sheet. */
private fun autoLockLabel(seconds: Int): String = tr(
    when (seconds) {
        0 -> "app_lock.auto_immediately"
        15 -> "app_lock.auto_fifteen_seconds"
        30 -> "app_lock.auto_thirty_seconds"
        300 -> "app_lock.auto_five_minutes"
        else -> "app_lock.auto_one_minute"
    },
)

/** Replaces every digit with a dot in the visual buffer; the state keeps the real PIN. */
private val PinMask = OutputTransformation {
    if (length > 0) replace(0, length, "•".repeat(length))
}

/**
 * Password fields rather than a step-by-step keypad: the digits stay masked, the confirm step
 * cannot get out of sync with the first one, and the same dialog serves setting and changing.
 * Changing an existing PIN also asks for the current one, so an unlocked phone cannot be used to
 * take the lock over.
 */
@Composable
private fun AppPinDialog(
    show: Boolean,
    requireCurrent: Boolean,
    noRecoveryWarning: Boolean,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onVerifyCurrent: (String) -> Boolean,
    onSave: (String) -> Unit,
) {
    val current = remember { TextFieldState("") }
    val first = remember { TextFieldState("") }
    val second = remember { TextFieldState("") }
    var error by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val currentFocus = remember { FocusRequester() }
    val firstFocus = remember { FocusRequester() }
    val secondFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // The dialog is a popup window; wait a frame for it to attach before requesting focus so
        // the numeric IME comes up on its own, on the first field the user has to fill.
        withFrameNanos { }
        if (requireCurrent) currentFocus.requestFocus() else firstFocus.requestFocus()
    }

    fun submit() {
        if (checking) return
        val pin = AppLock.normalizeNewPin(first.text.toString())
        error = when {
            pin == null -> tr("app_lock.pin_length", AppLock.NEW_PIN_LENGTH)
            second.text.toString() != pin -> tr("app_lock.pin_mismatch")
            else -> ""
        }
        if (error.isNotEmpty() || pin == null) return
        if (!requireCurrent) {
            onSave(pin)
            return
        }
        // The digest is deliberately slow; keep it off the main thread like the lock screen does.
        checking = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { onVerifyCurrent(current.text.toString()) }
            checking = false
            if (ok) onSave(pin) else error = tr("app_lock.pin_current_wrong")
        }
    }

    AppDialog(
        show = show,
        title = tr("app_lock.pin_title"),
        onDismiss = onDismiss,
        onDismissFinished = onDismissFinished,
        // Tight field stack above a wide gap before the buttons, so the three inputs read as one
        // group instead of drifting towards the actions.
        contentSpacing = 12.dp,
        actionSpacing = 24.dp,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                DialogAction(
                    text = tr("common.save"),
                    onClick = ::submit,
                    modifier = Modifier.weight(1f),
                    enabled = !checking,
                    role = GlassDialogButtonRole.Primary,
                )
            }
        },
    ) {
        if (requireCurrent) {
            GlassTextField(
                state = current,
                modifier = Modifier.focusRequester(currentFocus),
                inputTransformation = InputTransformation.maxLengthTrim(AppLock.MAX_PIN_LENGTH)
                    .thenInput { error = "" },
                label = tr("app_lock.pin_current"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Next,
                ),
                onKeyboardAction = { firstFocus.requestFocus() },
                outputTransformation = PinMask,
                colors = dialogFieldColors(error.isNotEmpty()),
            )
        }
        GlassTextField(
            state = first,
            modifier = Modifier.focusRequester(firstFocus),
            inputTransformation = InputTransformation.maxLengthTrim(AppLock.MAX_PIN_LENGTH)
                .thenInput { error = "" },
            label = tr("app_lock.pin_new"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Next,
            ),
            onKeyboardAction = { secondFocus.requestFocus() },
            outputTransformation = PinMask,
            colors = dialogFieldColors(error.isNotEmpty()),
        )
        GlassTextField(
            state = second,
            modifier = Modifier.focusRequester(secondFocus),
            inputTransformation = InputTransformation.maxLengthTrim(AppLock.MAX_PIN_LENGTH)
                .thenInput { error = "" },
            label = tr("app_lock.pin_confirm"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
            ),
            // Done saves just like the button; the IME stays open so a rejected PIN can be fixed.
            onKeyboardAction = { submit() },
            outputTransformation = PinMask,
            colors = dialogFieldColors(error.isNotEmpty()),
        )
        FieldError(error)
        Note(tr("app_lock.pin_hint"))
        if (noRecoveryWarning) {
            Text(
                text = tr("app_lock.pin_no_recovery"),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
            )
        }
    }
}

/** `then` on an InputTransformation without importing the compose helper at every call site. */
private fun InputTransformation.thenInput(block: () -> Unit): InputTransformation = then { block() }

/**
 * Confirms a change that can leave the app unprotected (turning the lock off, removing the PIN).
 * Whenever a Starwish PIN exists it must be typed again, so an unlocked phone left on a table
 * cannot be used to strip the protection quietly. A device-only lock needs no extra secret: its
 * own keyguard already guards the setting.
 */
@Composable
private fun AppLockConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    actionText: String,
    requirePin: Boolean,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onConfirm: () -> Unit,
) {
    val pin = remember { TextFieldState("") }
    var error by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pinFocus = remember { FocusRequester() }
    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        // Start every open empty: a cancelled attempt must not carry its digits into the next one.
        pin.setTextAndPlaceCursorAtEnd("")
        error = ""
        if (!requirePin) return@LaunchedEffect
        withFrameNanos { }
        pinFocus.requestFocus()
    }

    fun confirm() {
        if (checking) return
        if (!requirePin) {
            onConfirm()
            return
        }
        val value = pin.text.toString()
        if (AppLock.normalizePin(value) == null) {
            error = tr("app_lock.pin_invalid", AppLock.MIN_PIN_LENGTH, AppLock.MAX_PIN_LENGTH)
            return
        }
        checking = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { onVerifyPin(value) }
            checking = false
            if (ok) onConfirm() else {
                error = tr("app_lock.pin_current_wrong")
                pin.setTextAndPlaceCursorAtEnd("")
            }
        }
    }

    AppDialog(
        show = show,
        title = title,
        onDismiss = onDismiss,
        onDismissFinished = onDismissFinished,
        contentSpacing = 12.dp,
        actionSpacing = 24.dp,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                DialogAction(
                    text = actionText,
                    onClick = ::confirm,
                    modifier = Modifier.weight(1f),
                    enabled = !checking,
                    role = GlassDialogButtonRole.Destructive,
                )
            }
        },
    ) {
        Note(message)
        if (requirePin) {
            GlassTextField(
                state = pin,
                modifier = Modifier.focusRequester(pinFocus),
                inputTransformation = InputTransformation.maxLengthTrim(AppLock.MAX_PIN_LENGTH)
                    .thenInput { error = "" },
                label = tr("app_lock.pin_current"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = { confirm() },
                outputTransformation = PinMask,
                colors = dialogFieldColors(error.isNotEmpty()),
            )
            FieldError(error)
        }
    }
}

/**
 * The full-screen lock. It is drawn over the app rather than replacing it so nothing has to be
 * recomposed from scratch after unlocking; the opaque surface plus the activity's FLAG_SECURE keep
 * the balances out of view and out of the recents thumbnail.
 */
@Composable
internal fun AppLockGate(
    settings: AppLockSettings,
    deviceSecure: Boolean,
    onUnlockDevice: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    pinRetryAfterMillis: () -> Long,
    pinFailedAttempts: () -> Int,
    onUnlocked: () -> Unit,
    onExit: () -> Unit,
    /** False while the gate is fading out after a successful unlock. */
    interactive: Boolean = true,
) {
    // A PIN-only device cannot offer the system prompt, so the keypad is the only way in.
    var pinMode by remember(settings.mode, deviceSecure) {
        mutableStateOf(settings.mode == AppLockMode.PIN || !deviceSecure)
    }
    var entered by remember { mutableStateOf("") }
    var shakeTick by remember { mutableStateOf(0) }
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val pinLength = settings.pinLength.coerceIn(AppLock.MIN_PIN_LENGTH, AppLock.MAX_PIN_LENGTH)
    var retryAfter by remember { mutableStateOf(pinRetryAfterMillis()) }
    var failedAttempts by remember { mutableStateOf(pinFailedAttempts()) }
    // Tick the cooldown down once a second; the deadline itself lives in the store so a
    // rotation or a process restart cannot skip it.
    LaunchedEffect(retryAfter > 0L) {
        while (retryAfter > 0L) {
            delay(1_000)
            retryAfter = pinRetryAfterMillis()
        }
    }

    // Back leaves the app instead of revealing anything behind the lock screen. Once the unlock
    // succeeded the gate only plays its fade-out, so back must fall through to the app again.
    BackHandler(enabled = interactive) { onExit() }

    LaunchedEffect(shakeTick) {
        if (shakeTick == 0) return@LaunchedEffect
        shake.snapTo(0f)
        shake.animateTo(
            0f,
            keyframes {
                durationMillis = 320
                -14f at 40
                14f at 90
                -10f at 140
                10f at 190
                -6f at 240
                6f at 280
            },
        )
    }

    LaunchedEffect(entered, interactive) {
        if (!interactive || !pinMode || settings.pinLength <= 0 || entered.length != settings.pinLength) {
            return@LaunchedEffect
        }
        val ok = withContext(Dispatchers.Default) { onVerifyPin(entered) }
        if (ok) {
            onUnlocked()
        } else {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            shakeTick++
            entered = ""
            retryAfter = pinRetryAfterMillis()
            failedAttempts = pinFailedAttempts()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .squircleSurface(color = statusChipBackground(), cornerRadius = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Symbol("star", statusChipContent(), Modifier.size(40.dp))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = tr("app_lock.locked_title"),
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("app_lock.locked_summary"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            AnimatedContent(
                targetState = pinMode,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) },
                label = "unlock-method",
            ) { pin ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    if (pin) {
                        val progressLabel = tr("app_lock.pin_progress", entered.length, pinLength)
                        Row(
                            modifier = Modifier
                                .offset(x = shake.value.dp)
                                .semantics { contentDescription = progressLabel },
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            repeat(pinLength) { index ->
                                val dotColor by animateColorAsState(
                                    targetValue = if (index < entered.length) MiuixTheme.colorScheme.primary
                                    else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f),
                                    animationSpec = tween(260),
                                    label = "pin-dot",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("", "0", "⌫"),
                            ).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    row.forEach { key ->
                                        when {
                                            key.isEmpty() -> Box(Modifier.weight(1f))
                                            key == "⌫" -> PinKey(key, Modifier.weight(1f), tr("app_lock.pin_backspace")) {
                                                if (interactive && retryAfter <= 0L && entered.isNotEmpty()) entered = entered.dropLast(1)
                                            }
                                            else -> PinKey(key, Modifier.weight(1f)) {
                                                if (interactive && retryAfter <= 0L && entered.length < pinLength) entered += key
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        AnimatedVisibility(
                            visible = AppLock.warnsAttemptsLeft(failedAttempts, retryAfter),
                            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                        ) {
                            Text(
                                text = tr(
                                    "app_lock.pin_attempts_left",
                                    AppLock.remainingFreeAttempts(failedAttempts),
                                ),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        AnimatedVisibility(
                            visible = retryAfter > 0L,
                            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                        ) {
                            Text(
                                text = tr("app_lock.pin_cooldown", (retryAfter + 999L) / 1000L),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                        if (deviceSecure) {
                            TextButton(
                                text = tr("app_lock.use_device"),
                                onClick = {
                                    if (interactive) {
                                        entered = ""
                                        pinMode = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Button(
                            onClick = { if (interactive) onUnlockDevice() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = primaryButtonColors(),
                        ) {
                            Text(tr("app_lock.unlock_device"))
                        }
                        if (settings.hasPin) {
                            TextButton(
                                text = tr("app_lock.use_pin"),
                                onClick = {
                                    if (interactive) {
                                        entered = ""
                                        pinMode = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.PinKey(
    label: String,
    modifier: Modifier,
    description: String? = null,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = if (description == null) modifier
        else modifier.semantics { contentDescription = description },
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(vertical = 16.dp),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainerHigh),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}
