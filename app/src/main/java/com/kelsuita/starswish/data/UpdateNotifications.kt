package com.kelsuita.starswish.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.kelsuita.starswish.MainActivity
import com.kelsuita.starswish.R

/**
 * The "update available" system notification for the foreground update check. It is opt-in
 * through the existing notification settings page and shares the same Android 13 notification
 * permission and local-only behaviour as the other reminders.
 */
object UpdateNotifications {
    internal const val ChannelId = "app_updates"
    private const val PrefFile = "savings_v1"
    private const val LastNotifiedKey = "update_notified_release_key"
    private const val NotificationId = 4301
    private const val RequestCode = 4301

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ChannelId,
            tr("notify.channel_update"),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = tr("notify.channel_update_desc") }
        manager.createNotificationChannel(channel)
    }

    /**
     * Posts one notification per remote release key. The key is persisted so dismissing the
     * notification and reopening the app does not re-alert for the same build, while a replaced
     * release (new versionCode/commit) alerts again.
     */
    fun showAvailable(context: Context, release: AppUpdates.ReleaseInfo) {
        if (!notificationsAllowed(context)) return
        val key = AppUpdates.releaseKey(release)
        val prefs = context.getSharedPreferences(PrefFile, Context.MODE_PRIVATE)
        if (prefs.getString(LastNotifiedKey, null) == key) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(AppUpdates.EXTRA_OPEN_UPDATE, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            RequestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = tr("notify.update_notification_body")
        val notification = Notification.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("notify.update_notification_title", release.versionName))
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(pending)
            .build()
        manager.notify(NotificationId, notification)
        prefs.edit().putString(LastNotifiedKey, key).apply()
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NotificationId)
    }
}
