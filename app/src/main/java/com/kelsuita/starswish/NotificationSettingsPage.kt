package com.kelsuita.starswish

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.NotificationSettings
import com.kelsuita.starswish.data.notificationsAllowed
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PERMISSION_GOALS = 1
private const val PERMISSION_MONTHLY = 2
private const val PERMISSION_UPDATES = 3

/**
 * Optional reminders, kept off until the user asks for one. Turning a switch on without the
 * Android 13 notification permission requests it first; a denied request leaves the switch off
 * and reports why, instead of saving a setting that can never fire.
 */
@Composable
internal fun ColumnScope.NotificationSettingsPage(
    settings: NotificationSettings,
    onSettingsChange: (NotificationSettings) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val backdrop = LocalModalBackdrop.current
    // One system permission dialog covers every switch: queue the targets while a request is
    // in flight instead of overwriting a single slot, and keep the queue across rotation.
    val pendingTargets = rememberSaveable { mutableStateListOf<Int>() }
    var asking by rememberSaveable { mutableStateOf(false) }
    var daySheetVisible by rememberSaveable { mutableStateOf(false) }
    var dayDraft by rememberSaveable { mutableIntStateOf(settings.monthlyDay.coerceIn(1, 31)) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        asking = false
        val targets = pendingTargets.toList()
        pendingTargets.clear()
        if (!granted) {
            if (targets.isNotEmpty()) onNotice(tr("notify.permission_denied"))
            return@rememberLauncherForActivityResult
        }
        var next = settings
        if (PERMISSION_GOALS in targets) next = next.copy(goalMilestones = true)
        if (PERMISSION_MONTHLY in targets) next = next.copy(monthlyReminder = true)
        if (PERMISSION_UPDATES in targets) next = next.copy(updateNotifications = true)
        if (next != settings) onSettingsChange(next)
    }

    fun commit(next: NotificationSettings, enabling: Boolean, permissionTarget: Int) {
        if (enabling && !notificationsAllowed(context)) {
            if (permissionTarget !in pendingTargets) pendingTargets += permissionTarget
            // minSdk 26: the runtime permission only exists from Android 13, and there is
            // nothing to grant below it.
            if (!asking && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                asking = true
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            return
        }
        onSettingsChange(next)
    }

    CardSection(title = tr("settings.notifications")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("notify.goal_title"),
                modifier = Modifier.preferenceFlashTarget(tr("notify.goal_title")),
                summary = tr("notify.goal_summary"),
                checked = settings.goalMilestones,
                onCheckedChange = { checked ->
                    commit(settings.copy(goalMilestones = checked), checked, PERMISSION_GOALS)
                },
            )
            SwitchPreference(
                title = tr("notify.monthly_title"),
                modifier = Modifier.preferenceFlashTarget(tr("notify.monthly_title")),
                summary = tr("notify.monthly_summary"),
                checked = settings.monthlyReminder,
                onCheckedChange = { checked ->
                    commit(settings.copy(monthlyReminder = checked), checked, PERMISSION_MONTHLY)
                },
            )
            // Keep the day row visible while the monthly reminder is off so it never vanishes under
            // the switch that owns it; open a wheel NumberPicker in a glass sheet on tap.
            ArrowPreference(
                title = tr("notify.monthly_day"),
                modifier = Modifier.preferenceFlashTarget(tr("notify.monthly_day")),
                enabled = settings.monthlyReminder,
                holdDownState = daySheetVisible,
                endActions = {
                    Text(
                        text = tr("notify.monthly_day_summary", settings.monthlyDay),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = if (settings.monthlyReminder) MiuixTheme.colorScheme.onSurfaceVariantActions
                        else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                    )
                },
                onClick = {
                    dayDraft = settings.monthlyDay.coerceIn(1, 31)
                    daySheetVisible = true
                },
            )
            SwitchPreference(
                title = tr("notify.update_title"),
                modifier = Modifier.preferenceFlashTarget(tr("notify.update_title")),
                summary = tr("notify.update_summary"),
                checked = settings.updateNotifications,
                onCheckedChange = { checked ->
                    commit(settings.copy(updateNotifications = checked), checked, PERMISSION_UPDATES)
                },
            )
        }
    }
    Text(
        text = tr("notify.local_only"),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )

    GlassBottomSheet(
        backdrop = backdrop,
        show = daySheetVisible,
        enableNestedScroll = false,
        title = tr("notify.monthly_day"),
        startAction = {
            GlassIconButton(onClick = { daySheetVisible = false }) {
                Icon(
                    iconClose,
                    contentDescription = tr("common.cancel"),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        endAction = {
            GlassIconButton(onClick = {
                onSettingsChange(settings.copy(monthlyDay = dayDraft.coerceIn(1, 31)))
                daySheetVisible = false
            }) {
                Icon(
                    iconOk,
                    contentDescription = tr("common.confirm"),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        onDismissRequest = { daySheetVisible = false },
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
                NumberPicker(
                    value = dayDraft,
                    onValueChange = { dayDraft = it },
                    range = 1..31,
                    label = { day -> tr("notify.monthly_day_summary", day) },
                    visibleItemCount = 5,
                    wrapAround = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            }
        }
    }
}
