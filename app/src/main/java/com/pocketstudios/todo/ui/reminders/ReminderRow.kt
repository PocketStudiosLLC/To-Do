package com.pocketstudios.todo.ui.reminders

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.ReminderLog
import com.pocketstudios.todo.data.ReminderType
import com.pocketstudios.todo.data.SendStatus
import com.pocketstudios.todo.reminders.Notifier
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.dayLabel
import com.pocketstudios.todo.ui.common.longDate
import com.pocketstudios.todo.ui.common.repeatLabel
import com.pocketstudios.todo.ui.common.timeLabel
import com.pocketstudios.todo.ui.theme.MessageColor
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A reminder in the merged To-Do list. Long-press for Edit/Delete. */
@Composable
fun ReminderRow(
    r: Reminder,
    log: ReminderLog?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRetry: (ReminderLog) -> Unit,
    modifier: Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(modifier) {
        Surface(
            shape = shape, color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().clip(shape).combinedClickable(onClick = onClick, onLongClick = { menu = true }),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(Modifier.widthIn(min = 64.dp)) {
                    Text(timeLabel(r.minuteOfDay), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        color = if (r.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!r.enabled || r.date != LocalDate.now().toEpochDay()) {
                        Text(dayLabel(r.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                    val sub = listOfNotNull(
                        repeatLabel(r).ifEmpty { null },
                        if (r.type == ReminderType.MESSAGE) "→ " + Notifier.who(r) else null,
                    ).joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.type == ReminderType.MESSAGE && log != null) StatusLine(log, onRetry)
                }
                Spacer(Modifier.width(8.dp))
                if (r.type == ReminderType.MESSAGE) Icon(Icons.Default.Sms, "Message", tint = MessageColor)
                else Icon(Icons.Default.Notifications, "Notify", tint = MaterialTheme.colorScheme.primary)
            }
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; onClick() })
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { menu = false; onDelete() },
            )
        }
    }
}

@Composable
private fun StatusLine(log: ReminderLog, onRetry: (ReminderLog) -> Unit) {
    when (log.status) {
        SendStatus.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
            Text(" Not sent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { onRetry(log) }) { Text("Retry") }
        }
        SendStatus.AWAITING_CONFIRM -> Text("Waiting for you to tap Send", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        SendStatus.SENT -> Text("Sent ✓", style = MaterialTheme.typography.bodySmall, color = MessageColor)
        SendStatus.DELIVERED -> Text("Delivered ✓✓", style = MaterialTheme.typography.bodySmall, color = MessageColor)
        else -> {}
    }
}
