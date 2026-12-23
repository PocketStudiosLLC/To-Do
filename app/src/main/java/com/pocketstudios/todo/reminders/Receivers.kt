package com.pocketstudios.todo.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pocketstudios.todo.TodoApp
import kotlinx.coroutines.launch

private fun BroadcastReceiver.handleAsync(context: Context, intent: Intent) {
    val result = resultCode
    val pending = goAsync()
    val app = context.applicationContext as TodoApp
    app.scope.launch {
        try { Engine.handle(app, intent, result) } finally { pending.finish() }
    }
}

/** Our own alarms, notification actions and SMS sent/delivered results. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = handleAsync(context, intent)
}

/** Boot, app update and clock changes: reschedule everything. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = handleAsync(context, intent)
}
