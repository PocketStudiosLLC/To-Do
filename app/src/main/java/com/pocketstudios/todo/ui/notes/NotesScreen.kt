package com.pocketstudios.todo.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.data.Note
import com.pocketstudios.todo.data.NoteCategory
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.TextInputDialog
import com.pocketstudios.todo.ui.common.editedLabel
import kotlin.math.roundToInt

/** Category filter: null = all notes. */
private const val ALL = -1L

/**
 * Notes with categories. Long-press a note and drag it onto a category chip to file it there
 * ("All" removes its category). [onOpen] gets the note id (0 = new) and the category to start in.
 */
@Composable
fun NotesScreen(vm: MainViewModel, grid: Boolean, onOpen: (Long, Long?) -> Unit) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ALL) }
    if (filter != ALL && categories.none { it.id == filter }) filter = ALL
    val shown = notes.filter {
        (filter == ALL || it.categoryId == filter) &&
            (query.isBlank() || it.title.contains(query, true) || it.body.contains(query, true))
    }
    val haptics = LocalHapticFeedback.current

    // Drag and drop state, in root coordinates.
    var dragging by remember { mutableStateOf<Note?>(null) }
    var pointer by remember { mutableStateOf(Offset.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val chipBounds = remember { mutableStateMapOf<Long, Rect>() }
    val hovered = if (dragging != null) chipBounds.entries.firstOrNull { it.value.contains(pointer) }?.key else null

    var creating by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf<NoteCategory?>(null) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                query, { query = it },
                placeholder = { Text("Search notes") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true, shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "all") {
                    CategoryChip(
                        "All", count = notes.size, selected = filter == ALL, highlighted = hovered == ALL,
                        onClick = { filter = ALL }, onLongClick = null,
                        modifier = Modifier.onGloballyPositioned { chipBounds[ALL] = it.boundsInRoot() },
                    )
                }
                items(categories, key = { it.id }) { c ->
                    CategoryChip(
                        c.name, count = notes.count { it.categoryId == c.id }, selected = filter == c.id, highlighted = hovered == c.id,
                        onClick = { filter = c.id }, onLongClick = { managing = c },
                        modifier = Modifier.onGloballyPositioned { chipBounds[c.id] = it.boundsInRoot() },
                    )
                }
                item(key = "new") {
                    Surface(
                        shape = RoundedCornerShape(8.dp), color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.combinedClickable(onClick = { creating = true }),
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                            Text("Category", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
            if (categories.isNotEmpty() && notes.isNotEmpty()) {
                Text(
                    if (dragging != null) "Drop on a category · \"All\" removes its category" else "Long-press a note and drag it onto a category",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (shown.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.EditNote, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    Spacer(Modifier.size(16.dp))
                    Text(
                        when {
                            notes.isEmpty() -> "No notes yet. Tap + to write one."
                            query.isNotBlank() -> "No notes match \"$query\"."
                            else -> "No notes in this category yet."
                        },
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(if (grid) 2 else 1),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalItemSpacing = 8.dp,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(shown, key = { it.id }) { n ->
                        var cardOrigin by remember { mutableStateOf(Offset.Zero) }
                        NoteCard(
                            n, categories.firstOrNull { it.id == n.categoryId }?.name, grid,
                            lifted = dragging?.id == n.id,
                            onClick = { onOpen(n.id, null) },
                            modifier = Modifier.animateItem()
                                .onGloballyPositioned { cardOrigin = it.positionInRoot() }
                                .pointerInput(n.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { at ->
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragging = n; pointer = cardOrigin + at
                                        },
                                        onDrag = { change, amount -> change.consume(); pointer += amount },
                                        onDragEnd = {
                                            val target = chipBounds.entries.firstOrNull { it.value.contains(pointer) }?.key
                                            if (target != null) vm.setNoteCategory(n.id, if (target == ALL) null else target)
                                            dragging = null
                                        },
                                        onDragCancel = { dragging = null },
                                    )
                                },
                        )
                    }
                }
            }
        }

        // The note being dragged follows the finger.
        dragging?.let { n ->
            Surface(
                shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 8.dp,
                modifier = Modifier
                    .offset { IntOffset((pointer.x - rootOrigin.x - 40.dp.toPx()).roundToInt(), (pointer.y - rootOrigin.y - 56.dp.toPx()).roundToInt()) }
                    .widthIn(max = 200.dp),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EditNote, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        " " + n.title.ifBlank { "Untitled" }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (creating) TextInputDialog("New category", confirm = "Create", onDismiss = { creating = false }, onConfirm = vm::addCategory)
    managing?.let { c -> ManageCategoryDialog(c, onDismiss = { managing = null }, onRename = { vm.renameCategory(c, it) }, onDelete = { vm.deleteCategory(c) }) }
}

@Composable
private fun CategoryChip(
    name: String,
    count: Int,
    selected: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = shape,
        color = when {
            highlighted -> scheme.primary
            selected -> scheme.secondaryContainer
            else -> Color.Transparent
        },
        border = if (selected || highlighted) null else BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val fg = when {
                highlighted -> scheme.onPrimary
                selected -> scheme.onSecondaryContainer
                else -> scheme.onSurface
            }
            if (onLongClick != null) Icon(Icons.Default.Folder, null, Modifier.size(16.dp), tint = fg)
            Text(" $name", style = MaterialTheme.typography.labelLarge, color = fg)
            Text(" $count", style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun ManageCategoryDialog(c: NoteCategory, onDismiss: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Delete \"${c.name}\"?") },
            text = { Text("Its notes are kept and move to no category.") },
            confirmButton = { TextButton(onClick = { onDelete(); onDismiss() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
        return
    }
    TextInputDialog(
        "Edit category", initial = c.name, onDismiss = onDismiss, onConfirm = onRename,
        extra = { TextButton(onClick = { confirmDelete = true }) { Text("Delete category", color = MaterialTheme.colorScheme.error) } },
    )
}

@Composable
private fun NoteCard(note: Note, category: String?, grid: Boolean, lifted: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(12.dp),
        color = if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    note.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (note.pinned) Icon(Icons.Default.PushPin, "Pinned", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
            if (note.body.isNotBlank()) {
                Text(
                    note.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (grid) 8 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                )
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (category != null) {
                    Icon(Icons.Default.Folder, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(" $category  ·  ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Text("Edited " + editedLabel(note.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
