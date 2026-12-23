package com.pocketstudios.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.TaskList
import com.pocketstudios.todo.ui.calendar.CalendarScreen
import com.pocketstudios.todo.ui.notes.NoteEditor
import com.pocketstudios.todo.ui.notes.NotesScreen
import com.pocketstudios.todo.ui.reminders.ReminderSheet
import com.pocketstudios.todo.ui.settings.SettingsScreen
import com.pocketstudios.todo.ui.todo.AddTaskSheet
import com.pocketstudios.todo.ui.todo.TodoScreen
import java.time.LocalDate

data class LaunchRequest(val tab: Int, val listId: Long, val addTask: Boolean, val nonce: Long)

enum class Tab(val label: String, val icon: ImageVector) {
    TODO("To-Do", Icons.Default.TaskAlt),
    NOTES("Notes", Icons.Default.EditNote),
}

@Composable
fun AppRoot(vm: MainViewModel, launch: MutableState<LaunchRequest?>) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                vm, launch,
                onCalendar = { nav.navigate("calendar") },
                onSettings = { nav.navigate("settings") },
                onOpenNote = { id, cat -> nav.navigate("note/$id?cat=${cat ?: -1}") },
            )
        }
        composable("calendar") { CalendarScreen(vm, onBack = { nav.popBackStack() }) }
        composable("settings") { SettingsScreen(vm, onBack = { nav.popBackStack() }) }
        composable(
            "note/{id}?cat={cat}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("cat") { type = NavType.LongType; defaultValue = -1L },
            ),
        ) { entry ->
            NoteEditor(
                vm, entry.arguments?.getLong("id") ?: 0L,
                initialCategory = entry.arguments?.getLong("cat")?.takeIf { it > 0 },
                onBack = { nav.popBackStack() },
            )
        }
    }
}

@Composable
private fun HomeScreen(
    vm: MainViewModel,
    launch: MutableState<LaunchRequest?>,
    onCalendar: () -> Unit,
    onSettings: () -> Unit,
    onOpenNote: (Long, Long?) -> Unit,
) {
    // The tabs are pages: swipe left for Notes, right to go back to To-Do.
    val pager = rememberPagerState { Tab.entries.size }
    val tab = Tab.entries[pager.currentPage]
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val currentList = lists.firstOrNull { it.id == settings.lastListId } ?: lists.firstOrNull()
    var showAddTask by rememberSaveable { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var fabOpen by rememberSaveable { mutableStateOf(false) }

    fun goTo(t: Tab) { scope.launch { pager.animateScrollToPage(t.ordinal) } }

    LaunchedEffect(tab) { if (tab != Tab.TODO) fabOpen = false }
    LaunchedEffect(launch.value?.nonce) {
        val r = launch.value ?: return@LaunchedEffect
        launch.value = null // handle once, not again when coming back from another screen
        if (r.tab in Tab.entries.indices) pager.scrollToPage(r.tab)
        if (r.listId > 0) { pager.scrollToPage(Tab.TODO.ordinal); vm.selectList(r.listId) }
        if (r.addTask) { pager.scrollToPage(Tab.TODO.ordinal); showAddTask = true }
    }
    BackHandler(enabled = fabOpen) { fabOpen = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    when (tab) {
                        Tab.TODO -> ListTitle(lists, currentList, onSelect = vm::selectList)
                        Tab.NOTES -> Text("Notes")
                    }
                },
                actions = {
                    if (tab == Tab.NOTES) {
                        IconButton(onClick = { vm.updateSettings { it.copy(notesGrid = !it.notesGrid) } }) {
                            Icon(if (settings.notesGrid) Icons.Default.ViewAgenda else Icons.Default.GridView, "Toggle layout")
                        }
                    }
                    IconButton(onClick = onCalendar) { Icon(Icons.Default.CalendarMonth, "Calendar") }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it, onClick = { goTo(it) },
                        icon = { Icon(it.icon, null) }, label = { Text(it.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            // To-Do: + opens "To-Do" or "Reminder". Notes: + starts a new note right away.
            if (tab == Tab.TODO) {
                AddMenu(
                    open = fabOpen,
                    onToggle = { fabOpen = !fabOpen },
                    onTask = { fabOpen = false; showAddTask = true },
                    onReminder = { fabOpen = false; editingReminder = vm.newReminder(LocalDate.now()) },
                )
            } else {
                FloatingActionButton(onClick = { onOpenNote(0, null) }) { Icon(Icons.Default.Add, "New note") }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            HorizontalPager(pager, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                when (Tab.entries[page]) {
                    Tab.TODO -> currentList?.let { TodoScreen(vm, it, lists, settings, snackbar, onEditReminder = { r -> editingReminder = r }) }
                    Tab.NOTES -> NotesScreen(vm, settings.notesGrid, onOpen = onOpenNote)
                }
            }
            AnimatedVisibility(fabOpen, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { fabOpen = false }
                )
            }
        }
    }

    if (showAddTask && currentList != null) AddTaskSheet(vm, currentList.id, onDismiss = { showAddTask = false })
    editingReminder?.let { ReminderSheet(vm, it, onDismiss = { editingReminder = null }) }
}

/** The + button on To-Do: opens "To-Do" and "Reminder". */
@Composable
private fun AddMenu(open: Boolean, onToggle: () -> Unit, onTask: () -> Unit, onReminder: () -> Unit) {
    val rotation by animateFloatAsState(if (open) 45f else 0f, label = "fab")
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnimatedVisibility(open, enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom), exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AddMenuItem("Reminder", Icons.Default.Alarm, onReminder)
                AddMenuItem("To-Do", Icons.Default.TaskAlt, onTask)
            }
        }
        FloatingActionButton(onClick = onToggle) {
            Icon(Icons.Default.Add, if (open) "Close" else "Add", Modifier.rotate(rotation))
        }
    }
}

@Composable
private fun AddMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(end = 4.dp)) {
        Surface(onClick = onClick, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 2.dp) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        SmallFloatingActionButton(onClick = onClick, containerColor = MaterialTheme.colorScheme.primaryContainer) { Icon(icon, label) }
    }
}

@Composable
private fun ListTitle(lists: List<TaskList>, current: TaskList?, onSelect: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    current?.name ?: "To-Do", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(Icons.Default.ArrowDropDown, "Switch list")
            }
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            lists.forEach { l ->
                DropdownMenuItem(text = { Text(l.name) }, onClick = { onSelect(l.id); open = false })
            }
        }
    }
}
