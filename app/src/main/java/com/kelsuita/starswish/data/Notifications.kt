package com.kelsuita.starswish.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.kelsuita.starswish.MainActivity
import com.kelsuita.starswish.R
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime

/** Which reminders the user asked for. Defaults keep every notification off until opted in. */
data class NotificationSettings(
    val goalMilestones: Boolean = false,
    val monthlyReminder: Boolean = false,
    val monthlyDay: Int = 1,
    val updateNotifications: Boolean = false,
) {
    init {
        require(monthlyDay in 1..31)
    }

    fun normalized(): NotificationSettings = copy(monthlyDay = monthlyDay.coerceIn(1, 31))
}

/** Shared foreground flag so background writers can tell whether the UI will show a milestone. */
object AppForeground {
    @Volatile var resumed: Boolean = false
}

/**
 * One-shot wish milestones: 50% and 100%.
 *
 * The first observation of a wish only records where it already stands, so enabling the feature
 * (or upgrading with a finished wish) never fires a burst of old notifications. After that a
 * crossing fires once; dropping back below 50% does not re-arm it.
 */
object GoalMilestones {
    internal const val PREF_FILE = "savings_v1"
    private const val PREF_KEY = "goal_milestones_v1"
    private const val ID_KEY = "goal_notification_ids_v1"
    private const val GOAL_CHANNEL = "goal_milestones"

    // The foreground observer and background writers (accessibility service, WebDAV worker)
    // read-modify-write the same flag map; without one lock a crossing can be lost or doubled.
    private val Lock = Any()

    data class Flags(val half: Boolean = false, val done: Boolean = false)
    data class Event(val goalId: String, val title: String, val milestone: Int)

    /**
     * Advances one wish's record. A missing record is the first sight of the wish and never emits.
     * Crossing straight from below half to done reports only the 100% event.
     *
     * The thresholds compare whole cents: a float quotient rounds a wish one cent short of a
     * large target up to 100% and would fire the done milestone early.
     */
    internal fun advance(previous: Flags?, saved: Long, target: Long): Pair<Flags, Int?> {
        val half = saved * 2 >= target
        val done = saved >= target
        if (previous == null) {
            return Flags(half = half, done = done) to null
        }
        if (done && !previous.done) return Flags(half = true, done = true) to 100
        if (half && !previous.half) return Flags(half = true, done = previous.done) to 50
        return previous to null
    }

    /** Reads and updates every active wish, returning the milestones crossed by this observation. */
    fun observe(
        context: Context,
        goals: List<SavingGoal>,
        accounts: List<BankAccount>,
        rates: ExchangeRates,
    ): List<Event> = synchronized(Lock) {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("notify_goal_milestones", false)) return@synchronized emptyList()
        val stored = read(prefs)
        val events = mutableListOf<Event>()
        var changed = false
        goals.filterNot { it.archived }.forEach { goal ->
            if (goal.target <= 0L) return@forEach
            val saved = goal.convertedSaved(accounts, rates) ?: return@forEach
            val (flags, milestone) = advance(stored[goal.id], saved, goal.target)
            if (flags != stored[goal.id]) {
                stored[goal.id] = flags
                changed = true
            }
            if (milestone != null) events += Event(goal.id, goal.title, milestone)
        }
        if (changed) write(prefs, stored)
        return events
    }

    /** Drops the stored flags for one wish so a later wish reusing the id can notify again. */
    fun forget(context: Context, goalId: String) = synchronized(Lock) {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val stored = read(prefs)
        if (stored.remove(goalId) != null) write(prefs, stored)
    }

    /** Drops flags for wishes no longer present, e.g. after a backup replaces the whole list. */
    fun retain(context: Context, goalIds: Set<String>) = synchronized(Lock) {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val stored = read(prefs)
        if (stored.keys.removeAll { it !in goalIds }) write(prefs, stored)
        val ids = readIds(prefs)
        if (ids.keys.removeAll { it !in goalIds }) writeIds(prefs, ids)
    }

    /** Used by background balance writers; the foreground UI reports its own events instead. */
    fun notifyBackground(
        context: Context,
        goals: List<SavingGoal>,
        accounts: List<BankAccount>,
        rates: ExchangeRates,
    ) {
        if (AppForeground.resumed) return
        observe(context, goals, accounts, rates).forEach { post(context, it) }
    }

    fun post(context: Context, event: Event) {
        if (!notificationsAllowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(context)
        val id = notificationId(context, event.goalId, event.milestone)
        val title = tr(
            if (event.milestone >= 100) "notify.done_title" else "notify.half_title",
            event.title,
        )
        val body = tr(if (event.milestone >= 100) "notify.done_body" else "notify.half_body")
        val notification = Notification.Builder(context, GOAL_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(openGoalIntent(context, event.goalId, id))
            .build()
        manager.notify(id, notification)
    }

    /**
     * A stable per-wish index so two wishes can never share a notification id or a PendingIntent
     * request code: String.hashCode collisions let one wish's notification replace another's and
     * even open the wrong wish. The milestone bit keeps the 50% and 100% slots apart.
     */
    private fun notificationId(context: Context, goalId: String, milestone: Int): Int = synchronized(Lock) {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val map = readIds(prefs)
        val index = map[goalId] ?: ((map.values.maxOrNull() ?: 0) + 1).also {
            map[goalId] = it
            writeIds(prefs, map)
        }
        index * 2 + if (milestone >= 100) 1 else 0
    }

    private fun readIds(prefs: android.content.SharedPreferences): MutableMap<String, Int> {
        val raw = prefs.getString(ID_KEY, null) ?: return mutableMapOf()
        return runCatching {
            val json = JSONObject(raw)
            buildMap<String, Int> {
                json.keys().forEach { id ->
                    json.optInt(id, 0).takeIf { it > 0 }?.let { put(id, it) }
                }
            }.toMutableMap()
        }.getOrDefault(mutableMapOf())
    }

    private fun writeIds(prefs: android.content.SharedPreferences, ids: Map<String, Int>) {
        val json = JSONObject()
        ids.forEach { (id, index) -> json.put(id, index) }
        prefs.edit().putString(ID_KEY, json.toString()).apply()
    }

    private fun read(prefs: android.content.SharedPreferences): MutableMap<String, Flags> {
        val raw = prefs.getString(PREF_KEY, null) ?: return mutableMapOf()
        return runCatching {
            val json = JSONObject(raw)
            buildMap<String, Flags> {
                json.keys().forEach { id ->
                    val entry = json.optJSONObject(id) ?: return@forEach
                    put(id, Flags(entry.optBoolean("half"), entry.optBoolean("done")))
                }
            }.toMutableMap()
        }.getOrDefault(mutableMapOf())
    }

    private fun write(prefs: android.content.SharedPreferences, flags: Map<String, Flags>) {
        val json = JSONObject()
        flags.forEach { (id, value) ->
            json.put(id, JSONObject().put("half", value.half).put("done", value.done))
        }
        prefs.edit().putString(PREF_KEY, json.toString()).apply()
    }

    internal fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val goal = NotificationChannel(
            GOAL_CHANNEL,
            tr("notify.channel_goal"),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = tr("notify.channel_goal_desc") }
        val monthly = NotificationChannel(
            NotificationReminders.MONTHLY_CHANNEL,
            tr("notify.channel_monthly"),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = tr("notify.channel_monthly_desc") }
        manager.createNotificationChannels(listOf(goal, monthly))
    }

    private fun openGoalIntent(context: Context, goalId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_GOAL
            putExtra(MainActivity.EXTRA_GOAL_ID, goalId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

/**
 * The monthly "update your balances" nudge. It is an inexact repeating reminder rather than a
 * daily habit prompt: one alarm a month, skipped when the balances already changed recently.
 */
object NotificationReminders {
    internal const val MONTHLY_CHANNEL = "monthly_reminder"
    const val ACTION_MONTHLY = "com.kelsuita.starswish.action.MONTHLY_REMINDER"
    private const val REQUEST_MONTHLY = 4201
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /** The next 09:00 on [day], clamped to the month's last day when it is shorter. Returns null
     *  only when the clock cannot be read, which callers treat as "leave the alarm alone". */
    fun nextTrigger(day: Int, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        val wanted = day.coerceIn(1, 31)
        fun dateIn(year: Int, month: Int): LocalDate {
            val monthLength = YearMonth.of(year, month).lengthOfMonth()
            return LocalDate.of(year, month, wanted.coerceAtMost(monthLength))
        }
        var candidate = dateIn(now.year, now.monthValue).atTime(9, 0).atZone(now.zone)
        if (!candidate.isAfter(now)) {
            val next = now.plusMonths(1)
            candidate = dateIn(next.year, next.monthValue).atTime(9, 0).atZone(now.zone)
        }
        return candidate
    }

    fun sync(context: Context, settings: NotificationSettings) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context)
        manager.cancel(pending)
        if (!settings.monthlyReminder) return
        val trigger = nextTrigger(settings.monthlyDay) ?: return
        manager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.toInstant().toEpochMilli(),
            pending,
        )
    }

    fun showMonthly(context: Context) {
        val settings = SavingsStore(context).notificationSettings()
        if (!settings.monthlyReminder) return
        val accounts = SavingsStore(context).accounts()
        if (accounts.isEmpty()) return
        val newest = accounts.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) } ?: 0L
        if (newest > System.currentTimeMillis() - 7 * DAY_MS) return
        if (!notificationsAllowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        GoalMilestones.ensureChannels(context)
        val openAccounts = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_TAB
            putExtra(MainActivity.EXTRA_OPEN_TAB, 1)
        }
        val pending = PendingIntent.getActivity(
            context,
            REQUEST_MONTHLY,
            openAccounts,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = tr("notify.monthly_notification_body")
        val notification = Notification.Builder(context, MONTHLY_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(tr("notify.monthly_notification_title"))
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(pending)
            .build()
        manager.notify(REQUEST_MONTHLY, notification)
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
            action = ACTION_MONTHLY
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_MONTHLY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Delivers the monthly reminder and re-arms it after reboots and app updates. */
class NotificationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationReminders.ACTION_MONTHLY -> {
                NotificationReminders.showMonthly(context)
                NotificationReminders.sync(context, SavingsStore(context).notificationSettings())
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                NotificationReminders.sync(context, SavingsStore(context).notificationSettings())
            }
        }
    }
}