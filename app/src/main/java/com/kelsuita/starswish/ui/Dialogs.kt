package com.kelsuita.starswish.ui

import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import top.yukonga.miuix.kmp.glass.GlassTextField
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.os.Bundle
import android.provider.Settings
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import com.kelsuita.starswish.data.*
import com.kelsuita.starswish.ui.LocalStockPalette
import com.kelsuita.starswish.ui.isDarkScheme
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.primaryTextButtonColors
import com.kelsuita.starswish.data.fetchHitokoto
import com.kelsuita.starswish.sync.XiaoxingAccessibilityService
import com.kelsuita.starswish.sync.WebDavClient
import com.kelsuita.starswish.sync.WebDavSettings
import com.kelsuita.starswish.sync.SnapshotBalanceReader
import com.kelsuita.starswish.sync.WebDavAccountSelection
import com.kelsuita.starswish.sync.WebDavBalanceChange
import com.kelsuita.starswish.sync.WebDavImportPlan
import com.kelsuita.starswish.sync.WebDavPickerAccount
import com.kelsuita.starswish.sync.XiaoxingBackupDecryptor
import com.kelsuita.starswish.sync.SyncError
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Collator
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

/** The dialog chrome every confirmation reuses, plus the little vector symbols it draws. */

/**
 * Keeps a dialog composed until Miuix reports that its hide animation finished, so the exit
 * animation is not cut off by removing the composable. Draft state is keyed by the edited id,
 * so it is dropped together with the host and a later reopen starts from saved values.
 */
@Composable fun DialogHost(show: Boolean, content: @Composable (onDismissFinished: () -> Unit) -> Unit) {
    var mounted by remember { mutableStateOf(show) }
    LaunchedEffect(show) { if (show) mounted = true }
    if (mounted) content { mounted = false }
}

internal val LocalModalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
internal fun DialogAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
) {
    GlassDialogButton(onClick = onClick, modifier = modifier, enabled = enabled, role = role) {
        Text(text, style = MiuixTheme.textStyles.button)
    }
}

/**
 * A dialog action that is its own progress bar: the primary fill advances over the tonal track from
 * the left, and the percentage is drawn twice so each half keeps its own contrast.
 *
 * It reuses [GlassDialogButton] for the shape, size and press layer, with transparent colours so the
 * track and fill drawn inside show through. It takes no input.
 */
@Composable
internal fun DialogProgressAction(progress: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(250), label = "dialog-progress")
    val track = GlassDialogButtonDefaults.buttonColors(GlassDialogButtonRole.Normal)
    val primary = GlassDialogButtonDefaults.buttonColors(GlassDialogButtonRole.Primary)
    val label = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%"
    GlassDialogButton(
        onClick = {},
        modifier = modifier,
        enabled = false,
        colors = ButtonColors(Color.Transparent, Color.Transparent, track.contentColor, track.contentColor),
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .heightIn(min = GlassDialogButtonDefaults.MinHeight)
                .background(track.color)
                .drawBehind { drawRect(primary.color, size = Size(size.width * animated, size.height)) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.matchParentSize().drawWithContent {
                    clipRect(left = size.width * animated) { this@drawWithContent.drawContent() }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MiuixTheme.textStyles.button, color = track.contentColor)
            }
            Box(
                Modifier.matchParentSize().drawWithContent {
                    clipRect(right = size.width * animated) { this@drawWithContent.drawContent() }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MiuixTheme.textStyles.button, color = primary.contentColor)
            }
        }
    }
}

/**
 * The memo editor shared by the account and wish detail pages. [DialogHost] keeps it composed until
 * Miuix finishes hiding it, so dismissing by tapping the scrim fades out instead of snapping away.
 */
@Composable
fun NoteDialog(
    show: Boolean,
    title: String,
    placeholder: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    DialogHost(show) { finished ->
        val state = remember { TextFieldState(initial) }
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            // The dialog is a popup window; wait a frame for it to attach before requesting
            // focus so the memo field's IME comes up on its own.
            withFrameNanos { }
            focusRequester.requestFocus()
        }
        AppDialog(
            show = show,
            title = title,
            onDismiss = onDismiss,
            onDismissFinished = finished,
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogAction(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                    DialogAction(
                        text = tr("common.save"),
                        onClick = { onSave(state.text.toString().trim()) },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    )
                }
            },
        ) {
            GlassTextField(
                state = state,
                modifier = Modifier.focusRequester(focusRequester),
                inputTransformation = InputTransformation.maxLengthTrim(500),
                label = placeholder,
                lineLimits = TextFieldLineLimits.MultiLine(),
            )
        }
    }
}

@Composable fun AppDialog(
    show: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    summary: String? = null,
    contentSpacing: Dp = 16.dp,
    actionSpacing: Dp = 16.dp,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = LocalModalBackdrop.current
    GlassDialog(
        backdrop = backdrop,
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        // Miuix composes dialog content inside its root popup host, which sits outside this app's
        // backdrop provider, so nested glass popups (e.g. the currency menu) would otherwise get a
        // null backdrop and fall back to an opaque fill.
        CompositionLocalProvider(LocalModalBackdrop provides backdrop) {
            // Miuix bounds the panel to the window and applies the IME inset; the content only
            // has to use that remaining height instead of a fixed cap, so landscape and small
            // windows shrink the scroll area rather than pushing the actions off-screen.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (actions == null) {
                    Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(contentSpacing)) {
                        content()
                    }
                } else {
                    // Keep the action row outside the scroll area so it stays reachable while the
                    // fields scroll; the form gap and the pre-action gap follow the Miuix rules.
                    Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)) {
                        Column(Modifier.fillMaxWidth().weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(contentSpacing)) {
                            content()
                        }
                        Spacer(Modifier.height(actionSpacing))
                        actions()
                    }
                }
            }
        }
    }
}

@Composable fun Symbol(kind: String, color: Color, modifier: Modifier) {
    val icon = when (kind) {
        "star" -> iconFavorites
        "stats" -> iconStats
        "bank" -> iconBankCards
        "link" -> iconLink
        "update" -> iconSystemUpdate
        else -> iconMore
    }
    Icon(icon, contentDescription = null, modifier = modifier, tint = color)
}
