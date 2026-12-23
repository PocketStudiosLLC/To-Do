package com.pocketstudios.todo.ui.todo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.data.AppSettings
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.Repeat
import com.pocketstudios.todo.data.Task
import com.pocketstudios.todo.data.TaskList
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.TextInputDialog
import com.pocketstudios.todo.ui.reminders.ReminderRow
import com.pocketstudios.todo.ui.common.dayLabel
import com.pocketstudios.todo.ui.common.repeatLabel
import com.pocketstudios.todo.ui.theme.ThemeColor
import com.pocketstudios.todo.ui.theme.swatchColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val CHECK_BEAT_MS = 350L
private const val COLLAPSE_MS = 280

@Composable
fun TodoScreen(
    vm: MainViewModel,
    list: TaskList,
    lists: List<TaskList>,
    settings: AppSettings,
    snackbar: SnackbarHostState,
    onEditReminder: (Reminder) -> Unit,
) {
    val all by vm.tasks.collectAsStateWithLifecycle()
    val tasks = all.filter { it.listId == list.id }
    val today = LocalDate.now().toEpochDay()
    // Today (and overdue) first, then upcoming dates, then tasks with no deadline below a divider.
    val open = tasks.filter { it.completedAt == null }
    val dueNow = open.filter { it.dueDate != null && it.dueDate <= today }.sortedWith(compareBy({ it.dueDate }, { it.position }))
    val upcoming = open.filter { it.dueDate != null && it.dueDate > today }.sortedWith(compareBy({ it.dueDate }, { it.position }))
    val noDeadline = open.filter { it.dueDate == null }.sortedBy { it.position }
    val active = dueNow + upcoming + noDeadline

    // Reminders live in the same list (they aren't tied to a list, so every list shows them).
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val lastLog = remember(logs) { logs.groupBy { it.reminderId }.mapValues { it.value.first() } }
    val monthAgo = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
    val remindersNow = reminders.filter { it.enabled && it.date <= today }.sortedWith(compareBy({ it.date }, { it.minuteOfDay }))
    val remindersLater = reminders.filter { it.enabled && it.date > today }
    val pastReminders = reminders.filter { !it.enabled && (it.lastFiredAt ?: 0) > monthAgo }.sortedByDescending { it.lastFiredAt }
    var pastOpen by rememberSaveable { mutableStateOf(false) }

    val todayRows: List<ListRow> = remindersNow.map { ListRow.R(it) } + dueNow.map { ListRow.T(it) }
    // Upcoming: by date, and within a day reminders (by time) before tasks.
    val upcomingRows: List<ListRow> = (remindersLater.map { ListRow.R(it) } + upcoming.map { ListRow.T(it) })
        .sortedWith(compareBy({ it.date }, { it.order }))
    val noDeadlineRows: List<ListRow> = noDeadline.map { ListRow.T(it) }
    val completed = tasks.filter { it.completedAt != null }.sortedByDescending { it.completedAt }
    val scope = rememberCoroutineScope()

    // Checked but not yet moved (the ~350 ms "undo by tapping again" beat), and tiles mid-collapse.
    val pending = remember { mutableStateMapOf<Long, Job>() }
    val collapsing = remember { mutableStateListOf<Long>() }
    LaunchedEffect(active.map { it.id }) {
        val ids = active.map { it.id }.toSet()
        collapsing.retainAll { it in ids }
        pending.keys.filter { it !in ids }.forEach { pending.remove(it) }
    }
    var editing by remember { mutableStateOf<Task?>(null) }

    fun deleteWithUndo(t: Task) {
        vm.deleteTask(t)
        scope.launch {
            if (snackbar.showSnackbar("Task deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.restoreTask(t)
        }
    }

    fun deleteReminderWithUndo(r: Reminder) {
        vm.deleteReminder(r)
        scope.launch {
            if (snackbar.showSnackbar("Reminder deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.restoreReminder(r)
        }
    }

    fun complete(t: Task) {
        pending[t.id] = scope.launch {
            delay(CHECK_BEAT_MS)
            collapsing.add(t.id)          // tile shrinks and slides up…
            delay(COLLAPSE_MS.toLong())
            vm.setDone(t.id, true)        // …into the Completed group at the top.
            snackbar.currentSnackbarData?.dismiss()
            scope.launch {
                if (snackbar.showSnackbar("Task completed", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.setDone(t.id, false)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ListChips(vm, lists, list)
        if (tasks.isEmpty() && reminders.isEmpty()) {
            EmptyState()
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (completed.isNotEmpty()) {
                    item(key = "completed-header") {
                        CompletedHeader(
                            count = completed.size,
                            expanded = settings.completedExpanded,
                            onToggle = { vm.updateSettings { it.copy(completedExpanded = !it.completedExpanded) } },
                            onClear = { vm.clearCompleted(list.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (settings.completedExpanded) {
                        items(completed, key = { "t-${it.id}" }) { t ->
                            TaskTile(
                                t, today, checked = true, done = true, visible = true,
                                onCheck = { vm.setDone(t.id, false) },
                                onClick = { editing = t },
                                onDelete = { deleteWithUndo(t) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
                val sections = listOf("Today" to todayRows, "Upcoming" to upcomingRows, "No deadline" to noDeadlineRows)
                    .filter { it.second.isNotEmpty() }
                sections.forEachIndexed { index, (title, rows) ->
                    // Headers only when there's more than one kind; "No deadline" always gets its divider line.
                    if (sections.size > 1) {
                        item(key = "section-$title") {
                            SectionHeader(title, rows.size, divider = index > 0, modifier = Modifier.animateItem())
                        }
                    }
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is ListRow.T -> {
                                val t = row.task
                                TaskTile(
                                    t, today, checked = t.id in pending, done = false, visible = t.id !in collapsing,
                                    onCheck = {
                                        val job = pending.remove(t.id)
                                        if (job != null) { job.cancel(); collapsing.remove(t.id) } else complete(t)
                                    },
                                    onClick = { editing = t },
                                    onDelete = { deleteWithUndo(t) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                            is ListRow.R -> ReminderRow(
                                row.reminder, lastLog[row.reminder.id],
                                onClick = { onEditReminder(row.reminder) },
                                onDelete = { deleteReminderWithUndo(row.reminder) },
                                onRetry = { l -> vm.retry(row.reminder, l) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
                if (pastReminders.isNotEmpty()) {
                    item(key = "past-header") {
                        Surface(onClick = { pastOpen = !pastOpen }, color = Color.Transparent, modifier = Modifier.fillMaxWidth().animateItem()) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(bottom = 8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ExpandMore, null, Modifier.rotate(if (pastOpen) 0f else -90f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Past reminders", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("  ${pastReminders.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if (pastOpen) items(pastReminders, key = { "r-${it.id}" }) { r ->
                        ReminderRow(
                            r, lastLog[r.id], onClick = { onEditReminder(r) }, onDelete = { deleteReminderWithUndo(r) },
                            onRetry = { l -> vm.retry(r, l) }, modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    editing?.let { t ->
        EditTaskSheet(vm, t, lists, onDismiss = { editing = null }, onDelete = { deleteWithUndo(t); editing = null })
    }
}

/** A row in the merged To-Do list: a task or a reminder. */
private sealed interface ListRow {
    val key: String
    val date: Long
    val order: Int
    data class T(val task: Task) : ListRow {
        override val key = "t-${task.id}"
        override val date = task.dueDate ?: Long.MAX_VALUE
        override val order = 24 * 60 + task.position
    }
    data class R(val reminder: Reminder) : ListRow {
        override val key = "r-${reminder.id}"
        override val date = reminder.date
        override val order = reminder.minuteOfDay
    }
}

@Composable
private fun SectionHeader(title: String, count: Int, divider: Boolean, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(top = if (divider) 4.dp else 0.dp)) {
        if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(bottom = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("  $count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CompletedHeader(count: Int, expanded: Boolean, onToggle: () -> Unit, onClear: () -> Unit, modifier: Modifier) {
    val rotation by animateFloatAsState(if (expanded) 0f else -90f, label = "chevron")
    var menu by remember { mutableStateOf(false) }
    Surface(onClick = onToggle, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
            Icon(Icons.Default.ExpandMore, null, Modifier.rotate(rotation), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text("Completed", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            // The count slides up as each task lands in the group.
            AnimatedContent(count, transitionSpec = { slideInVertically { it } togetherWith slideOutVertically { -it } }, label = "count") {
                Text("($it)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Completed options") }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Clear completed now") }, onClick = { onClear(); menu = false })
                }
            }
        }
    }
}

@Composable
private fun TaskTile(
    task: Task,
    today: Long,
    checked: Boolean,
    done: Boolean,
    visible: Boolean,
    onCheck: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    AnimatedVisibility(
        visible = visible,
        exit = shrinkVertically(tween(COLLAPSE_MS), shrinkTowards = Alignment.Top) +
            slideOutVertically(tween(COLLAPSE_MS)) { -it / 2 } + fadeOut(tween(COLLAPSE_MS)),
        modifier = modifier,
    ) {
        // Horizontal swipes change tabs, so actions live in a long-press menu.
        Box {
            Surface(
                shape = shape,
                color = if (done) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().clip(shape).combinedClickable(onClick = onClick, onLongClick = { menu = true }),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 16.dp)) {
                    Checkbox(checked = checked, onCheckedChange = { onCheck() })
                    Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                        Text(
                            task.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge.copy(textDecoration = if (checked) TextDecoration.LineThrough else null),
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        val due = task.dueDate
                        val repeatText = due?.let { repeatLabel(task.repeat, task.customDays, task.interval, LocalDate.ofEpochDay(it)) }.orEmpty()
                        val parts = listOfNotNull(task.detail?.takeIf { it.isNotBlank() }, due?.let { dayLabel(it) }, repeatText.ifEmpty { null }?.takeIf { !done })
                        if (parts.isNotEmpty()) {
                            val overdue = due != null && due < today && !done
                            Text(
                                parts.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (task.repeat != Repeat.NONE && !done) {
                        Icon(Icons.Default.Repeat, "Repeats", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (task.reminderId != null && !done) {
                        Icon(Icons.Default.Alarm, "Has reminder", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; onClick() })
                DropdownMenuItem(
                    text = { Text(if (done) "Mark not done" else "Mark done") },
                    leadingIcon = { Icon(Icons.Default.TaskAlt, null) },
                    onClick = { menu = false; onCheck() },
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.TaskAlt, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        Spacer(Modifier.size(16.dp))
        Text("Nothing to do.", style = MaterialTheme.typography.titleMedium)
        Text("Tap + to add a task.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- List chips ----

@Composable
private fun ListChips(vm: MainViewModel, lists: List<TaskList>, current: TaskList) {
    var creating by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf<TaskList?>(null) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(lists, key = { it.id }) { l ->
            ListChip(l, selected = l.id == current.id, onClick = { vm.selectList(l.id) }, onLongClick = { managing = l })
        }
        item(key = "new") {
            Surface(
                shape = RoundedCornerShape(8.dp), color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = { creating = true }),
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Text("New list", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
    if (creating) TextInputDialog("New list", confirm = "Create", onDismiss = { creating = false }, onConfirm = vm::addList)
    managing?.let { ManageListDialog(vm, it, canDelete = lists.size > 1, onDismiss = { managing = null }) }
}

@Composable
private fun ListChip(list: TaskList, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clip(shape).combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            list.color?.let { c ->
                runCatching { ThemeColor.valueOf(c) }.getOrNull()?.let {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(swatchColor(it)))
                    Spacer(Modifier.width(6.dp))
                }
            }
            Text(
                list.name, style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ManageListDialog(vm: MainViewModel, list: TaskList, canDelete: Boolean, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(list.name) }
    var color by remember { mutableStateOf(list.color) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${list.name}\"?") },
            text = { Text("All tasks in this list will be deleted too.") },
            confirmButton = { TextButton(onClick = { vm.deleteList(list); onDismiss() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Color", style = MaterialTheme.typography.labelLarge)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorDot(null, selected = color == null) { color = null }
                    ThemeColor.entries.forEach { c -> ColorDot(swatchColor(c), selected = color == c.name) { color = c.name } }
                }
                if (canDelete) TextButton(onClick = { confirmDelete = true }) { Text("Delete list", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { vm.updateList(list.copy(name = name.trim(), color = color)); onDismiss() }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ColorDot(color: Color?, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape)
            .background(color ?: MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (selected) Modifier.background(Color.Transparent) else Modifier)
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(if (color == null) MaterialTheme.colorScheme.onSurface else Color.White))
    }
}
