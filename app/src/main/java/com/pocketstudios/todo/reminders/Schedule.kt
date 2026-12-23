package com.pocketstudios.todo.reminders

import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.Repeat
import com.pocketstudios.todo.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A repeat rule anchored on a start date. Shared by reminders and recurring tasks. */
data class Rule(val start: LocalDate, val repeat: Repeat, val customDays: Int = 0, val interval: Int = 1) {
    fun allowed(d: LocalDate): Boolean = when (repeat) {
        Repeat.WEEKDAYS -> d.dayOfWeek.value <= 5
        Repeat.CUSTOM -> customDays and Schedule.dayBit(d.dayOfWeek) != 0
        else -> true
    }

    /** First occurrence strictly after [d], or null if there is none. */
    fun nextAfter(d: LocalDate): LocalDate? {
        if (start.isAfter(d)) return start
        val n = interval.coerceAtLeast(1).toLong()
        return when (repeat) {
            Repeat.NONE -> null
            Repeat.DAILY -> d.plusDays(1)
            Repeat.WEEKDAYS, Repeat.CUSTOM -> {
                var x = d.plusDays(1)
                for (i in 0 until 7) { if (allowed(x)) return x; x = x.plusDays(1) }
                null
            }
            Repeat.EVERY_N_DAYS -> start.plusDays((ChronoUnit.DAYS.between(start, d) / n + 1) * n)
            Repeat.WEEKLY -> start.plusWeeks(ChronoUnit.WEEKS.between(start, d) + 1)
            Repeat.MONTHLY -> {
                // Counted from the start so "the 31st" doesn't drift to the 28th forever.
                var k = ChronoUnit.MONTHS.between(start, d)
                var x = start.plusMonths(k)
                while (!x.isAfter(d)) x = start.plusMonths(++k)
                x
            }
        }
    }

    fun occursOn(d: LocalDate): Boolean = !d.isBefore(start) && nextAfter(d.minusDays(1)) == d
}

/** Date math for reminders and recurring tasks: when they fire and which days they occur on. */
object Schedule {
    fun time(r: Reminder): LocalTime = LocalTime.of(r.minuteOfDay / 60, r.minuteOfDay % 60)
    fun dateTime(r: Reminder): LocalDateTime = LocalDate.ofEpochDay(r.date).atTime(time(r))
    fun triggerMillis(r: Reminder, zone: ZoneId = ZoneId.systemDefault()): Long =
        dateTime(r).atZone(zone).toInstant().toEpochMilli()

    fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun rule(r: Reminder) = Rule(LocalDate.ofEpochDay(r.date), r.repeat, r.customDays, r.interval)
    fun rule(t: Task): Rule? = t.dueDate?.let { Rule(LocalDate.ofEpochDay(it), t.repeat, t.customDays, t.interval) }

    /** First allowed day on or after [start], e.g. "Weekdays" picked on a Saturday moves to Monday. */
    private fun firstAllowed(start: LocalDate, repeat: Repeat, customDays: Int): LocalDate {
        val rule = Rule(start, repeat, customDays)
        var d = start
        for (i in 0 until 7) { if (rule.allowed(d)) return d; d = d.plusDays(1) }
        return start
    }

    fun normalize(r: Reminder): Reminder {
        if (r.repeat == Repeat.CUSTOM && r.customDays == 0) return r.copy(repeat = Repeat.NONE)
        return r.copy(date = firstAllowed(LocalDate.ofEpochDay(r.date), r.repeat, r.customDays).toEpochDay(), interval = r.interval.coerceAtLeast(1))
    }

    fun normalize(t: Task): Task {
        val due = t.dueDate ?: return t.copy(repeat = Repeat.NONE)
        if (t.repeat == Repeat.CUSTOM && t.customDays == 0) return t.copy(repeat = Repeat.NONE)
        return t.copy(dueDate = firstAllowed(LocalDate.ofEpochDay(due), t.repeat, t.customDays).toEpochDay(), interval = t.interval.coerceAtLeast(1))
    }

    /** The next occurrence date strictly after [after], or null for one-shot reminders. */
    fun nextAfter(r: Reminder, after: LocalDateTime): Long? {
        if (r.repeat == Repeat.NONE) return null
        val rule = rule(r)
        val t = time(r)
        var from = after.toLocalDate().minusDays(1)
        if (from.isBefore(rule.start.minusDays(1))) from = rule.start.minusDays(1)
        while (true) {
            val d = rule.nextAfter(from) ?: return null
            if (d.atTime(t).isAfter(after)) return d.toEpochDay()
            from = d
        }
    }

    /** Next due date for a repeating task that was just completed: after its due date and after today. */
    fun nextTaskDue(t: Task, today: LocalDate): LocalDate? {
        val rule = rule(t) ?: return null
        if (rule.repeat == Repeat.NONE) return null
        var d = rule.nextAfter(rule.start) ?: return null
        if (!d.isAfter(today)) d = rule.nextAfter(today) ?: return null
        return d
    }

    /** Whether the reminder occurs on [d] (calendar, daily summary). */
    fun occursOn(r: Reminder, d: LocalDate): Boolean {
        if (r.repeat != Repeat.NONE && !r.enabled) return false
        return rule(r).occursOn(d)
    }

    /** Future occurrences of an open repeating task (its current due date is shown as the task itself). */
    fun taskRecursOn(t: Task, d: LocalDate): Boolean {
        if (t.completedAt != null || t.repeat == Repeat.NONE) return false
        val rule = rule(t) ?: return false
        return d.isAfter(rule.start) && rule.occursOn(d)
    }
}
