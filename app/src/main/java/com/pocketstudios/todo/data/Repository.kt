package com.pocketstudios.todo.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.pocketstudios.todo.reminders.Alarms
import com.pocketstudios.todo.reminders.Schedule
import com.pocketstudios.todo.widget.TodoWidget
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class Repository(private val context: Context, db: TodoDatabase) {
    val dao = db.dao()

    val lists = dao.lists()
    val allTasks = dao.allTasks()
    val reminders = dao.reminders()
    val logs = dao.logs()
    val notes = dao.notes()
    val categories = dao.categories()

    private fun now() = System.currentTimeMillis()

    suspend fun refreshWidget() {
        runCatching { TodoWidget().updateAll(context) }
    }

    // Lists
    suspend fun addList(name: String): Long = dao.insertList(TaskList(name = name.trim(), position = dao.listCount()))
    suspend fun updateList(list: TaskList) = dao.updateList(list)
    suspend fun deleteList(list: TaskList): Boolean {
        if (dao.listCount() <= 1) return false
        dao.deleteList(list)
        refreshWidget()
        return true
    }

    // Tasks
    suspend fun addTask(
        listId: Long, title: String, due: LocalDate?, remindAt: LocalDateTime?,
        repeat: Repeat = Repeat.NONE, customDays: Int = 0, interval: Int = 1,
    ): Long {
        val reminderId = remindAt?.let {
            saveReminder(
                Reminder(
                    type = ReminderType.NOTIFY,
                    title = title.trim(),
                    date = it.toLocalDate().toEpochDay(),
                    minuteOfDay = it.hour * 60 + it.minute,
                )
            )
        }
        val id = dao.upsertTask(
            Task(
                listId = listId,
                title = title.trim(),
                dueDate = due?.toEpochDay(),
                position = dao.nextTaskPosition(listId),
                reminderId = reminderId,
                createdAt = now(),
                repeat = if (due == null) Repeat.NONE else repeat,
                customDays = customDays,
                interval = interval,
            ).let(Schedule::normalize)
        )
        refreshWidget()
        return id
    }

    suspend fun saveTask(task: Task) {
        val existing = dao.task(task.id)
        // Moving to another list puts the task at the end of that list.
        val t = if (existing != null && existing.listId != task.listId) task.copy(position = dao.nextTaskPosition(task.listId)) else task
        dao.upsertTask(Schedule.normalize(if (t.dueDate == null) t.copy(repeat = Repeat.NONE) else t))
        refreshWidget()
    }

    suspend fun deleteTask(task: Task) {
        dao.deleteTask(task)
        refreshWidget()
    }

    suspend fun setDone(id: Long, done: Boolean) {
        val t = dao.task(id) ?: return
        if (done) {
            if (t.completedAt != null) return
            // A repeating task leaves the next occurrence behind, in its place in the list.
            var followUp = t.followUpId
            if (t.repeat != Repeat.NONE && t.dueDate != null && followUp == null) {
                val next = Schedule.nextTaskDue(t, LocalDate.now())
                if (next != null) {
                    followUp = dao.upsertTask(
                        t.copy(id = 0, dueDate = next.toEpochDay(), completedAt = null, followUpId = null, reminderId = null, createdAt = now())
                    )
                }
            }
            dao.upsertTask(t.copy(completedAt = now(), followUpId = followUp))
        } else {
            // Undo: take back the follow-up we created, unless it has been worked on.
            t.followUpId?.let { fid -> dao.task(fid)?.takeIf { it.completedAt == null }?.let { dao.deleteTask(it) } }
            dao.upsertTask(t.copy(completedAt = null, followUpId = null))
        }
        refreshWidget()
    }

    suspend fun clearCompleted(listId: Long) = dao.clearCompleted(listId)
    suspend fun clearAllCompleted() = dao.clearAllCompleted()

    /** spec §4.1: completed tasks are cleared at local midnight. */
    suspend fun autoClear() {
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (dao.clearCompletedBefore(startOfToday) > 0) refreshWidget()
    }

    suspend fun widgetTasks(listId: Long): List<Task> = dao.widgetTasks(LocalDate.now().toEpochDay(), listId)

    // Reminders
    suspend fun saveReminder(reminder: Reminder): Long {
        val r = Schedule.normalize(reminder)
        val result = dao.upsertReminder(r)
        val id = if (r.id == 0L) result else r.id
        Alarms.schedule(context, r.copy(id = id))
        return id
    }

    suspend fun deleteReminder(reminder: Reminder) {
        Alarms.cancel(context, reminder.id)
        dao.deleteReminder(reminder)
    }

    // Notes
    suspend fun note(id: Long) = dao.note(id)
    suspend fun saveNote(id: Long, title: String, body: String, pinned: Boolean, categoryId: Long?): Long {
        val result = dao.upsertNote(Note(id = id, title = title, body = body, pinned = pinned, updatedAt = now(), categoryId = categoryId))
        return if (id == 0L) result else id
    }
    suspend fun deleteNote(id: Long) = dao.deleteNote(id)
    suspend fun setNoteCategory(id: Long, categoryId: Long?) = dao.setNoteCategory(id, categoryId)

    // Note categories
    suspend fun addCategory(name: String): Long = dao.insertCategory(NoteCategory(name = name.trim(), position = dao.categoryCount()))
    suspend fun renameCategory(c: NoteCategory, name: String) = dao.updateCategory(c.copy(name = name.trim()))
    suspend fun deleteCategory(c: NoteCategory) { dao.uncategorize(c.id); dao.deleteCategory(c) }
}
