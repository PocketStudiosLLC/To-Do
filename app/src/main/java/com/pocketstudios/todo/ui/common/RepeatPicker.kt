package com.pocketstudios.todo.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pocketstudios.todo.data.Repeat
import com.pocketstudios.todo.reminders.Schedule
import java.time.LocalDate

private val DAYS = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * Repeat rule editor for reminders and tasks: a button (or chip) with the rule's name, plus the
 * extra controls for "Every X days" and "Custom days" when those are chosen.
 */
@Composable
fun RepeatPicker(
    start: LocalDate,
    repeat: Repeat,
    customDays: Int,
    interval: Int,
    onChange: (repeat: Repeat, customDays: Int, interval: Int) -> Unit,
    chip: Boolean = false,
) {
    var menu by remember { mutableStateOf(false) }
    val label = repeatLabel(repeat, customDays, interval, start)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            if (chip) {
                FilterChip(
                    selected = repeat != Repeat.NONE, onClick = { menu = true },
                    label = { Text(label.ifEmpty { "Repeat" }) },
                    leadingIcon = { Icon(Icons.Default.Repeat, null, Modifier.size(18.dp)) },
                )
            } else {
                OutlinedButton(onClick = { menu = true }) {
                    Icon(Icons.Default.Repeat, null, Modifier.size(18.dp)); Text(" " + label.ifEmpty { "Doesn't repeat" })
                }
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                Repeat.entries.forEach { rep ->
                    DropdownMenuItem(text = { Text(repeatOption(rep, start)) }, onClick = {
                        val days = if (rep == Repeat.CUSTOM && customDays == 0) Schedule.dayBit(start.dayOfWeek) else customDays
                        val iv = if (rep == Repeat.EVERY_N_DAYS && interval < 2) 2 else interval
                        onChange(rep, days, iv)
                        menu = false
                    })
                }
            }
        }
        if (repeat == Repeat.EVERY_N_DAYS) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Every", style = MaterialTheme.typography.bodyLarge)
                FilledTonalIconButton(onClick = { onChange(repeat, customDays, (interval - 1).coerceAtLeast(2)) }, enabled = interval > 2) {
                    Icon(Icons.Default.Remove, "Fewer days")
                }
                Text("$interval", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 32.dp))
                FilledTonalIconButton(onClick = { onChange(repeat, customDays, (interval + 1).coerceAtMost(365)) }) {
                    Icon(Icons.Default.Add, "More days")
                }
                Text("days", style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (repeat == Repeat.CUSTOM) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DAYS.forEachIndexed { i, d ->
                    val bit = 1 shl i
                    FilterChip(selected = customDays and bit != 0, onClick = { onChange(repeat, customDays xor bit, interval) }, label = { Text(d) })
                }
            }
        }
    }
}
