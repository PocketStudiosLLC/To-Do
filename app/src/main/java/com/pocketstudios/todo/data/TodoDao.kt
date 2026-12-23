package com.pocketstudios.todo.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {
    // Lists
    @Query("SELECT * FROM task_list ORDER BY position, id") fun lists(): Flow<List<TaskList>>
    @Query("SELECT COUNT(*) FROM task_list") suspend fun listCount(): Int
    @Insert suspend fun insertList(list: TaskList): Long
    @Update suspend fun updateList(list: TaskList)
    @Delete suspend fun deleteList(list: TaskList)

    // Tasks
    @Query("SELECT * FROM task") fun allTasks(): Flow<List<Task>>
    @Query("SELECT * FROM task WHERE id = :id") suspend fun task(id: Long): Task?
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM task WHERE listId = :listId") suspend fun nextTaskPosition(listId: Long): Int
    @Upsert suspend fun upsertTask(task: Task): Long
    @Delete suspend fun deleteTask(task: Task)
    @Query("DELETE FROM task WHERE completedAt IS NOT NULL AND completedAt < :before") suspend fun clearCompletedBefore(before: Long): Int
    @Query("DELETE FROM task WHERE completedAt IS NOT NULL AND listId = :listId") suspend fun clearCompleted(listId: Long)
    @Query("DELETE FROM task WHERE completedAt IS NOT NULL") suspend fun clearAllCompleted()

    /** Widget: due today/overdue from every list, then undated tasks from [listId]. */
    @Query(
        """SELECT * FROM task WHERE completedAt IS NULL
           AND ((dueDate IS NOT NULL AND dueDate <= :today) OR (dueDate IS NULL AND listId = :listId))
           ORDER BY dueDate IS NULL, dueDate, position"""
    )
    suspend fun widgetTasks(today: Long, listId: Long): List<Task>

    @Query("SELECT * FROM task WHERE completedAt IS NULL AND dueDate IS NOT NULL AND dueDate <= :today ORDER BY dueDate, position")
    suspend fun dueTasks(today: Long): List<Task>

    // Reminders
    @Query("SELECT * FROM reminder ORDER BY date, minuteOfDay") fun reminders(): Flow<List<Reminder>>
    @Query("SELECT * FROM reminder WHERE enabled = 1") suspend fun enabledReminders(): List<Reminder>
    @Query("SELECT * FROM reminder WHERE id = :id") suspend fun reminder(id: Long): Reminder?
    @Upsert suspend fun upsertReminder(reminder: Reminder): Long
    @Delete suspend fun deleteReminder(reminder: Reminder)

    // Reminder log
    @Insert suspend fun insertLog(log: ReminderLog): Long
    @Query("UPDATE reminder_log SET status = :status, error = :error WHERE id = :id") suspend fun updateLog(id: Long, status: SendStatus, error: String? = null)
    @Query("SELECT * FROM reminder_log ORDER BY firedAt DESC, id DESC LIMIT 500") fun logs(): Flow<List<ReminderLog>>

    // Notes
    @Query("SELECT * FROM note ORDER BY pinned DESC, updatedAt DESC") fun notes(): Flow<List<Note>>
    @Query("SELECT * FROM note WHERE id = :id") suspend fun note(id: Long): Note?
    @Upsert suspend fun upsertNote(note: Note): Long
    @Query("DELETE FROM note WHERE id = :id") suspend fun deleteNote(id: Long)
    @Query("UPDATE note SET categoryId = :categoryId WHERE id = :id") suspend fun setNoteCategory(id: Long, categoryId: Long?)

    // Note categories
    @Query("SELECT * FROM note_category ORDER BY position, id") fun categories(): Flow<List<NoteCategory>>
    @Query("SELECT COUNT(*) FROM note_category") suspend fun categoryCount(): Int
    @Insert suspend fun insertCategory(c: NoteCategory): Long
    @Update suspend fun updateCategory(c: NoteCategory)
    @Delete suspend fun deleteCategory(c: NoteCategory)
    @Query("UPDATE note SET categoryId = NULL WHERE categoryId = :id") suspend fun uncategorize(id: Long)
}
