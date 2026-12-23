package com.pocketstudios.todo.ui

import android.app.Application
import androidx.compose.runtime.MutableLongState
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketstudios.todo.TodoApp
import com.pocketstudios.todo.data.AppSettings
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.ReminderLog
import com.pocketstudios.todo.data.ReminderType
import com.pocketstudios.todo.data.Repeat
import com.pocketstudios.todo.data.NoteCategory
import com.pocketstudios.todo.data.Task
import com.pocketstudios.todo.data.TaskList
import com.pocketstudios.todo.reminders.Alarms
import com.pocketstudios.todo.reminders.Engine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TodoApp
    private val repo = app.repo
    private val store = app.settings

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val settings = store.flow.state(app.startupSettings ?: AppSettings())
    val lists = repo.lists.state(emptyList())
    val tasks = repo.allTasks.state(emptyList())
    val reminders = repo.reminders.state(emptyList())
    val logs = repo.logs.state(emptyList())
    val notes = repo.notes.state(emptyList())
    val categories = repo.categories.state(emptyList())

    private fun io(block: suspend () -> Unit) = viewModelScope.launch(Dispatchers.IO) { block() }

    // Settings
    fun updateSettings(transform: (AppSettings) -> AppSettings) = io {
        val s = store.update(transform)
        Alarms.scheduleSummary(app, s)
        repo.refreshWidget()
    }
    fun selectList(id: Long) = updateSettings { it.copy(lastListId = id) }

    // Lists
    fun addList(name: String) = io { val id = repo.addList(name); store.update { it.copy(lastListId = id) } }
    fun updateList(list: TaskList) = io { repo.updateList(list) }
    fun deleteList(list: TaskList) = io { repo.deleteList(list) }

    // Tasks
    fun addTask(
        listId: Long, title: String, due: LocalDate?, remindAt: LocalDateTime?,
        repeat: Repeat = Repeat.NONE, customDays: Int = 0, interval: Int = 1,
    ) = io { repo.addTask(listId, title, due, remindAt, repeat, customDays, interval) }
    fun saveTask(task: Task) = io { repo.saveTask(task) }
    fun deleteTask(task: Task) = io { repo.deleteTask(task) }
    fun restoreTask(task: Task) = io { repo.saveTask(task) }
    fun setDone(id: Long, done: Boolean) = io { repo.setDone(id, done) }
    fun clearCompleted(listId: Long) = io { repo.clearCompleted(listId) }
    fun clearAllCompleted() = io { repo.clearAllCompleted() }

    // Reminders
    fun newReminder(day: LocalDate): Reminder {
        val now = LocalTime.now()
        val minute = if (day == LocalDate.now()) ((now.hour + 1) % 24) * 60 else 9 * 60
        return Reminder(
            type = ReminderType.NOTIFY, title = "", date = day.toEpochDay(), minuteOfDay = minute,
            delivery = settings.value.defaultDelivery,
        )
    }
    fun saveReminder(r: Reminder) = io { repo.saveReminder(r.copy(enabled = true)) }
    fun deleteReminder(r: Reminder) = io { repo.deleteReminder(r) }
    fun restoreReminder(r: Reminder) = io { if (r.enabled) repo.saveReminder(r) else repo.dao.upsertReminder(r) }
    fun retry(r: Reminder, log: ReminderLog) = io { Engine.send(app, r, log.id) }

    // Notes: one lock so autosave and "save on exit" never both insert a new note.
    private val noteLock = Mutex()
    suspend fun loadNote(id: Long) = repo.note(id)
    fun autosaveNote(id: MutableLongState, title: String, body: String, pinned: Boolean, categoryId: Long?) = io {
        noteLock.withLock {
            if (id.longValue == 0L && title.isBlank() && body.isBlank()) return@withLock
            id.longValue = repo.saveNote(id.longValue, title, body, pinned, categoryId)
        }
    }
    fun finishNote(id: MutableLongState, title: String, body: String, pinned: Boolean, categoryId: Long?) = io {
        noteLock.withLock {
            if (title.isBlank() && body.isBlank()) {
                if (id.longValue != 0L) repo.deleteNote(id.longValue)
            } else {
                id.longValue = repo.saveNote(id.longValue, title, body, pinned, categoryId)
            }
        }
    }
    fun deleteNote(id: Long) = io { noteLock.withLock { repo.deleteNote(id) } }
    fun setNoteCategory(noteId: Long, categoryId: Long?) = io { noteLock.withLock { repo.setNoteCategory(noteId, categoryId) } }

    // Note categories
    fun addCategory(name: String) = io { repo.addCategory(name) }
    fun renameCategory(c: NoteCategory, name: String) = io { repo.renameCategory(c, name) }
    fun deleteCategory(c: NoteCategory) = io { repo.deleteCategory(c) }
}
