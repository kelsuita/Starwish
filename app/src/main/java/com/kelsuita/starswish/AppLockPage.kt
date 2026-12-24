package com.kelsuita.starswish

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.kelsuita.starswish.ui.iconHidePassword
import com.kelsuita.starswish.ui.iconShowPassword
import com.kelsuita.starswish.ui.preferenceFlashTarget
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.statusChipBackground
import com.kelsuita.starswish.ui.statusChipContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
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
    onCheckPin: (String) -> Boolean,
    onLockNow: () -> Unit,
    allowScreenshots: Boolean,
    onAllowScreenshotsChange: (Boolean) -> Unit,
    onNotice: (String) -> Unit,
    onOpenBackup: () -> Unit,
) {
    val context = LocalContext.current
    var pinDialog by remember { mutableStateOf(false) }
    // Turning the lock on always asks for a new password, and turning it off removes it.
    var enablePending by remember { mutableStateOf(false) }
    // Fixed while the dialog is open: saving a first password must not grow a current-password
    // field while the panel is still playing its exit animation.
    var pinRequiresCurrent by remember { mutableStateOf(false) }
    if (pinDialog) pinRequiresCurrent = settings.hasPin
    var disableVisible by remember { mutableStateOf(false) }
    var autoLockVisible by remember { mutableStateOf(false) }
    var biometricTimeoutVisible by remember { mutableStateOf(false) }
    var autoUnlockVisible by remember { mutableStateOf(false) }
    val backdrop = LocalModalBackdrop.current
    val latestSettings by rememberUpdatedState(settings)
    var biometricVerifying by remember { mutableStateOf(false) }
    val latestBiometricAvailable by rememberUpdatedState(biometricAvailable)
    val latestBiometricChange by rememberUpdatedState(onBiometricEnabledChange)
    val latestNotice by rememberUpdatedState(onNotice)

    fun requestEnable(enabled: Boolean) {
        if (!enabled) {
            if (latestSettings.hasPin) disableVisible = true
            else onEnabledChange(false, false)
            return
        }
        enablePending = true
        pinDialog = true
    }

    fun requestBiometricEnable(enabled: Boolean) {
        if (!enabled) {
            latestBiometricChange(false)
            return
        }
        if (biometricVerifying) return
        val activity = context.findActivity()
        if (!latestBiometricAvailable || activity == null) {
            latestNotice(tr("app_lock.biometric_verify_failed"))
            return
        }
        biometricVerifying = true
        val started = Biometrics.authenticate(
            activity = activity,
            title = tr("app_lock.biometric_verify_title"),
            negativeText = tr("common.cancel"),
        ) { success ->
            biometricVerifying = false
            if (success) {
                latestBiometricChange(true)
            } else {
                latestNotice(tr("app_lock.biometric_verify_failed"))
            }
        }
        if (!started) {
            biometricVerifying = false
            latestNotice(tr("app_lock.biometric_verify_failed"))
        }
    }

    CardSection(title = tr("app_lock.section_security")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("app_lock.title"),
                modifier = Modifier.preferenceFlashTarget(tr("app_lock.title")),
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
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.lock_now")),
                        summary = tr("app_lock.lock_now_summary"),
                        onClick = onLockNow,
                    )
                    SwitchPreference(
                        title = tr("app_lock.screen_off"),
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.screen_off")),
                        summary = tr("app_lock.screen_off_summary"),
                        checked = settings.lockOnScreenOff,
                        onCheckedChange = onLockOnScreenOffChange,
                    )
                    SwitchPreference(
                        title = tr("app_lock.persist"),
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.persist")),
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
                            modifier = Modifier.preferenceFlashTarget(tr("app_lock.lock_after_reboot")),
                            summary = tr("app_lock.lock_after_reboot_summary"),
                            checked = settings.lockAfterReboot,
                            onCheckedChange = onLockAfterRebootChange,
                        )
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = settings.enabled,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardSection(title = tr("app_lock.section_auto")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    ArrowPreference(
                        title = autoLockLabel(settings.autoLockSeconds),
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.section_auto")),
                        summary = tr("app_lock.auto_summary"),
                        onClick = { autoLockVisible = true },
                    )
                }
            }

            CardSection(title = tr("app_lock.section_biometric")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    SwitchPreference(
                        title = tr("app_lock.biometric"),
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.biometric")),
                        summary = if (biometricAvailable || settings.biometricEnabled) {
                            tr("app_lock.biometric_summary")
                        } else {
                            tr("app_lock.biometric_unavailable")
                        },
                        checked = settings.biometricEnabled,
                        enabled = (biometricAvailable || settings.biometricEnabled) && !biometricVerifying,
                        onCheckedChange = ::requestBiometricEnable,
                    )
                    AnimatedVisibility(
                        visible = settings.biometricEnabled,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        Column {
                            SwitchPreference(
                                title = tr("app_lock.biometric_confirm"),
                                modifier = Modifier.preferenceFlashTarget(tr("app_lock.biometric_confirm")),
                                summary = tr("app_lock.biometric_confirm_summary"),
                                checked = settings.biometricRequireConfirmation,
                                onCheckedChange = onBiometricRequireConfirmationChange,
                            )
                            ArrowPreference(
                                title = tr("app_lock.auto_biometric"),
                                modifier = Modifier.preferenceFlashTarget(tr("app_lock.auto_biometric")),
                                summary = if (settings.autoUnlockBiometric) tr("app_lock.auto_biometric_biometric")
                                else tr("app_lock.auto_biometric_none"),
                                onClick = { autoUnlockVisible = true },
                            )
                            ArrowPreference(
                                title = tr("app_lock.biometric_timeout"),
                                modifier = Modifier.preferenceFlashTarget(tr("app_lock.biometric_timeout")),
                                summary = biometricTimeoutLabel(settings.biometricTimeoutSeconds),
                                onClick = { biometricTimeoutVisible = true },
                            )
                        }
                    }
                }
            }

            CardSection(title = tr("app_lock.section_password")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    ArrowPreference(
                        title = tr("app_lock.password_change"),
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.password_change")),
                        summary = tr("app_lock.password_set_summary"),
                        onClick = {
                            enablePending = false
                            pinDialog = true
                        },
                    )
                    ArrowPreference(
                        title = tr("app_lock.forgot_password_title"),
                        modifier = Modifier.preferenceFlashTarget(tr("app_lock.forgot_password_title")),
                        summary = tr("app_lock.forgot_password_summary"),
                        onClick = onOpenBackup,
                    )
                }
            }
        }
    }

    CardSection(title = tr("app_lock.section_privacy")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("app_lock.allow_screenshots"),
                modifier = Modifier.preferenceFlashTarget(tr("app_lock.allow_screenshots")),
                summary = tr("app_lock.allow_screenshots_summary"),
                checked = allowScreenshots,
                onCheckedChange = onAllowScreenshotsChange,
            )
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

    DialogHost(disableVisible) { finished ->
        AppLockConfirmDialog(
            show = disableVisible,
            title = tr("app_lock.disable_confirm_title"),
            message = tr("app_lock.disable_password_confirm_message"),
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
private fun PasswordVisibilityButton(
    visible: Boolean,
    enabled: Boolean = true,
    onToggle: () -> Unit,
) {
    IconButton(
        onClick = onToggle,
        enabled = enabled,
        modifier = Modifier.padding(end = 6.dp),
    ) {
        Icon(
            imageVector = if (visible) iconHidePassword else iconShowPassword,
            contentDescription = tr(if (visible) "app_lock.password_hide" else "app_lock.password_show"),
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

/**
 * Keyguard-style password dialog: supports letters, digits and symbols, reveals on request, and
 * asks for the current password (or legacy PIN) when changing an active lock.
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
    var currentVisible by remember { mutableStateOf(false) }
    var firstVisible by remember { mutableStateOf(false) }
    var secondVisible by remember { mutableStateOf(false) }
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
        currentVisible = false
        firstVisible = false
        secondVisible = false
        error = ""
        checking = false
        // Wait a frame for the dialog popup window to attach before requesting focus.
        withFrameNanos { }
        if (requireCurrent) currentFocus.requestFocus() else firstFocus.requestFocus()
    }

    fun submit() {
        if (checking) return
        val password = AppLock.normalizePassword(first.text.toString())
        error = when {
            password == null -> tr("app_lock.password_too_short", AppLock.MIN_PASSWORD_LENGTH)
            second.text.toString() != password -> tr("app_lock.password_mismatch")
            else -> ""
        }
        if (error.isNotEmpty() || password == null) return
        // Verification and PBKDF2 hashing are deliberately slow; keep both off the main thread.
        checking = true
        activeJob = scope.launch {
            try {
                if (requireCurrent) {
                    val ok = withContext(Dispatchers.Default) { onVerifyCurrent(current.text.toString()) }
                    if (!show) return@launch
                    if (!ok) {
                        error = tr("app_lock.password_current_wrong")
                        return@launch
                    }
                }
                val saved = onSave(password)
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
        title = tr("app_lock.password_title"),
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
                inputTransformation = passwordInputTransformation { error = "" },
                label = tr("app_lock.password_current"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                ),
                onKeyboardAction = { firstFocus.requestFocus() },
                outputTransformation = if (currentVisible) null else PinMask,
                trailingIcon = {
                    PasswordVisibilityButton(visible = currentVisible) { currentVisible = !currentVisible }
                },
                colors = dialogFieldColors(error.isNotEmpty()),
            )
        }
        GlassTextField(
            state = first,
            modifier = Modifier.focusRequester(firstFocus),
            inputTransformation = passwordInputTransformation { error = "" },
            label = tr("app_lock.password_new"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next,
            ),
            onKeyboardAction = { secondFocus.requestFocus() },
            outputTransformation = if (firstVisible) null else PinMask,
            trailingIcon = {
                PasswordVisibilityButton(visible = firstVisible) { firstVisible = !firstVisible }
            },
            colors = dialogFieldColors(error.isNotEmpty()),
        )
        GlassTextField(
            state = second,
            modifier = Modifier.focusRequester(secondFocus),
            inputTransformation = passwordInputTransformation { error = "" },
            label = tr("app_lock.password_confirm"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = { submit() },
            outputTransformation = if (secondVisible) null else PinMask,
            trailingIcon = {
                PasswordVisibilityButton(visible = secondVisible) { secondVisible = !secondVisible }
            },
            colors = dialogFieldColors(error.isNotEmpty()),
        )
        FieldError(error)
        Note(tr("app_lock.password_hint"))
    }
}

/** Caps password length without stripping whitespace or non-digit characters. */
private fun passwordInputTransformation(onChanged: () -> Unit): InputTransformation =
    InputTransformation {
        if (length > AppLock.MAX_PASSWORD_LENGTH) revertAllChanges()
    }.thenInput(onChanged)

/** `then` on an InputTransformation without importing the compose helper at every call site. */
private fun InputTransformation.thenInput(block: () -> Unit): InputTransformation = then { block() }

/**
 * Confirms turning off the lock (which also removes the stored password), requiring the active
 * password so an unlocked phone cannot be used to strip protection quietly.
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
    var visible by remember { mutableStateOf(false) }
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
        // Start every open empty: a cancelled attempt must not carry its text into the next one.
        pin.setTextAndPlaceCursorAtEnd("")
        visible = false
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
        if (AppLock.normalizePassword(value) == null) {
            error = tr("app_lock.password_too_short", AppLock.MIN_PASSWORD_LENGTH)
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
                    error = tr("app_lock.password_current_wrong")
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
                inputTransformation = passwordInputTransformation { error = "" },
                label = tr("app_lock.password_current"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = { confirm() },
                outputTransformation = if (visible) null else PinMask,
                trailingIcon = {
                    PasswordVisibilityButton(visible = visible) { visible = !visible }
                },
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
 * Password is the only credential; biometrics is an optional shortcut with its own timeout.
 */
@Composable
internal fun AppLockGate(
    settings: AppLockSettings,
    onVerifyPin: (String) -> Boolean,
    pinRetryAfterMillis: () -> Long,
    pinFailedAttempts: () -> Int,
    biometricAllowed: () -> Boolean,
    onUnlocked: (usedBiometric: Boolean) -> Unit,
    onExit: () -> Unit,
    /** False while the gate is fading out after a successful unlock. */
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val passwordState = remember { TextFieldState("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf("") }
    var shakeTick by remember { mutableStateOf(0) }
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val passwordFocus = remember { FocusRequester() }
    var retryAfter by remember { mutableStateOf(pinRetryAfterMillis()) }
    var failedAttempts by remember { mutableStateOf(pinFailedAttempts()) }
    var biometricBusy by remember { mutableStateOf(false) }
    var biometricReady by remember { mutableStateOf(false) }
    var biometricMessage by remember { mutableStateOf("") }
    val interactiveNow by rememberUpdatedState(interactive)
    val unlockNow by rememberUpdatedState(onUnlocked)

    fun startBiometric() {
        if (!interactiveNow || biometricBusy) return
        biometricMessage = ""
        if (!biometricAllowed()) {
            biometricMessage = tr("app_lock.biometric_password_required")
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            biometricMessage = tr("app_lock.biometric_password_failed")
            return
        }
        biometricBusy = true
        val started = Biometrics.authenticate(
            activity = activity,
            title = tr("app_lock.biometric_prompt_title"),
            negativeText = tr("app_lock.use_password"),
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
            biometricMessage = tr("app_lock.biometric_password_failed")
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

    LaunchedEffect(interactive) {
        if (!interactive) {
            verifying = false
            return@LaunchedEffect
        }
        // Only focus the password field automatically when biometrics isn't prompting over it.
        if (retryAfter <= 0L && !(settings.biometricEnabled && settings.autoUnlockBiometric && biometricAllowed())) {
            withFrameNanos { }
            if (interactiveNow) passwordFocus.requestFocus()
        }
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
    val lockBackState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = lockBackState,
        isBackEnabled = interactive,
        onBackCompleted = onExit,
    )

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

    fun submitPassword() {
        if (!interactiveNow || verifying || retryAfter > 0L) return
        val candidate = passwordState.text.toString()
        if (candidate.isEmpty()) return
        verifying = true
        unlockError = ""
        scope.launch {
            try {
                val ok = withContext(Dispatchers.Default) { onVerifyPin(candidate) }
                if (!interactiveNow) return@launch
                if (ok) {
                    passwordState.setTextAndPlaceCursorAtEnd("")
                    passwordVisible = false
                    unlockError = ""
                    unlockNow(false)
                } else {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    shakeTick++
                    passwordState.setTextAndPlaceCursorAtEnd("")
                    retryAfter = pinRetryAfterMillis()
                    failedAttempts = pinFailedAttempts()
                    unlockError = if (retryAfter > 0L) "" else tr("app_lock.password_wrong")
                }
            } finally {
                verifying = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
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
                        text = tr("app_lock.password_locked_summary"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassTextField(
                        state = passwordState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(x = shake.value.dp)
                            .focusRequester(passwordFocus),
                        enabled = interactive && !verifying && retryAfter <= 0L,
                        inputTransformation = passwordInputTransformation { unlockError = "" },
                        label = tr("app_lock.password_label"),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        onKeyboardAction = { submitPassword() },
                        outputTransformation = if (passwordVisible) null else PinMask,
                        trailingIcon = {
                            PasswordVisibilityButton(
                                visible = passwordVisible,
                                enabled = interactive && !verifying,
                            ) { passwordVisible = !passwordVisible }
                        },
                        colors = dialogFieldColors(unlockError.isNotEmpty() || retryAfter > 0L),
                    )
                    if (unlockError.isNotEmpty() && retryAfter <= 0L) {
                        Text(
                            text = unlockError,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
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

                    Button(
                        onClick = ::submitPassword,
                        enabled = interactive && !verifying && retryAfter <= 0L && passwordState.text.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = primaryButtonColors(),
                    ) {
                        Text(tr("app_lock.unlock_device"), style = MiuixTheme.textStyles.button)
                    }

                    if (biometricReady) {
                        Button(
                            onClick = { if (interactive) onUnlocked(true) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = primaryButtonColors(),
                        ) {
                            Text(tr("app_lock.biometric_confirm_button"), style = MiuixTheme.textStyles.button)
                        }
                    } else if (settings.biometricEnabled) {
                        val allowed = biometricAllowed()
                        if (!allowed) {
                            Text(
                                text = tr("app_lock.biometric_password_required"),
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
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
