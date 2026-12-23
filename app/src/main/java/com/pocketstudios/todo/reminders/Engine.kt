package com.pocketstudios.todo.reminders

import android.app.Activity
import android.content.Intent
import com.pocketstudios.todo.TodoApp
import com.pocketstudios.todo.data.Delivery
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.ReminderLog
import com.pocketstudios.todo.data.ReminderType
import com.pocketstudios.todo.data.SendStatus
import com.pocketstudios.todo.ui.common.timeLabel
import java.time.LocalDate
import java.time.LocalDateTime

/** Everything that happens when an alarm or notification action arrives. */
object Engine {
    suspend fun handle(app: TodoApp, intent: Intent, resultCode: Int) {
        val dao = app.repo.dao
        val id = intent.getLongExtra(Alarms.EXTRA_REMINDER, 0)
        val logId = intent.getLongExtra(Alarms.EXTRA_LOG, 0)
        when (intent.action) {
            Alarms.ACTION_FIRE -> fire(app, id)
            Alarms.ACTION_PROMPT -> dao.reminder(id)?.let { Notifier.messagePrompt(app, it, logId, messageText(app, it)) }
            Alarms.ACTION_SEND -> dao.reminder(id)?.let { send(app, it, logId) }
            Alarms.ACTION_SNOOZE -> {
                Notifier.cancel(app, Notifier.promptId(id))
                Alarms.snooze(app, id, logId)
            }
            Alarms.ACTION_SMS_SENT -> {
                val r = dao.reminder(id) ?: return
                if (resultCode == Activity.RESULT_OK) {
                    dao.updateLog(logId, SendStatus.SENT)
                    Notifier.sent(app, r, messageText(app, r))
                } else {
                    dao.updateLog(logId, SendStatus.FAILED, "SMS error $resultCode")
                    Notifier.failed(app, r, logId)
                }
            }
            Alarms.ACTION_SMS_DELIVERED -> if (resultCode == Activity.RESULT_OK) dao.updateLog(logId, SendStatus.DELIVERED)
            Alarms.ACTION_MIDNIGHT -> {
                app.repo.autoClear()
                app.repo.refreshWidget()
                Alarms.scheduleMidnight(app)
            }
            Alarms.ACTION_SUMMARY -> {
                summary(app)
                Alarms.scheduleSummary(app, app.settings.current())
            }
            else -> Alarms.rescheduleAll(app) // boot, time change, app update
        }
    }

    suspend fun messageText(app: TodoApp, r: Reminder): String {
        val base = r.messageText?.takeIf { it.isNotBlank() } ?: r.title
        val sig = app.settings.current().signature.trim()
        return if (sig.isEmpty()) base else "$base\n$sig"
    }

    private suspend fun fire(app: TodoApp, id: Long) {
        val dao = app.repo.dao
        val r = dao.reminder(id) ?: return
        if (!r.enabled) return
        when (r.type) {
            ReminderType.NOTIFY -> {
                dao.insertLog(ReminderLog(reminderId = id, firedAt = System.currentTimeMillis(), status = SendStatus.NOTIFIED))
                Notifier.reminder(app, r)
            }
            ReminderType.MESSAGE -> {
                val logId = dao.insertLog(ReminderLog(reminderId = id, firedAt = System.currentTimeMillis(), status = SendStatus.PENDING))
                if (r.delivery == Delivery.AUTO && Sms.canSend(app)) {
                    send(app, r, logId)
                } else {
                    dao.updateLog(logId, SendStatus.AWAITING_CONFIRM)
                    Notifier.messagePrompt(app, r, logId, messageText(app, r))
                }
            }
        }
        val next = Schedule.nextAfter(r, LocalDateTime.now())
        val updated = if (next == null) r.copy(enabled = false, lastFiredAt = System.currentTimeMillis())
        else r.copy(date = next, lastFiredAt = System.currentTimeMillis())
        dao.upsertReminder(updated)
        if (next != null) Alarms.schedule(app, updated)
    }

    /** Sends the text now. Falls back to the "Ask me first" prompt if we can't send by ourselves. */
    suspend fun send(app: TodoApp, r: Reminder, logId: Long) {
        val dao = app.repo.dao
        val phone = r.recipientPhone ?: return
        val text = messageText(app, r)
        Notifier.cancel(app, Notifier.promptId(r.id))
        if (!Sms.canSend(app)) {
            dao.updateLog(logId, SendStatus.AWAITING_CONFIRM)
            Notifier.messagePrompt(app, r, logId, text)
            return
        }
        try {
            dao.updateLog(logId, SendStatus.PENDING)
            Sms.send(
                app, phone, text,
                Alarms.broadcast(app, Alarms.ACTION_SMS_SENT, 400_000 + logId.toInt(), r.id, logId),
                Alarms.broadcast(app, Alarms.ACTION_SMS_DELIVERED, 500_000 + logId.toInt(), r.id, logId),
            )
        } catch (e: Exception) {
            dao.updateLog(logId, SendStatus.FAILED, e.message)
            Notifier.failed(app, r, logId)
        }
    }

    private suspend fun summary(app: TodoApp) {
        val dao = app.repo.dao
        val today = LocalDate.now()
        val due = dao.dueTasks(today.toEpochDay())
        val overdue = due.count { (it.dueDate ?: 0) < today.toEpochDay() }
        val reminders = dao.enabledReminders().filter { Schedule.occursOn(it, today) }.sortedBy { it.minuteOfDay }
        if (due.isEmpty() && reminders.isEmpty()) return
        fun plural(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"
        val parts = buildList {
            if (due.isNotEmpty()) add(plural(due.size, "to-do") + if (overdue > 0) " ($overdue overdue)" else "")
            if (reminders.isNotEmpty()) add(plural(reminders.size, "reminder"))
        }
        val text = parts.joinToString(" and ") + " today."
        val lines = reminders.map {
            timeLabel(it.minuteOfDay) + " · " + if (it.type == ReminderType.MESSAGE) "Text ${Notifier.who(it)}" else it.title
        } + due.map { "☐ " + it.title }
        Notifier.summary(app, text, lines)
    }
}
