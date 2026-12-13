package com.kelsuita.starswish.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.IBinder
import com.kelsuita.starswish.MainActivity
import com.kelsuita.starswish.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Downloads the release APK in the foreground, so hiding the dialog, switching apps or locking the
 * screen cannot interrupt it. Progress lives in the ongoing notification; the finished one stays
 * until the user taps it to install.
 */
class UpdateDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    // True only while the transfer itself runs; a start arriving after completion but before
    // onDestroy must begin a fresh download instead of being swallowed.
    private var downloading = false
    private var generation = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ActionCancel) {
            AppUpdates.cancelDownload(this)
            cancelNotification(ProgressId)
            return START_NOT_STICKY
        }
        if (downloading) return START_NOT_STICKY
        val release = AppUpdates.downloadingRelease
        if (release == null) {
            // startDownload already published Running; do not leave it stuck there.
            AppUpdates.finishDownload(false)
            stopSelf()
            return START_NOT_STICKY
        }
        downloading = true
        val run = ++generation
        createChannel()
        startForeground(ProgressId, progressNotification(release, 0f))
        scope.launch {
            var success = false
            try {
                AppUpdates.downloadApk(applicationContext, release) { value ->
                    AppUpdates.publishProgress(value)
                    notify(ProgressId, progressNotification(release, value))
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                success = false
            }
            // 取消 stops the service first, which cancels this scope; a cancelled run must not
            // replace the cleared state with a failure the dialog would then reappear for.
            downloading = false
            if (isActive && run == generation) {
                AppUpdates.finishDownload(success)
                stopForeground(STOP_FOREGROUND_DETACH)
                cancelNotification(ProgressId)
                notify(
                    ResultId,
                    if (success) doneNotification(release) else failedNotification(),
                )
            }
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ChannelId,
            tr("about.update_channel"),
            // The progress bar is the content; a sound every percent would be hostile.
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        manager.createNotificationChannel(channel)
    }

    private fun progressNotification(release: AppUpdates.ReleaseInfo, progress: Float): Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        return Notification.Builder(this, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("about.update_downloading", release.versionName))
            .setContentText(tr("theme.font_download_progress", percent))
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(activityIntent(AppUpdates.EXTRA_OPEN_UPDATE, 11))
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notification_star),
                    tr("common.cancel"),
                    cancelIntent(),
                ).build(),
            )
            .build()
    }

    private fun doneNotification(release: AppUpdates.ReleaseInfo): Notification =
        Notification.Builder(this, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("about.update_download_done", release.versionName))
            .setContentText(tr("about.update_tap_install"))
            .setAutoCancel(true)
            .setContentIntent(activityIntent(AppUpdates.EXTRA_INSTALL_UPDATE, 12))
            .build()

    private fun failedNotification(): Notification =
        Notification.Builder(this, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("about.update_download_failed"))
            .setContentText(tr("about.update_tap_retry"))
            .setAutoCancel(true)
            .setContentIntent(activityIntent(AppUpdates.EXTRA_OPEN_UPDATE, 13))
            .build()

    private fun cancelIntent(): PendingIntent {
        val intent = Intent(this, UpdateDownloadService::class.java).apply { action = ActionCancel }
        return PendingIntent.getService(
            this,
            14,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun activityIntent(extra: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(extra, true)
        }
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun notify(id: Int, notification: Notification) {
        getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    private fun cancelNotification(id: Int) {
        getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    private companion object {
        const val ChannelId = "update_download"
        const val ProgressId = 4102
        const val ResultId = 4103

        /** The progress notification's 取消 action; the service stops itself when it receives it. */
        const val ActionCancel = "com.kelsuita.starswish.CANCEL_UPDATE_DOWNLOAD"
    }
}
