package com.pocketstudios.todo.ui.common

import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.Repeat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val shortTime = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

fun timeLabel(minuteOfDay: Int): String = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60).format(shortTime)

/** "Today", "Tomorrow", "Fri", "Jan 4" (spec §4.1). */
fun dayLabel(epochDay: Long, today: LocalDate = LocalDate.now()): String {
    val d = LocalDate.ofEpochDay(epochDay)
    val diff = ChronoUnit.DAYS.between(today, d)
    return when {
        diff == 0L -> "Today"
        diff == 1L -> "Tomorrow"
        diff == -1L -> "Yesterday"
        diff in 2..6 -> d.format(DateTimeFormatter.ofPattern("EEE"))
        d.year == today.year -> d.format(DateTimeFormatter.ofPattern("MMM d"))
        else -> d.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }
}

fun longDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEE, MMM d"))

private val DAY_LETTERS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}

/** "Weekly on Tuesday", "Monthly on the 22nd", "Every 3 days", "Mon, Wed, Fri"; empty for no repeat. */
fun repeatLabel(repeat: Repeat, customDays: Int, interval: Int, start: LocalDate): String = when (repeat) {
    Repeat.NONE -> ""
    Repeat.DAILY -> "Daily"
    Repeat.WEEKDAYS -> "Weekdays"
    Repeat.WEEKLY -> "Weekly on " + start.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    Repeat.MONTHLY -> "Monthly on the " + ordinal(start.dayOfMonth)
    Repeat.EVERY_N_DAYS -> if (interval <= 1) "Daily" else "Every $interval days"
    Repeat.CUSTOM -> DAY_LETTERS.filterIndexed { i, _ -> customDays and (1 shl i) != 0 }.joinToString(", ")
}

fun repeatLabel(r: Reminder): String = repeatLabel(r.repeat, r.customDays, r.interval, LocalDate.ofEpochDay(r.date))

/** Menu entry names, worded for the chosen start day. */
fun repeatOption(repeat: Repeat, start: LocalDate): String = when (repeat) {
    Repeat.NONE -> "Doesn't repeat"
    Repeat.DAILY -> "Daily"
    Repeat.WEEKDAYS -> "Every weekday (Mon–Fri)"
    Repeat.WEEKLY -> repeatLabel(repeat, 0, 1, start)
    Repeat.MONTHLY -> repeatLabel(repeat, 0, 1, start)
    Repeat.EVERY_N_DAYS -> "Every X days…"
    Repeat.CUSTOM -> "Custom days of the week…"
}

fun editedLabel(millis: Long): String {
    val dt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return if (dt.toLocalDate() == LocalDate.now()) dt.toLocalTime().format(shortTime)
    else dayLabel(dt.toLocalDate().toEpochDay())
}
