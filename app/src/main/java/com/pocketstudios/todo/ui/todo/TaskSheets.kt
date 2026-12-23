package com.pocketstudios.todo.ui.todo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.data.Repeat
import com.pocketstudios.todo.data.Task
import com.pocketstudios.todo.data.TaskList
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.DatePickDialog
import com.pocketstudios.todo.ui.common.DateTimePickDialog
import com.pocketstudios.todo.ui.common.RepeatPicker
import com.pocketstudios.todo.ui.common.dayLabel
import com.pocketstudios.todo.ui.common.rememberNotificationPermission
import com.pocketstudios.todo.ui.common.timeLabel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** spec §4.1: one focused field; Enter saves and keeps the sheet open for the next task. */
@Composable
fun AddTaskSheet(vm: MainViewModel, listId: Long, onDismiss: () -> Unit, fixedDue: LocalDate? = null) {
    var text by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(fixedDue) }
    var remind by remember { mutableStateOf<LocalDateTime?>(null) }
    var repeat by remember { mutableStateOf(Repeat.NONE) }
    var customDays by remember { mutableStateOf(0) }
    var interval by remember { mutableStateOf(1) }
    var dueMenu by remember { mutableStateOf(false) }
    var pickDue by remember { mutableStateOf(false) }
    var pickRemind by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val askNotifications = rememberNotificationPermission()
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun submit() {
        if (text.isBlank()) return
        vm.addTask(listId, text, due, remind, repeat, customDays, interval)
        text = ""
        remind = null
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding()) {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                placeholder = { Text("New task") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = { IconButton(onClick = { submit() }, enabled = text.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, "Add") } },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Box {
                    FilterChip(
                        selected = due != null, onClick = { dueMenu = true },
                        label = { Text(due?.let { "Due " + dayLabel(it.toEpochDay()) } ?: "Due") },
                        leadingIcon = { Icon(Icons.Default.Event, null, Modifier.size(18.dp)) },
                    )
                    DropdownMenu(dueMenu, onDismissRequest = { dueMenu = false }) {
                        DropdownMenuItem(text = { Text("Today") }, onClick = { due = LocalDate.now(); dueMenu = false })
                        DropdownMenuItem(text = { Text("Tomorrow") }, onClick = { due = LocalDate.now().plusDays(1); dueMenu = false })
                        DropdownMenuItem(text = { Text("Pick a date…") }, onClick = { pickDue = true; dueMenu = false })
                        if (due != null) DropdownMenuItem(text = { Text("No due date") }, onClick = { due = null; repeat = Repeat.NONE; dueMenu = false })
                    }
                }
                FilterChip(
                    selected = remind != null,
                    onClick = { if (remind != null) remind = null else pickRemind = true },
                    label = { Text(remind?.let { dayLabel(it.toLocalDate().toEpochDay()) + " " + timeLabel(it.hour * 60 + it.minute) } ?: "Remind me") },
                    leadingIcon = { Icon(Icons.Default.Alarm, null, Modifier.size(18.dp)) },
                    trailingIcon = if (remind != null) ({ Icon(Icons.Default.Close, "Remove", Modifier.size(16.dp)) }) else null,
                )
            }
            Box(Modifier.padding(top = 4.dp)) {
                // A repeating task needs a first due date; picking a repeat without one starts it today.
                RepeatPicker(
                    start = due ?: LocalDate.now(), repeat = repeat, customDays = customDays, interval = interval, chip = true,
                    onChange = { rep, days, iv ->
                        repeat = rep; customDays = days; interval = iv
                        if (rep != Repeat.NONE && due == null) due = LocalDate.now()
                    },
                )
            }
        }
    }
    if (pickDue) DatePickDialog(due ?: LocalDate.now(), onDismiss = { pickDue = false }, onPick = { due = it })
    if (pickRemind) {
        DateTimePickDialog(
            initialDate = due ?: LocalDate.now(),
            initialMinute = ((LocalTime.now().hour + 1) % 24) * 60,
            onDismiss = { pickRemind = false },
            onPick = { d, m -> remind = d.atTime(m / 60, m % 60); askNotifications() },
        )
    }
}

@Composable
fun EditTaskSheet(vm: MainViewModel, task: Task, lists: List<TaskList>, onDismiss: () -> Unit, onDelete: () -> Unit) {
    var title by remember { mutableStateOf(task.title) }
    var detail by remember { mutableStateOf(task.detail.orEmpty()) }
    var due by remember { mutableStateOf(task.dueDate?.let(LocalDate::ofEpochDay)) }
    var listId by remember { mutableStateOf(task.listId) }
    var repeat by remember { mutableStateOf(task.repeat) }
    var customDays by remember { mutableStateOf(task.customDays) }
    var interval by remember { mutableStateOf(task.interval) }
    var pickDue by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val linked = reminders.firstOrNull { it.id == task.reminderId }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding().navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit task", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(title, { title = it }, label = { Text("Task") }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(detail, { detail = it }, label = { Text("Details (optional)") }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDue = true }) {
                    Icon(Icons.Default.Event, null, Modifier.size(18.dp))
                    Text(due?.let { " Due " + dayLabel(it.toEpochDay()) } ?: " Add due date")
                }
                if (due != null) TextButton(onClick = { due = null; repeat = Repeat.NONE }) { Text("Clear") }
            }
            RepeatPicker(
                start = due ?: LocalDate.now(), repeat = repeat, customDays = customDays, interval = interval,
                onChange = { rep, days, iv ->
                    repeat = rep; customDays = days; interval = iv
                    if (rep != Repeat.NONE && due == null) due = LocalDate.now()
                },
            )
            Box {
                OutlinedButton(onClick = { listMenu = true }) { Text("List: " + (lists.firstOrNull { it.id == listId }?.name ?: "")) }
                DropdownMenu(listMenu, onDismissRequest = { listMenu = false }) {
                    lists.forEach { l -> DropdownMenuItem(text = { Text(l.name) }, onClick = { listId = l.id; listMenu = false }) }
                }
            }
            if (linked != null && linked.enabled) {
                AssistChip(
                    onClick = {},
                    label = { Text("Reminder " + dayLabel(linked.date) + " " + timeLabel(linked.minuteOfDay)) },
                    leadingIcon = { Icon(Icons.Default.Alarm, null, Modifier.size(18.dp)) },
                )
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        vm.saveTask(task.copy(title = title.trim(), detail = detail.trim().ifEmpty { null }, dueDate = due?.toEpochDay(), listId = listId, repeat = repeat, customDays = customDays, interval = interval))
                        onDismiss()
                    },
                ) { Text("Save") }
            }
        }
    }
    if (pickDue) DatePickDialog(due ?: LocalDate.now(), onDismiss = { pickDue = false }, onPick = { due = it })
}
