package com.pocketstudios.todo

import android.app.Application
import com.pocketstudios.todo.data.Repository
import com.pocketstudios.todo.data.SettingsStore
import com.pocketstudios.todo.data.TodoDatabase
import com.pocketstudios.todo.reminders.Alarms
import com.pocketstudios.todo.reminders.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TodoApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var repo: Repository
    lateinit var settings: SettingsStore
    /** Settings read before the first frame, so screens start with the right theme. */
    @Volatile var startupSettings: com.pocketstudios.todo.data.AppSettings? = null

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        repo = Repository(this, TodoDatabase.build(this))
        Notifier.createChannels(this)
        scope.launch {
            // Catch up if the midnight alarm was missed, then make sure every alarm is set.
            repo.autoClear()
            Alarms.rescheduleAll(this@TodoApp)
        }
    }
}
