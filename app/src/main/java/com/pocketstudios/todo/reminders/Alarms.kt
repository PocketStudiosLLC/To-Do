package com.pocketstudios.todo.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.pocketstudios.todo.MainActivity
import com.pocketstudios.todo.TodoApp
import com.pocketstudios.todo.data.AppSettings
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.ReminderType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Alarms {
    const val ACTION_FIRE = "com.pocketstudios.todo.FIRE"
    const val ACTION_PROMPT = "com.pocketstudios.todo.PROMPT"
    const val ACTION_SEND = "com.pocketstudios.todo.SEND"
    const val ACTION_SNOOZE = "com.pocketstudios.todo.SNOOZE"
    const val ACTION_SMS_SENT = "com.pocketstudios.todo.SMS_SENT"
    const val ACTION_SMS_DELIVERED = "com.pocketstudios.todo.SMS_DELIVERED"
    const val ACTION_MIDNIGHT = "com.pocketstudios.todo.MIDNIGHT"
    const val ACTION_SUMMARY = "com.pocketstudios.todo.SUMMARY"
    const val EXTRA_REMINDER = "reminderId"
    const val EXTRA_LOG = "logId"

    private const val RC_MIDNIGHT = -1
    private const val RC_SUMMARY = -2
    private const val RC_SNOOZE_BASE = 1_000_000

    private fun am(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    fun canExact(ctx: Context): Boolean = Build.VERSION.SDK_INT < 31 || am(ctx).canScheduleExactAlarms()

    fun broadcast(ctx: Context, action: String, requestCode: Int, reminderId: Long = 0, logId: Long = 0): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, requestCode,
            Intent(ctx, AlarmReceiver::class.java).setAction(action)
                .putExtra(EXTRA_REMINDER, reminderId).putExtra(EXTRA_LOG, logId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, 0),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun set(ctx: Context, at: Long, pi: PendingIntent, alarmClock: Boolean) {
        val am = am(ctx)
        when {
            !canExact(ctx) -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            // Message reminders use an alarm clock so Doze can never delay the text.
            alarmClock -> am.setAlarmClock(AlarmManager.AlarmClockInfo(at, openApp(ctx)), pi)
            else -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun schedule(ctx: Context, r: Reminder) {
        val pi = broadcast(ctx, ACTION_FIRE, r.id.toInt(), r.id)
        if (!r.enabled) { am(ctx).cancel(pi); return }
        set(ctx, Schedule.triggerMillis(r), pi, alarmClock = r.type == ReminderType.MESSAGE)
    }

    fun cancel(ctx: Context, reminderId: Long) {
        am(ctx).cancel(broadcast(ctx, ACTION_FIRE, reminderId.toInt(), reminderId))
        am(ctx).cancel(broadcast(ctx, ACTION_PROMPT, RC_SNOOZE_BASE + reminderId.toInt(), reminderId))
    }

    /** Re-show an "Ask me first" message prompt after [minutes]. */
    fun snooze(ctx: Context, reminderId: Long, logId: Long, minutes: Long = 10) {
        val at = System.currentTimeMillis() + minutes * 60_000
        set(ctx, at, broadcast(ctx, ACTION_PROMPT, RC_SNOOZE_BASE + reminderId.toInt(), reminderId, logId), alarmClock = false)
    }

    fun scheduleMidnight(ctx: Context) {
        val at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 5_000
        set(ctx, at, broadcast(ctx, ACTION_MIDNIGHT, RC_MIDNIGHT), alarmClock = false)
    }

    fun scheduleSummary(ctx: Context, s: AppSettings) {
        val pi = broadcast(ctx, ACTION_SUMMARY, RC_SUMMARY)
        if (!s.summaryEnabled) { am(ctx).cancel(pi); return }
        var at = LocalDate.now().atTime(s.summaryMinute / 60, s.summaryMinute % 60)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        set(ctx, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi, alarmClock = false)
    }

    /** After boot, app start, time/zone change: put every alarm back. Missed reminders are handled here. */
    suspend fun rescheduleAll(ctx: Context) {
        val app = ctx.applicationContext as TodoApp
        val dao = app.repo.dao
        val now = LocalDateTime.now()
        for (r in dao.enabledReminders()) {
            val due = Schedule.dateTime(r)
            when {
                due.isAfter(now) -> schedule(ctx, r)
                // Missed by under an hour (e.g. phone was off): fire it now, late rather than never.
                due.isAfter(now.minusHours(1)) -> set(ctx, System.currentTimeMillis() + 2_000, broadcast(ctx, ACTION_FIRE, r.id.toInt(), r.id), false)
                else -> {
                    val next = Schedule.nextAfter(r, now)
                    val updated = if (next == null) r.copy(enabled = false) else r.copy(date = next)
                    dao.upsertReminder(updated)
                    if (next != null) schedule(ctx, updated)
                }
            }
        }
        scheduleMidnight(ctx)
        scheduleSummary(ctx, app.settings.current())
    }
}
