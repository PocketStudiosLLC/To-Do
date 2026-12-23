package com.pocketstudios.todo.ui.notes

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.ui.MainViewModel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop

@Composable
fun NoteEditor(vm: MainViewModel, noteId: Long, initialCategory: Long?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val id = rememberSaveable { mutableLongStateOf(noteId) }
    var loaded by rememberSaveable { mutableStateOf(noteId == 0L) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var pinned by rememberSaveable { mutableStateOf(false) }
    var categoryId by rememberSaveable { mutableStateOf(initialCategory) }
    var categoryMenu by remember { mutableStateOf(false) }
    val categories by vm.categories.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (noteId == 0L) titleFocus.requestFocus() }

    LaunchedEffect(Unit) {
        if (!loaded) {
            vm.loadNote(noteId)?.let { title = it.title; body = TextFieldValue(it.body); pinned = it.pinned; categoryId = it.categoryId }
            loaded = true
        }
    }
    // Autosave 500 ms after the last change (spec §4.4); no Save button.
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        snapshotFlow { listOf(title, body.text, pinned, categoryId) }.drop(1).debounce(500).collect { vm.autosaveNote(id, title, body.text, pinned, categoryId) }
    }
    val exit = { vm.finishNote(id, title, body.text, pinned, categoryId); onBack() }
    BackHandler(onBack = exit)

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete note?") },
            confirmButton = { TextButton(onClick = { vm.deleteNote(id.longValue); onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Category: set here, or by dragging the note onto a category in the list.
                    Box {
                        AssistChip(
                            onClick = { categoryMenu = true },
                            label = { Text(categories.firstOrNull { it.id == categoryId }?.name ?: "No category") },
                            leadingIcon = { Icon(Icons.Default.Folder, null, Modifier.size(18.dp)) },
                        )
                        DropdownMenu(categoryMenu, onDismissRequest = { categoryMenu = false }) {
                            DropdownMenuItem(text = { Text("No category") }, onClick = { categoryId = null; categoryMenu = false })
                            categories.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { categoryId = c.id; categoryMenu = false }) }
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = exit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { pinned = !pinned }) {
                        Icon(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (pinned) "Unpin" else "Pin")
                    }
                    IconButton(onClick = {
                        val text = listOf(title, body.text).filter { it.isNotBlank() }.joinToString("\n\n")
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
                    }) { Icon(Icons.Default.Share, "Share") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                },
            )
        },
    ) { pad ->
        val colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        )
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            TextField(
                title, { title = it }, placeholder = { Text("Title") }, colors = colors,
                textStyle = MaterialTheme.typography.headlineSmall, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().focusRequester(titleFocus),
            )
            TextField(
                body, { body = markdownLite(body, it) }, placeholder = { Text("Note  ·  start a line with - or [ ] for a list") },
                colors = colors, textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

private val PREFIXES = listOf("• ", "☐ ", "☑ ")

/**
 * Light list syntax (spec §4.4): "- " → "• ", "[ ] " → "☐ ", "[x] " → "☑ " at the start of a line.
 * Enter continues the list; Enter on an empty item ends it.
 */
internal fun markdownLite(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    if (new.text.length != old.text.length + 1 || !new.selection.collapsed) return new
    val cursor = new.selection.start
    if (cursor == 0) return new
    val typed = new.text[cursor - 1]
    val lineStart = new.text.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
    if (typed == ' ') {
        val rep = when (new.text.substring(lineStart, cursor)) {
            "- ", "* " -> "• "
            "[ ] ", "[] " -> "☐ "
            "[x] ", "[X] " -> "☑ "
            else -> return new
        }
        return TextFieldValue(new.text.replaceRange(lineStart, cursor, rep), TextRange(lineStart + rep.length))
    }
    if (typed == '\n') {
        val line = new.text.substring(lineStart, cursor - 1)
        val prefix = PREFIXES.firstOrNull { line.startsWith(it) } ?: return new
        if (line == prefix) { // empty item: end the list
            val text = new.text.removeRange(lineStart, cursor)
            return TextFieldValue(text, TextRange(lineStart))
        }
        val next = if (prefix == "☑ ") "☐ " else prefix
        return TextFieldValue(new.text.substring(0, cursor) + next + new.text.substring(cursor), TextRange(cursor + next.length))
    }
    return new
}
