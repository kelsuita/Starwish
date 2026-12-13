package com.kelsuita.starswish.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The Dream Han Serif download behind 自定义字体, kept outside the composable.
 *
 * The dialog's 后台下载 button promises the download keeps going with Starwish off screen, and a
 * coroutine owned by the settings page would be cancelled the moment that page leaves. A
 * foreground service owns the network work instead: its notification carries the progress bar
 * while the app is elsewhere, and [state] mirrors the same progress for the dialog and the row.
 */
object FontDownloads {
    sealed interface State {
        /** Nothing running: no dialog, no notification. */
        data object Idle : State
        /** In-flight download reporting 0..1 progress. */
        data class Running(val progress: Float) : State
        /** Finished; the UI turns this into a snackbar, then calls [reset]. */
        data object Done : State
        /** Failed; the dialog comes back with a retry, or the user dismisses it. */
        data object Failed : State
        /**
         * Cancelled from the dialog or from the notification's 取消 action. The page uses this to
         * drop a serif choice the download never finished, then calls [reset].
         */
        data object Cancelled : State
    }

    /** The notification's tap lands on 设置 → 主题设置 rather than the home tab. */
    const val EXTRA_OPEN_THEME = "com.kelsuita.starswish.OPEN_THEME"

    internal const val ChannelId = "font_download"
    internal const val ProgressId = 4101

    /** The notification's 取消 action; the service stops itself when it receives it. */
    internal const val ActionCancel = "com.kelsuita.starswish.CANCEL_FONT_DOWNLOAD"

    /** How long the 字体下载完成 notice stays on screen before it clears itself. */
    internal const val DoneNoticeMs = 4000L

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    // 后台下载 hides the dialog for the rest of this download; the notification is the progress
    // surface from then on, and reopening the page must not pop the dialog again.
    private val _dialogHidden = MutableStateFlow(false)
    val dialogHidden: StateFlow<Boolean> = _dialogHidden.asStateFlow()

    fun start(context: Context) {
        if (_state.value is State.Running) return
        _dialogHidden.value = false
        _state.value = State.Running(progress = 0f)
        context.startForegroundService(Intent(context, FontDownloadService::class.java))
    }

    fun hideDialog() {
        _dialogHidden.value = true
    }

    fun showDialog() {
        _dialogHidden.value = false
    }

    /** Cancels the service; the caller is responsible for the choice that follows. */
    fun cancel(context: Context) {
        context.stopService(Intent(context, FontDownloadService::class.java))
        _state.value = State.Cancelled
        _dialogHidden.value = false
    }

    /** Drops a finished or failed outcome once the UI has reacted to it. */
    fun reset() {
        if (_state.value is State.Running) return
        _state.value = State.Idle
        _dialogHidden.value = false
    }

    internal fun publish(progress: Float) {
        _state.value = State.Running(progress)
    }

    internal fun finish(success: Boolean) {
        _state.value = if (success) State.Done else State.Failed
    }
}

/**
 * Downloads the serif variable font in the foreground, so switching apps, locking the screen or
 * leaving the settings page cannot cancel it. Progress lives in the notification; the finished
 * notification stays up briefly, says 字体下载完成 and opens 主题设置 when tapped.
 */
class FontDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    // True only while the transfer itself runs. The finished notice keeps the service alive for a
    // few seconds; a new start in that window must begin a fresh download instead of being
    // swallowed while the state flow already says Running.
    private var downloading = false
    private var generation = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The progress notification's 取消 action re-enters here. The download is a coroutine in
        // this service's scope, so stopping the service is the cancel: onDestroy cancels the
        // scope and the partial files are dropped by the next start. The serif choice goes
        // back to the system font, as it does when the same cancel is chosen inside the dialog.
        if (intent?.action == FontDownloads.ActionCancel) {
            SavingsStore(this).cancelPendingSerifDownload()
            FontDownloads.cancel(this)
            return START_NOT_STICKY
        }
        // A second start while the transfer runs would start the file over.
        if (downloading) return START_NOT_STICKY
        downloading = true
        val run = ++generation
        createChannel()
        startForeground(FontDownloads.ProgressId, progressNotification(0f))
        scope.launch {
            var success = false
            try {
                // Reports on the main dispatcher, which is this scope's dispatcher.
                AppFonts.downloadSerif(applicationContext) { value ->
                    FontDownloads.publish(value)
                    notify(FontDownloads.ProgressId, progressNotification(value))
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
            // A newer start during the finished notice owns the state and the notification now.
            if (coroutineContext.isActive && run == generation) {
                FontDownloads.finish(success)
                if (success) {
                    notify(FontDownloads.ProgressId, doneNotification())
                    // The service has to outlive the notification for its few seconds on screen.
                    delay(FontDownloads.DoneNoticeMs)
                }
                if (run == generation) {
                    // Detach instead of remove: the notification on screen is only the one the
                    // service posted by id, and clearing it by that same id says "the notice is
                    // done" rather than leaving it to the side effect of dropping the foreground
                    // state.
                    stopForeground(STOP_FOREGROUND_DETACH)
                    cancelNotification(FontDownloads.ProgressId)
                }
            }
            // Only the newest start may stop the service; an older run finishing its notice must
            // not kill a download that began in the meantime.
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
            FontDownloads.ChannelId,
            tr("theme.font_download_channel"),
            // The progress bar is the content; a sound every percent would be hostile.
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        manager.createNotificationChannel(channel)
    }

    private fun progressNotification(progress: Float): Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        return Notification.Builder(this, FontDownloads.ChannelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("theme.font_downloading"))
            .setContentText(tr("theme.font_download_progress", percent))
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openThemeIntent())
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notification_star),
                    tr("common.cancel"),
                    cancelIntent(),
                ).build(),
            )
            .build()
    }

    private fun cancelIntent(): PendingIntent {
        val intent = Intent(this, FontDownloadService::class.java).apply {
            action = FontDownloads.ActionCancel
        }
        return PendingIntent.getService(
            this,
            2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun doneNotification(): Notification =
        Notification.Builder(this, FontDownloads.ChannelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("theme.font_download_done"))
            .setAutoCancel(true)
            .setContentIntent(openThemeIntent())
            .build()

    private fun notify(id: Int, notification: Notification) {
        getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    private fun cancelNotification(id: Int) {
        getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    private fun openThemeIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(FontDownloads.EXTRA_OPEN_THEME, true)
        }
        return PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}