package com.kelsuita.starswish.ui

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
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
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
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.BankCards
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Settings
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

/**
 * The sort page: its list state, the write queue that coalesces drag results, and the draggable
 * row. The drag maths is expressed against the page ScrollState rather than a LazyListState.
 */

/**
 * Coalesces reorder writes so a sorting session persists the final order once instead of on every
 * drop. Leaving the page flushes the pending write, so a drop is never lost to cancellation.
 */
class SortWriteQueue(private val scope: CoroutineScope, private val delayMillis: Long = 400L) {
    var revision = 0
    private var job: Job? = null
    private var pending: (suspend () -> Unit)? = null

    fun submit(write: suspend () -> Unit) {
        pending = write
        job?.cancel()
        job = scope.launch {
            delay(delayMillis)
            // Clear the handle instead of cancelling: this coroutine has to run the write itself.
            job = null
            val work = pending
            pending = null
            work?.invoke()
        }
    }

    /** Runs the pending write immediately on page exit. */
    fun flush() {
        take()?.let { work -> scope.launch { work() } }
    }

    /** Invalidates a delayed write when a newer explicit operation takes ownership. */
    fun cancel() {
        pending = null
        job?.cancel()
        job = null
    }

    private fun take(): (suspend () -> Unit)? {
        val work = pending ?: return null
        pending = null
        job?.cancel()
        job = null
        return work
    }
}

data class SortSnapshot(val order: List<String>, val settings: SortSettings)

class SortPageState(ids: List<String>, initialSettings: SortSettings) {
    val order = mutableStateOf(ids)
    val settings = mutableStateOf(initialSettings)
    val drag = SortDragState()

    fun snapshot() = SortSnapshot(
        if (drag.settling) drag.move(order.value) ?: order.value else order.value,
        settings.value,
    )

    fun finishDrag() {
        if (drag.settling) drag.finish(order) else drag.clear()
    }
}

/**
 * Shared by every card in one sortable page. The backing list is not reordered while a drag is
 * in progress; only these values change, and one final move is committed after the drop.
 */
class SortDragState {
    var draggedId by mutableStateOf<String?>(null)
    var startIndex by mutableIntStateOf(-1)
    var targetIndex by mutableIntStateOf(-1)
    var startY by mutableFloatStateOf(0f)
    var pointerY by mutableFloatStateOf(0f)
    var scrollY by mutableFloatStateOf(0f)
    var stride by mutableFloatStateOf(0f)
    var settling by mutableStateOf(false)
        private set
    var settleFraction by mutableFloatStateOf(0f)

    val active: Boolean get() = draggedId != null
    val distance: Float get() = pointerY - startY + scrollY

    fun begin(id: String, index: Int, y: Float, stride: Float) {
        draggedId = id
        startIndex = index
        targetIndex = index
        startY = y
        pointerY = y
        scrollY = 0f
        this.stride = stride
        settling = false
    }

    // A small hysteresis band around each midpoint stops a finger resting on a threshold from
    // swapping the same two slots back and forth.
    fun updateTarget(lastIndex: Int) {
        if (!active || stride <= 0f || lastIndex < 0) return
        val slot = startIndex + distance / stride
        val wanted = kotlin.math.round(slot).toInt().coerceIn(0, lastIndex)
        if (wanted == targetIndex) return
        val crossed = if (wanted > targetIndex) slot >= targetIndex + .58f
            else slot <= targetIndex - .58f
        if (crossed) targetIndex = wanted
    }

    fun end() { if (active) settling = true }

    fun clear() {
        draggedId = null
        startIndex = -1
        targetIndex = -1
        startY = 0f
        pointerY = 0f
        scrollY = 0f
        settling = false
        settleFraction = 0f
    }

    fun move(list: List<String>): List<String>? {
        if (list.getOrNull(startIndex) != draggedId || targetIndex !in list.indices || startIndex == targetIndex) return null
        return list.toMutableList().apply { add(targetIndex, removeAt(startIndex)) }
    }

    fun finish(order: MutableState<List<String>>) {
        move(order.value)?.let { order.value = it }
        clear()
    }
}

@Composable fun SortCard(
    title: String, amount: String, id: String, order: MutableState<List<String>>, scrollState: ScrollState,
    viewportTop: Float, viewportHeight: Float, drag: SortDragState,
    onPersist: (List<String>) -> Unit,
) {
    val color = MiuixTheme.colorScheme.onSurfaceVariantActions
    val density = androidx.compose.ui.platform.LocalDensity.current
    val cornerRadius = CardDefaults.CornerRadius
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val squircleEnabled = isSquircleEnabled()
    val cardShape = remember(cornerRadiusPx, squircleEnabled) {
        GenericShape { size, _ ->
            addSquircleRect(size.width, size.height, cornerRadiusPx, squircleEnabled = squircleEnabled)
        }
    }
    val haptics = LocalHapticFeedback.current
    var rowHeight by remember { mutableFloatStateOf(64f) }
    var handleCoordinates by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val index = order.value.indexOf(id)
    val lastIndex = order.value.lastIndex
    val stride = rowHeight + with(density) { 12.dp.toPx() }
    val isDragged = drag.draggedId == id
    val dragActive = isDragged && drag.active
    val currentOnPersist by rememberUpdatedState(onPersist)
    // Committing a drop replaces the order state instance. pointerInput keeps its original
    // coroutine, so read the latest instance instead of the one captured at first composition.
    val currentOrder by rememberUpdatedState(order)

    // Picking a card up gets the heavier tick; every slot it crosses gets a light one.
    LaunchedEffect(dragActive, drag.targetIndex) {
        if (!dragActive) return@LaunchedEffect
        haptics.performHapticFeedback(
            if (drag.targetIndex == drag.startIndex) HapticFeedbackType.LongPress
            else HapticFeedbackType.TextHandleMove
        )
    }

    // Other cards slide one slot while the list itself keeps its current order.
    val shiftTarget = when {
        !drag.active || dragActive -> 0f
        index > drag.startIndex && index <= drag.targetIndex -> -stride
        index >= drag.targetIndex && index < drag.startIndex -> stride
        else -> 0f
    }
    val animatedShift by animateFloatAsState(shiftTarget,
        animationSpec = if (drag.active) tween(140) else snap(), label = "sortShift")

    LaunchedEffect(dragActive, drag.settling) {
        if (dragActive && drag.settling) {
            animate(0f, 1f, animationSpec = tween(170)) { fraction, _ ->
                drag.settleFraction = fraction
            }
            // Rebase all cards onto the new layout together, on actual animation completion.
            if (drag.draggedId == id && drag.settling) drag.finish(currentOrder)
        }
    }
    val lift by animateFloatAsState(if (dragActive && !drag.settling) 1f else 0f,
        animationSpec = tween(160), label = "sortLift")

    val reorder: (Int) -> Boolean = { step ->
        val list = currentOrder.value
        val from = list.indexOf(id)
        val to = from + step
        if (drag.active || from !in list.indices || to !in list.indices) false else {
            val next = list.toMutableList().apply { add(to, removeAt(from)) }
            currentOrder.value = next
            currentOnPersist(next)
            true
        }
    }
    val reorderTo: (Int) -> Boolean = { target ->
        val list = currentOrder.value
        val from = list.indexOf(id)
        if (drag.active || from !in list.indices) false else {
            val to = target.coerceIn(0, list.lastIndex)
            if (to == from) false else {
                val next = list.toMutableList().apply { add(to, removeAt(from)) }
                currentOrder.value = next
                currentOnPersist(next)
                true
            }
        }
    }
    val edge = with(density) { 64.dp.toPx() }
    val direction = if (dragActive && !drag.settling && viewportHeight > 0f) when {
        drag.pointerY < viewportTop + edge -> -1
        drag.pointerY > viewportTop + viewportHeight - edge -> 1
        else -> 0
    } else 0
    // The deeper the finger sits inside the edge band, the faster the list scrolls: dragging a
    // long list a screen or two would otherwise feel stuck at one speed.
    LaunchedEffect(direction, scrollState) {
        while (direction != 0 && drag.draggedId == id && !drag.settling) {
            val depth = if (direction < 0)
                ((viewportTop + edge - drag.pointerY) / edge).coerceIn(0f, 1f)
            else
                ((drag.pointerY - (viewportTop + viewportHeight - edge)) / edge).coerceIn(0f, 1f)
            val step = with(density) { (10f + 18f * depth).dp.toPx() }
            val scrolled = scrollState.scrollBy(direction * step)
            if (scrolled == 0f) break
            drag.scrollY += scrolled
            drag.updateTarget(currentOrder.value.lastIndex)
            delay(16)
        }
    }

    Card(Modifier.fillMaxWidth().zIndex(when {
        dragActive -> 2f
        shiftTarget != 0f -> 1f
        else -> 0f
    })
        .onSizeChanged { rowHeight = it.height.toFloat() }
        .graphicsLayer {
            translationY = when {
                drag.draggedId == id -> {
                    val dragStride = drag.stride
                    val from = drag.distance.coerceIn(
                        -drag.startIndex * dragStride, (lastIndex - drag.startIndex) * dragStride,
                    )
                    val to = (drag.targetIndex - drag.startIndex) * dragStride
                    from + (to - from) * drag.settleFraction
                }
                drag.active -> animatedShift
                else -> 0f
            }
            scaleX = 1f + .015f * lift
            scaleY = 1f + .015f * lift
            shape = cardShape
            shadowElevation = with(density) { 8.dp.toPx() } * lift
        }, cornerRadius = cornerRadius) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body1)
            Spacer(Modifier.width(8.dp))
            Text("¥ $amount", modifier = Modifier.widthIn(max = 132.dp), style = MiuixTheme.textStyles.footnote1, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Box(Modifier.size(48.dp).onGloballyPositioned { handleCoordinates = it }
                .semantics {
                    contentDescription = tr("sort.drag_handle", title)
                    stateDescription = tr("sort.position_of", index.coerceAtLeast(0) + 1, order.value.size)
                    customActions = listOf(
                        CustomAccessibilityAction(tr("common.move_up")) { reorder(-1) },
                        CustomAccessibilityAction(tr("common.move_down")) { reorder(1) },
                        CustomAccessibilityAction(tr("sort.move_top")) { reorderTo(0) },
                        CustomAccessibilityAction(tr("sort.move_bottom")) { reorderTo(order.value.lastIndex) },
                    )
                }
                .pointerInput(id) {
                    detectDragGestures(
                        onDragStart = { local ->
                            if (drag.settling) drag.finish(currentOrder)
                            val from = currentOrder.value.indexOf(id)
                            if (from >= 0) {
                                val start = handleCoordinates?.takeIf { it.isAttached }
                                    ?.localToWindow(local)?.y ?: 0f
                                drag.begin(id, from, start, rowHeight + with(density) { 12.dp.toPx() })
                            }
                        },
                        onDragEnd = {
                            if (drag.draggedId == id) {
                                drag.move(currentOrder.value)?.let { currentOnPersist(it) }
                                drag.end()
                            }
                        },
                        onDragCancel = {
                            if (drag.draggedId == id) drag.clear()
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        // The handle sits inside the translated card, so read the real pointer
                        // position in window coordinates instead of accumulating moved layout.
                        val windowY = handleCoordinates?.takeIf { it.isAttached }
                            ?.localToWindow(change.position)?.y ?: (drag.pointerY + dragAmount.y)
                        drag.pointerY = windowY
                        drag.updateTarget(currentOrder.value.lastIndex)
                    }
                }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(22.dp)) {
                    val stroke = 1.8.dp.toPx()
                    listOf(.28f, .5f, .72f).forEach { fraction ->
                        val y = size.height * fraction
                        drawLine(color, Offset(size.width * .17f, y), Offset(size.width * .83f, y), stroke,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
        }
    }
}
