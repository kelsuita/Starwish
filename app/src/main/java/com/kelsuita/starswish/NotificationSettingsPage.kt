package com.kelsuita.starswish

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.kelsuita.starswish.data.NotificationSettings
import com.kelsuita.starswish.data.notificationsAllowed
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.ChoiceDropdownPreference
import com.kelsuita.starswish.ui.DropdownChoice
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.Note
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.preference.SwitchPreference

private const val PERMISSION_NONE = 0
private const val PERMISSION_GOALS = 1
private const val PERMISSION_MONTHLY = 2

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
    var pending by remember { mutableIntStateOf(PERMISSION_NONE) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = pending
        pending = PERMISSION_NONE
        if (!granted) {
            if (target != PERMISSION_NONE) onNotice(tr("notify.permission_denied"))
            return@rememberLauncherForActivityResult
        }
        when (target) {
            PERMISSION_GOALS -> onSettingsChange(settings.copy(goalMilestones = true))
            PERMISSION_MONTHLY -> onSettingsChange(settings.copy(monthlyReminder = true))
        }
    }

    fun commit(next: NotificationSettings, enabling: Boolean, permissionTarget: Int) {
        if (enabling && !notificationsAllowed(context)) {
            pending = permissionTarget
            // minSdk 26: the runtime permission only exists from Android 13, and there is
            // nothing to grant below it.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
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
                summary = tr("notify.goal_summary"),
                checked = settings.goalMilestones,
                onCheckedChange = { checked ->
                    commit(settings.copy(goalMilestones = checked), checked, PERMISSION_GOALS)
                },
            )
            SwitchPreference(
                title = tr("notify.monthly_title"),
                summary = tr("notify.monthly_summary"),
                checked = settings.monthlyReminder,
                onCheckedChange = { checked ->
                    commit(settings.copy(monthlyReminder = checked), checked, PERMISSION_MONTHLY)
                },
            )
            // The day stays visible but disabled while the reminder is off, so the control never
            // disappears from under the switch that owns it.
            ChoiceDropdownPreference(
                title = tr("notify.monthly_day"),
                choices = (1..31).map { day -> DropdownChoice(tr("notify.monthly_day_summary", day)) },
                selectedIndex = settings.monthlyDay - 1,
                onSelectedIndexChange = { index ->
                    onSettingsChange(settings.copy(monthlyDay = index + 1))
                },
                backdrop = backdrop,
                enabled = settings.monthlyReminder,
            )
        }
    }
    Note(tr("notify.local_only"))
}