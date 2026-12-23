package com.pocketstudios.todo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TaskList::class, Task::class, Reminder::class, ReminderLog::class, Note::class, NoteCategory::class],
    version = 2,
    exportSchema = true,
)
abstract class TodoDatabase : RoomDatabase() {
    abstract fun dao(): TodoDao

    companion object {
        fun build(context: Context): TodoDatabase =
            Room.databaseBuilder(context, TodoDatabase::class.java, "todo.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        // There is always at least one list.
                        db.execSQL("INSERT INTO task_list (name, color, position) VALUES ('My To-Dos', NULL, 0)")
                    }
                })
                .addMigrations(MIGRATION_1_2)
                .build()

        /** v2: recurring tasks, every-N-days repeats, note categories. Keeps existing data. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminder ADD COLUMN interval INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE task ADD COLUMN repeat TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE task ADD COLUMN customDays INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE task ADD COLUMN interval INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE task ADD COLUMN followUpId INTEGER")
                db.execSQL("ALTER TABLE note ADD COLUMN categoryId INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS note_category (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, position INTEGER NOT NULL)")
            }
        }
    }
}
