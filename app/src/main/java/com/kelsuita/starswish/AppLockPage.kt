package com.kelsuita.starswish

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AppLock
import com.kelsuita.starswish.data.AppLockSettings
import com.kelsuita.starswish.data.Biometrics
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.AppDialog
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.DialogAction
import com.kelsuita.starswish.ui.DialogHost
import com.kelsuita.starswish.ui.FieldError
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Symbol
import com.kelsuita.starswish.ui.dialogFieldColors
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.statusChipBackground
import com.kelsuita.starswish.ui.statusChipContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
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

/**
 * 设置 → 安全 → 应用锁.
 *
 * The model follows Keyguard's vault lock: the Starwish PIN is the credential, biometrics is an
 * optional shortcut, and the lock settings cover the delay, screen-off, reboot, persisted
 * unlock state and biometric timeout. The UI stays in Miuix 0.9.5.
 */
@Composable
internal fun ColumnScope.AppLockSettingsPage(
    settings: AppLockSettings,
    biometricAvailable: Boolean,
    onEnabledChange: (enabled: Boolean, pinVerified: Boolean) -> Boolean,
    onAutoLockChange: (Int) -> Unit,
    onLockOnScreenOffChange: (Boolean) -> Unit,
    onPersistUnlockedChange: (Boolean) -> Unit,
    onLockAfterRebootChange: (Boolean) -> Unit,
    onBiometricEnabledChange: (Boolean) -> Unit,
    onBiometricRequireConfirmationChange: (Boolean) -> Unit,
    onBiometricTimeoutChange: (Long) -> Unit,
    onAutoUnlockBiometricChange: (Boolean) -> Unit,
    onSavePin: suspend (pin: String, enableLock: Boolean) -> Boolean,
    onClearPin: () -> Boolean,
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
    var disableVisible by remember { mutableStateOf(false) }
    var enableVisible by remember { mutableStateOf(false) }
    var autoLockVisible by remember { mutableStateOf(false) }
    var biometricTimeoutVisible by remember { mutableStateOf(false) }
    var autoUnlockVisible by remember { mutableStateOf(false) }
    val backdrop = LocalModalBackdrop.current
    val latestSettings by rememberUpdatedState(settings)

    fun requestEnable(enabled: Boolean) {
        if (!enabled) {
            disableVisible = true
            return
        }
        if (latestSettings.hasPin) {
            enableVisible = true
        } else {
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
                        title = tr("app_lock.persist"),
                        summary = tr("app_lock.persist_summary"),
                        checked = settings.persistUnlocked,
                        onCheckedChange = onPersistUnlockedChange,
                    )
                    AnimatedVisibility(
                        visible = settings.persistUnlocked,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        SwitchPreference(
                            title = tr("app_lock.lock_after_reboot"),
                            summary = tr("app_lock.lock_after_reboot_summary"),
                            checked = settings.lockAfterReboot,
                            onCheckedChange = onLockAfterRebootChange,
                        )
                    }
                }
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

    CardSection(title = tr("app_lock.section_biometric")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("app_lock.biometric"),
                summary = if (biometricAvailable || settings.biometricEnabled) {
                    tr("app_lock.biometric_summary")
                } else {
                    tr("app_lock.biometric_unavailable")
                },
                checked = settings.biometricEnabled,
                enabled = biometricAvailable || settings.biometricEnabled,
                onCheckedChange = onBiometricEnabledChange,
            )
            AnimatedVisibility(
                visible = settings.biometricEnabled,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column {
                    SwitchPreference(
                        title = tr("app_lock.biometric_confirm"),
                        summary = tr("app_lock.biometric_confirm_summary"),
                        checked = settings.biometricRequireConfirmation,
                        onCheckedChange = onBiometricRequireConfirmationChange,
                    )
                    ArrowPreference(
                        title = tr("app_lock.auto_biometric"),
                        summary = if (settings.autoUnlockBiometric) tr("app_lock.auto_biometric_biometric")
                        else tr("app_lock.auto_biometric_none"),
                        onClick = { autoUnlockVisible = true },
                    )
                    ArrowPreference(
                        title = tr("app_lock.biometric_timeout"),
                        summary = biometricTimeoutLabel(settings.biometricTimeoutSeconds),
                        onClick = { biometricTimeoutVisible = true },
                    )
                }
            }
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
                // Removing the PIN also switches the lock off.
                visible = settings.hasPin,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column {
                    ArrowPreference(
                        title = tr("app_lock.pin_clear"),
                        summary = tr("app_lock.pin_clear_summary"),
                        titleColor = BasicComponentDefaults.titleColor(
                            color = MiuixTheme.colorScheme.error,
                            disabledColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
                        ),
                        onClick = { clearPinVisible = true },
                    )
                    ArrowPreference(
                        title = tr("app_lock.forgot_title"),
                        summary = tr("app_lock.forgot_summary"),
                        onClick = onOpenBackup,
                    )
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

    GlassBottomSheet(
        backdrop = backdrop,
        show = biometricTimeoutVisible,
        enableNestedScroll = false,
        title = tr("app_lock.biometric_timeout"),
        startAction = {
            GlassIconButton(onClick = { biometricTimeoutVisible = false }) {
                Icon(
                    iconClose,
                    contentDescription = tr("common.cancel"),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        onDismissRequest = { biometricTimeoutVisible = false },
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
                AppLock.BiometricTimeoutChoices.forEach { seconds ->
                    RadioButtonPreference(
                        title = biometricTimeoutLabel(seconds),
                        selected = settings.biometricTimeoutSeconds == seconds,
                        onClick = {
                            onBiometricTimeoutChange(seconds)
                            biometricTimeoutVisible = false
                        },
                    )
                }
            }
        }
    }

    GlassBottomSheet(
        backdrop = backdrop,
        show = autoUnlockVisible,
        enableNestedScroll = false,
        title = tr("app_lock.auto_biometric"),
        startAction = {
            GlassIconButton(onClick = { autoUnlockVisible = false }) {
                Icon(
                    iconClose,
                    contentDescription = tr("common.cancel"),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        onDismissRequest = { autoUnlockVisible = false },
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
                RadioButtonPreference(
                    title = tr("app_lock.auto_biometric_none"),
                    selected = !settings.autoUnlockBiometric,
                    onClick = {
                        onAutoUnlockBiometricChange(false)
                        autoUnlockVisible = false
                    },
                )
                RadioButtonPreference(
                    title = tr("app_lock.auto_biometric_biometric"),
                    selected = settings.autoUnlockBiometric,
                    onClick = {
                        onAutoUnlockBiometricChange(true)
                        autoUnlockVisible = false
                    },
                )
            }
        }
    }

    // Removing the PIN also switches the lock off (see SavingsStore.clearAppLockPin), which is a
    // bigger change than the row title suggests: confirm it first and require the current PIN.
    DialogHost(clearPinVisible) { finished ->
        AppLockConfirmDialog(
            show = clearPinVisible,
            title = tr("app_lock.pin_clear_confirm_title"),
            message = tr("app_lock.pin_clear_confirm_message"),
            actionText = tr("app_lock.pin_clear"),
            requirePin = settings.hasPin,
            onDismiss = { clearPinVisible = false },
            onDismissFinished = finished,
            onVerifyPin = onCheckPin,
            onConfirm = {
                onClearPin().also { if (it) clearPinVisible = false }
            },
        )
    }

    DialogHost(enableVisible) { finished ->
        AppLockConfirmDialog(
            show = enableVisible,
            title = tr("app_lock.title"),
            message = tr("app_lock.enable_confirm_message"),
            actionText = tr("common.confirm"),
            requirePin = settings.hasPin,
            role = GlassDialogButtonRole.Primary,
            onDismiss = { enableVisible = false },
            onDismissFinished = finished,
            onVerifyPin = onCheckPin,
            onConfirm = {
                onEnabledChange(true, true).also { if (it) enableVisible = false }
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
                onEnabledChange(false, false).also { if (it) disableVisible = false }
            },
        )
    }

    DialogHost(pinDialog) { finished ->
        AppPinDialog(
            show = pinDialog,
            requireCurrent = pinRequiresCurrent,
            onDismiss = {
                pinDialog = false
                enablePending = false
            },
            onDismissFinished = finished,
            onVerifyCurrent = onCheckPin,
            onSave = { pin ->
                val saved = onSavePin(pin, enablePending)
                if (saved) {
                    pinDialog = false
                    enablePending = false
                }
                saved
            },
        )
    }
}

/** The label of one auto-lock delay, shared by the settings row and its sheet. */
private fun autoLockLabel(seconds: Int): String = tr(autoLockLabelKey(seconds))

private fun autoLockLabelKey(seconds: Int): String = when (seconds) {
    0 -> "app_lock.auto_immediately"
    60 -> "app_lock.auto_one_minute"
    300 -> "app_lock.auto_five_minutes"
    900 -> "app_lock.auto_fifteen_minutes"
    1800 -> "app_lock.auto_thirty_minutes"
    3600 -> "app_lock.auto_one_hour"
    14400 -> "app_lock.auto_four_hours"
    else -> "app_lock.auto_never"
}

/** Short label for the Settings row summary. */
internal fun autoLockShortLabel(seconds: Int): String = tr(
    when (seconds) {
        0 -> "app_lock.auto_short_immediately"
        60 -> "app_lock.auto_short_one_minute"
        300 -> "app_lock.auto_short_five_minutes"
        900 -> "app_lock.auto_short_fifteen_minutes"
        1800 -> "app_lock.auto_short_thirty_minutes"
        3600 -> "app_lock.auto_short_one_hour"
        14400 -> "app_lock.auto_short_four_hours"
        else -> "app_lock.auto_short_never"
    },
)

private fun biometricTimeoutLabel(seconds: Long): String = tr(
    when (seconds) {
        0L -> "app_lock.biometric_timeout_immediately"
        8L * 60 * 60 -> "app_lock.biometric_timeout_8_hours"
        24L * 60 * 60 -> "app_lock.biometric_timeout_24_hours"
        7L * 24 * 60 * 60 -> "app_lock.biometric_timeout_7_days"
        14L * 24 * 60 * 60 -> "app_lock.biometric_timeout_14_days"
        else -> "app_lock.biometric_timeout_never"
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
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onVerifyCurrent: (String) -> Boolean,
    onSave: suspend (String) -> Boolean,
) {
    val current = remember { TextFieldState("") }
    val first = remember { TextFieldState("") }
    val second = remember { TextFieldState("") }
    var error by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val currentFocus = remember { FocusRequester() }
    val firstFocus = remember { FocusRequester() }
    val secondFocus = remember { FocusRequester() }
    LaunchedEffect(show) {
        if (!show) {
            activeJob?.cancel()
            activeJob = null
            checking = false
            return@LaunchedEffect
        }
        current.setTextAndPlaceCursorAtEnd("")
        first.setTextAndPlaceCursorAtEnd("")
        second.setTextAndPlaceCursorAtEnd("")
        error = ""
        checking = false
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
        // Verification and PBKDF2 hashing are deliberately slow; keep both off the main thread.
        checking = true
        activeJob = scope.launch {
            try {
                if (requireCurrent) {
                    val ok = withContext(Dispatchers.Default) { onVerifyCurrent(current.text.toString()) }
                    if (!show) return@launch
                    if (!ok) {
                        error = tr("app_lock.pin_current_wrong")
                        return@launch
                    }
                }
                val saved = onSave(pin)
                if (!show) return@launch
                if (!saved) error = tr("app_lock.save_failed")
            } finally {
                checking = false
                activeJob = null
            }
        }
    }

    AppDialog(
        show = show,
        title = tr("app_lock.pin_title"),
        onDismiss = { if (!checking) onDismiss() },
        onDismissFinished = onDismissFinished,
        // Tight field stack above a wide gap before the buttons, so the three inputs read as one
        // group instead of drifting towards the actions.
        contentSpacing = 12.dp,
        actionSpacing = 24.dp,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(
                    text = tr("common.cancel"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    enabled = !checking,
                )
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
                inputTransformation = pinInputTransformation { error = "" },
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
            inputTransformation = pinInputTransformation { error = "" },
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
            inputTransformation = pinInputTransformation { error = "" },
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
    }
}

/** Rejects non-ASCII digits (such as full-width IME characters) so every entered digit works on the lock keypad. */
private fun pinInputTransformation(onChanged: () -> Unit): InputTransformation =
    InputTransformation.maxLengthTrim(AppLock.MAX_PIN_LENGTH)
        .then {
            if (!asCharSequence().all(AppLock::isAsciiDigit)) revertAllChanges()
        }
        .thenInput(onChanged)

/** `then` on an InputTransformation without importing the compose helper at every call site. */
private fun InputTransformation.thenInput(block: () -> Unit): InputTransformation = then { block() }

/**
 * Confirms a change that alters lock protection (turning the lock on/off, removing the PIN).
 * A Starwish PIN must be typed again, so an unlocked phone left on a table cannot be used to
 * quietly change the protection.
 */
@Composable
private fun AppLockConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    actionText: String,
    requirePin: Boolean,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Destructive,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onConfirm: () -> Boolean,
) {
    val pin = remember { TextFieldState("") }
    var error by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val pinFocus = remember { FocusRequester() }
    LaunchedEffect(show) {
        if (!show) {
            activeJob?.cancel()
            activeJob = null
            checking = false
            return@LaunchedEffect
        }
        // Start every open empty: a cancelled attempt must not carry its digits into the next one.
        pin.setTextAndPlaceCursorAtEnd("")
        error = ""
        checking = false
        if (!requirePin) return@LaunchedEffect
        withFrameNanos { }
        pinFocus.requestFocus()
    }

    fun confirm() {
        if (checking) return
        if (!requirePin) {
            if (!onConfirm()) error = tr("app_lock.save_failed")
            return
        }
        val value = pin.text.toString()
        if (AppLock.normalizePin(value) == null) {
            error = tr("app_lock.pin_invalid", AppLock.MIN_PIN_LENGTH, AppLock.MAX_PIN_LENGTH)
            return
        }
        checking = true
        activeJob = scope.launch {
            try {
                val ok = withContext(Dispatchers.Default) { onVerifyPin(value) }
                if (!show) return@launch
                if (ok) {
                    if (!onConfirm()) error = tr("app_lock.save_failed")
                } else {
                    error = tr("app_lock.pin_current_wrong")
                    pin.setTextAndPlaceCursorAtEnd("")
                }
            } finally {
                checking = false
                activeJob = null
            }
        }
    }

    AppDialog(
        show = show,
        title = title,
        onDismiss = { if (!checking) onDismiss() },
        onDismissFinished = onDismissFinished,
        contentSpacing = 12.dp,
        actionSpacing = 24.dp,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(
                    text = tr("common.cancel"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    enabled = !checking,
                )
                DialogAction(
                    text = actionText,
                    onClick = ::confirm,
                    modifier = Modifier.weight(1f),
                    enabled = !checking,
                    role = role,
                )
            }
        },
    ) {
        Note(message)
        if (requirePin) {
            GlassTextField(
                state = pin,
                modifier = Modifier.focusRequester(pinFocus),
                inputTransformation = pinInputTransformation { error = "" },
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
 *
 * PIN is the only credential. Biometrics is an optional shortcut with its own timeout, and a
 * forgotten PIN can be reset after verifying the device's own lock screen.
 */
@Composable
internal fun AppLockGate(
    settings: AppLockSettings,
    deviceSecure: Boolean,
    onVerifyPin: (String) -> Boolean,
    pinRetryAfterMillis: () -> Long,
    pinFailedAttempts: () -> Int,
    biometricAllowed: () -> Boolean,
    onUnlocked: (usedBiometric: Boolean) -> Unit,
    onResetPin: suspend (String) -> Boolean,
    onExit: () -> Unit,
    /** False while the gate is fading out after a successful unlock. */
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    var entered by remember { mutableStateOf("") }
    var shakeTick by remember { mutableStateOf(0) }
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val pinLength = settings.pinLength.takeIf { it in AppLock.MIN_PIN_LENGTH..AppLock.MAX_PIN_LENGTH }
        ?: AppLock.NEW_PIN_LENGTH
    var retryAfter by remember { mutableStateOf(pinRetryAfterMillis()) }
    var failedAttempts by remember { mutableStateOf(pinFailedAttempts()) }
    var biometricBusy by remember { mutableStateOf(false) }
    var biometricReady by remember { mutableStateOf(false) }
    var biometricMessage by remember { mutableStateOf("") }
    var forgotError by remember { mutableStateOf("") }
    var resetPinVisible by remember { mutableStateOf(false) }
    val interactiveNow by rememberUpdatedState(interactive)
    val unlockNow by rememberUpdatedState(onUnlocked)

    val resetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            resetPinVisible = true
        }
    }

    fun startBiometric() {
        if (!interactiveNow || biometricBusy) return
        biometricMessage = ""
        if (!biometricAllowed()) {
            biometricMessage = tr("app_lock.biometric_pin_required")
            return
        }
        val activity = context as? Activity ?: return
        biometricBusy = true
        val started = Biometrics.authenticate(
            activity = activity,
            title = tr("app_lock.biometric_prompt_title"),
            negativeText = tr("app_lock.use_pin"),
        ) { success ->
            biometricBusy = false
            if (!interactiveNow) return@authenticate
            if (success) {
                if (settings.biometricRequireConfirmation) {
                    biometricReady = true
                } else {
                    unlockNow(true)
                }
            }
        }
        if (!started) {
            biometricBusy = false
            biometricMessage = tr("app_lock.biometric_failed")
        }
    }

    var autoPrompted by remember { mutableStateOf(false) }
    LaunchedEffect(interactive, settings.biometricEnabled, settings.autoUnlockBiometric) {
        if (interactive && !autoPrompted && settings.biometricEnabled &&
            settings.autoUnlockBiometric && biometricAllowed()
        ) {
            autoPrompted = true
            startBiometric()
        }
    }

    fun requestPinReset() {
        forgotError = ""
        if (!deviceSecure) {
            forgotError = tr("app_lock.forgot_no_device_lock")
            return
        }
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val intent = runCatching {
            keyguard?.createConfirmDeviceCredentialIntent(
                tr("app_lock.forgot_pin_title"),
                tr("app_lock.forgot_pin_summary"),
            )
        }.getOrNull()
        if (intent == null) {
            forgotError = tr("app_lock.forgot_no_device_lock")
            return
        }
        runCatching { resetLauncher.launch(intent) }
            .onFailure { forgotError = tr("app_lock.forgot_no_device_lock") }
    }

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
                durationMillis = 360
                0f at 0
                -10f at 60
                10f at 120
                -6f at 180
                6f at 240
                0f at 360
            },
        )
    }

    // Check once the dots reach the stored length; a valid PIN never leaves the field half-typed.
    LaunchedEffect(entered, interactive, retryAfter) {
        if (!interactive || retryAfter > 0L || entered.length != pinLength) {
            return@LaunchedEffect
        }
        val ok = withContext(Dispatchers.Default) { onVerifyPin(entered) }
        if (ok) {
            entered = ""
            unlockNow(false)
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

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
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

                if (biometricReady) {
                    Button(
                        onClick = { if (interactive) onUnlocked(true) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = primaryButtonColors(),
                    ) {
                        Text(tr("app_lock.biometric_confirm_button"))
                    }
                } else if (settings.biometricEnabled) {
                    val allowed = biometricAllowed()
                    if (!allowed) {
                        Text(
                            text = tr("app_lock.biometric_pin_required"),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    TextButton(
                        text = tr("app_lock.biometric_unlock_button"),
                        onClick = { if (interactive) startBiometric() },
                        enabled = interactive && !biometricBusy && allowed,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (biometricMessage.isNotEmpty()) {
                    Text(
                        text = biometricMessage,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                TextButton(
                    text = tr("app_lock.forgot_pin"),
                    onClick = { if (interactive) requestPinReset() },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (forgotError.isNotEmpty()) {
                    Text(
                        text = forgotError,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    DialogHost(resetPinVisible) { finished ->
        AppPinDialog(
            show = resetPinVisible,
            requireCurrent = false,
            onDismiss = { resetPinVisible = false },
            onDismissFinished = finished,
            onVerifyCurrent = { true },
            onSave = { pin ->
                onResetPin(pin).also { if (it) resetPinVisible = false }
            },
        )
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
        modifier = modifier.semantics { if (description != null) contentDescription = description },
        cornerRadius = 18.dp,
        insideMargin = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (label == "⌫") {
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.title3,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
            } else {
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
            }
        }
    }
}
