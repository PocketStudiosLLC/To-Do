package com.pocketstudios.todo.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.ReminderType
import com.pocketstudios.todo.data.Task
import com.pocketstudios.todo.reminders.Notifier
import com.pocketstudios.todo.reminders.Schedule
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.longDate
import com.pocketstudios.todo.ui.common.repeatLabel
import com.pocketstudios.todo.ui.common.timeLabel
import com.pocketstudios.todo.ui.reminders.ReminderSheet
import com.pocketstudios.todo.ui.theme.MessageColor
import com.pocketstudios.todo.ui.todo.AddTaskSheet
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val START_PAGE = 1200

@Composable
fun CalendarScreen(vm: MainViewModel, onBack: () -> Unit) {
    val base = remember { YearMonth.now() }
    val pager = rememberPagerState(initialPage = START_PAGE) { START_PAGE * 2 }
    val scope = rememberCoroutineScope()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var addTaskOn by remember { mutableStateOf<LocalDate?>(null) }
    val month = base.plusMonths((pager.currentPage - START_PAGE).toLong())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calendar") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { scope.launch { pager.animateScrollToPage(START_PAGE) } }) { Text("Today") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) { Icon(Icons.Default.ChevronLeft, "Previous month") }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Icon(Icons.Default.ChevronRight, "Next month") }
            }
            val firstDow = WeekFields.of(Locale.getDefault()).firstDayOfWeek
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                (0 until 7).forEach { i ->
                    Text(
                        firstDow.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                }
            }
            HorizontalPager(pager, verticalAlignment = Alignment.Top) { page ->
                MonthGrid(base.plusMonths((page - START_PAGE).toLong()), reminders, tasks, onDay = { selected = it })
            }
            Legend()
        }
    }

    selected?.let { day ->
        DaySheet(
            vm, day, reminders, tasks,
            onDismiss = { selected = null },
            onEditReminder = { selected = null; editingReminder = it },
            onAddReminder = { selected = null; editingReminder = vm.newReminder(day) },
            onAddTask = { selected = null; addTaskOn = day },
        )
    }
    editingReminder?.let { ReminderSheet(vm, it, onDismiss = { editingReminder = null }) }
    addTaskOn?.let { day ->
        val s by vm.settings.collectAsStateWithLifecycle()
        val lists by vm.lists.collectAsStateWithLifecycle()
        val listId = lists.firstOrNull { it.id == s.lastListId }?.id ?: lists.firstOrNull()?.id
        if (listId != null) AddTaskSheet(vm, listId, onDismiss = { addTaskOn = null }, fixedDue = day)
    }
}

/** One thing shown in a day box: a reminder, a message, or a task. */
private data class Entry(val label: String, val color: Color, val sort: Int)

private fun entriesFor(d: LocalDate, reminders: List<Reminder>, tasks: List<Task>, taskColor: Color, reminderColor: Color): List<Entry> {
    val epoch = d.toEpochDay()
    val rs = reminders.filter { Schedule.occursOn(it, d) }.map {
        Entry(it.title, if (it.type == ReminderType.MESSAGE) MessageColor else reminderColor, it.minuteOfDay)
    }
    val ts = tasks.filter { (it.completedAt == null && it.dueDate == epoch) || Schedule.taskRecursOn(it, d) }
        .map { Entry(it.title, taskColor, 24 * 60) }
    return (rs + ts).sortedBy { it.sort }
}

@Composable
private fun MonthGrid(month: YearMonth, reminders: List<Reminder>, tasks: List<Task>, onDay: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val firstDow = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val offset = (month.atDay(1).dayOfWeek.value - firstDow.value + 7) % 7
    val rows = (offset + month.lengthOfMonth() + 6) / 7
    val line = MaterialTheme.colorScheme.outlineVariant
    val reminderColor = MaterialTheme.colorScheme.primary
    val gray = MaterialTheme.colorScheme.surfaceContainerLowest
    Column(Modifier.padding(horizontal = 8.dp)) {
        for (week in 0 until rows) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                for (dow in 0 until 7) {
                    val dayNum = week * 7 + dow - offset + 1
                    when {
                        // After the last day: nothing, so the month just ends.
                        dayNum > month.lengthOfMonth() -> Spacer(Modifier.weight(1f))
                        // Before the 1st: an empty gray box.
                        dayNum < 1 -> Box(Modifier.weight(1f).heightIn(min = 96.dp).fillMaxHeight().border(BorderStroke(0.5.dp, line)).background(gray))
                        else -> {
                            val d = month.atDay(dayNum)
                            val past = d.isBefore(today)
                            // Past days are grayed like the empty ones, but still open their day sheet.
                            Box(
                                Modifier.weight(1f).heightIn(min = 96.dp).fillMaxHeight()
                                    .border(BorderStroke(0.5.dp, line))
                                    .then(if (past) Modifier.background(gray) else Modifier)
                                    .clickable { onDay(d) },
                            ) {
                                DayBox(d, d == today, entriesFor(d, reminders, tasks, Color.Gray, reminderColor), dimmed = past)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayBox(d: LocalDate, isToday: Boolean, entries: List<Entry>, dimmed: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().padding(2.dp).alpha(if (dimmed) 0.45f else 1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(
            Modifier.padding(start = 2.dp, top = 2.dp).size(22.dp).clip(CircleShape)
                .then(if (isToday) Modifier.background(primary) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${d.dayOfMonth}", style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isToday) FontWeight.Bold else null,
                color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
        val max = 3
        entries.take(if (entries.size > max) max - 1 else max).forEach { e ->
            Text(
                e.label, maxLines = 1, overflow = TextOverflow.Clip, fontSize = 9.sp, lineHeight = 11.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(e.color.copy(alpha = 0.3f)).padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
        if (entries.size > max) {
            Text("+${entries.size - (max - 1)} more", fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 3.dp))
        }
    }
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(16.dp)) {
        LegendItem(MaterialTheme.colorScheme.primary, "Reminder")
        LegendItem(MessageColor, "Message")
        LegendItem(Color.Gray, "Task due")
    }
}

@Composable
private fun LegendItem(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(c.copy(alpha = 0.6f)))
        Text(" $label", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DaySheet(
    vm: MainViewModel,
    day: LocalDate,
    reminders: List<Reminder>,
    tasks: List<Task>,
    onDismiss: () -> Unit,
    onEditReminder: (Reminder) -> Unit,
    onAddReminder: () -> Unit,
    onAddTask: () -> Unit,
) {
    val lists by vm.lists.collectAsStateWithLifecycle()
    val dayReminders = reminders.filter { Schedule.occursOn(it, day) }.sortedBy { it.minuteOfDay }
    val dayTasks = tasks.filter { it.dueDate == day.toEpochDay() }.sortedBy { it.completedAt != null }
    val repeating = tasks.filter { Schedule.taskRecursOn(it, day) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(longDate(day), style = MaterialTheme.typography.titleLarge)
            if (dayReminders.isEmpty() && dayTasks.isEmpty()) {
                Text("Nothing planned.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            dayReminders.forEach { r ->
                Surface(onClick = { onEditReminder(r) }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Icon(
                            if (r.type == ReminderType.MESSAGE) Icons.Default.Sms else Icons.Default.Notifications, null,
                            tint = if (r.type == ReminderType.MESSAGE) MessageColor else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(timeLabel(r.minuteOfDay), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(12.dp))
                        Text(if (r.type == ReminderType.MESSAGE) "${r.title} → ${Notifier.who(r)}" else r.title, modifier = Modifier.weight(1f))
                    }
                }
            }
            dayTasks.forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = t.completedAt != null, onCheckedChange = { vm.setDone(t.id, it) })
                    Column(Modifier.weight(1f)) {
                        Text(t.title)
                        Text(lists.firstOrNull { it.id == t.listId }?.name.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            repeating.forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp)) {
                    Icon(Icons.Default.Repeat, "Repeats", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title)
                        Text(
                            repeatLabel(t.repeat, t.customDays, t.interval, LocalDate.ofEpochDay(t.dueDate ?: 0)) + " · " +
                                (lists.firstOrNull { it.id == t.listId }?.name.orEmpty()),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // Same size, same color. Either one can be set to repeat from this day.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = onAddReminder, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Text(" Reminder", maxLines = 1)
                }
                Button(onClick = onAddTask, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Text(" Task", maxLines = 1)
                }
            }
        }
    }
}
