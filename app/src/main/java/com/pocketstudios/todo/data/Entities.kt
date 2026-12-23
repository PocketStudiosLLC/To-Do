package com.pocketstudios.todo.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "task_list")
data class TaskList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** A [com.pocketstudios.todo.ui.theme.ThemeColor] name, or null for no color dot. */
    val color: String? = null,
    val position: Int,
)

@Entity(
    tableName = "task",
    foreignKeys = [ForeignKey(TaskList::class, ["id"], ["listId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("listId")],
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val title: String,
    val detail: String? = null,
    /** LocalDate.toEpochDay(), or null for no due date. */
    val dueDate: Long? = null,
    /** Manual sort order of active tasks within the list. */
    val position: Int,
    /** Epoch millis; null while the task is active. */
    val completedAt: Long? = null,
    val reminderId: Long? = null,
    val createdAt: Long,
    /** Recurrence, anchored on [dueDate]. Completing a repeating task creates the next one. */
    val repeat: Repeat = Repeat.NONE,
    val customDays: Int = 0,
    val interval: Int = 1,
    /** The next occurrence created when this one was completed (removed again on undo). */
    val followUpId: Long? = null,
)

enum class ReminderType { NOTIFY, MESSAGE }
enum class Repeat { NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY, EVERY_N_DAYS, CUSTOM }
enum class Delivery { AUTO, CONFIRM }
enum class SendStatus { NOTIFIED, PENDING, AWAITING_CONFIRM, SENT, DELIVERED, FAILED }

/**
 * A reminder stores its next occurrence as a local date + minute of the day, so "7:30 AM" stays
 * 7:30 AM local time across time-zone and DST changes. After it fires, [date] moves to the next
 * occurrence (repeating) or [enabled] becomes false (one-shot).
 */
@Entity(tableName = "reminder")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: ReminderType,
    val title: String,
    val date: Long,
    val minuteOfDay: Int,
    val repeat: Repeat = Repeat.NONE,
    /** Bitmask Mon(bit 0)..Sun(bit 6), used by [Repeat.CUSTOM]. */
    val customDays: Int = 0,
    /** Days between occurrences for [Repeat.EVERY_N_DAYS]. */
    val interval: Int = 1,
    val recipientName: String? = null,
    val recipientPhone: String? = null,
    val messageText: String? = null,
    val delivery: Delivery = Delivery.AUTO,
    val enabled: Boolean = true,
    val lastFiredAt: Long? = null,
)

@Entity(tableName = "reminder_log", indices = [Index("reminderId")])
data class ReminderLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: Long,
    val firedAt: Long,
    val status: SendStatus,
    val error: String? = null,
)

@Entity(tableName = "note")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val updatedAt: Long,
    val categoryId: Long? = null,
)

@Entity(tableName = "note_category")
data class NoteCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int,
)
