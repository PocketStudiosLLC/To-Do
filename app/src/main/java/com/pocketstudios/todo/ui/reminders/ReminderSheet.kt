package com.pocketstudios.todo.ui.reminders

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import android.telephony.SmsMessage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketstudios.todo.BuildConfig
import com.pocketstudios.todo.data.Delivery
import com.pocketstudios.todo.data.Reminder
import com.pocketstudios.todo.data.ReminderType
import com.pocketstudios.todo.data.Repeat
import com.pocketstudios.todo.reminders.Sms
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.DatePickDialog
import com.pocketstudios.todo.ui.common.TimePickDialog
import com.pocketstudios.todo.ui.common.longDate
import com.pocketstudios.todo.ui.common.rememberNotificationPermission
import com.pocketstudios.todo.ui.common.RepeatPicker
import com.pocketstudios.todo.ui.common.timeLabel
import java.time.LocalDate

@Composable
fun ReminderSheet(vm: MainViewModel, initial: Reminder, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var r by remember { mutableStateOf(initial) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val isNew = initial.id == 0L
    val askNotifications = rememberNotificationPermission()
    val all by vm.reminders.collectAsStateWithLifecycle()
    val recent = all.filter { !it.recipientPhone.isNullOrBlank() }
        .sortedByDescending { it.lastFiredAt ?: it.id }
        .distinctBy { it.recipientPhone }
        .take(5)

    val smsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) r = r.copy(delivery = Delivery.CONFIRM)
    }
    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = res.data?.data ?: return@rememberLauncherForActivityResult
        ctx.contentResolver.query(
            uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME), null, null, null,
        )?.use { c -> if (c.moveToFirst()) r = r.copy(recipientPhone = c.getString(0), recipientName = c.getString(1)) }
    }

    val isMessage = r.type == ReminderType.MESSAGE
    val message = r.messageText ?: r.title
    val valid = r.title.isNotBlank() && (!isMessage || (!r.recipientPhone.isNullOrBlank() && message.isNotBlank()))

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)
                .imePadding().navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (isNew) "New reminder" else "Edit reminder", style = MaterialTheme.typography.titleLarge)

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !isMessage, onClick = { r = r.copy(type = ReminderType.NOTIFY) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Default.Notifications, null, Modifier.size(18.dp)) },
                ) { Text("Notify me") }
                SegmentedButton(
                    selected = isMessage, onClick = { r = r.copy(type = ReminderType.MESSAGE) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Default.Sms, null, Modifier.size(18.dp)) },
                ) { Text("Send message") }
            }

            OutlinedTextField(
                value = r.title,
                onValueChange = { v ->
                    // Message text follows the title until the user edits it separately.
                    val follow = r.messageText == null || r.messageText == r.title
                    r = r.copy(title = v, messageText = if (follow) null else r.messageText)
                },
                label = { Text(if (isMessage) "Reminder (e.g. Grab breakfast)" else "Remind me to…") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }) {
                    Icon(Icons.Default.Event, null, Modifier.size(18.dp)); Text(" " + longDate(LocalDate.ofEpochDay(r.date)))
                }
                OutlinedButton(onClick = { pickTime = true }) {
                    Icon(Icons.Default.Schedule, null, Modifier.size(18.dp)); Text(" " + timeLabel(r.minuteOfDay))
                }
            }
            RepeatPicker(
                start = LocalDate.ofEpochDay(r.date), repeat = r.repeat, customDays = r.customDays, interval = r.interval,
                onChange = { rep, days, iv -> r = r.copy(repeat = rep, customDays = days, interval = iv) },
            )

            if (isMessage) {
                Text("Send to", style = MaterialTheme.typography.labelLarge)
                if (recent.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { p ->
                            AssistChip(
                                onClick = { r = r.copy(recipientName = p.recipientName, recipientPhone = p.recipientPhone) },
                                label = { Text(p.recipientName?.takeIf { it.isNotBlank() } ?: p.recipientPhone.orEmpty()) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        r.recipientName.orEmpty(), { r = r.copy(recipientName = it) },
                        label = { Text("Name") }, placeholder = { Text("Wife") }, singleLine = true, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        r.recipientPhone.orEmpty(), { r = r.copy(recipientPhone = it) },
                        label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                    IconButton(onClick = { contactPicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }) {
                        Icon(Icons.Default.Contacts, "Pick contact")
                    }
                }
                val parts = remember(message) { runCatching { SmsMessage.calculateLength(message, false) }.getOrNull() }
                OutlinedTextField(
                    message, { r = r.copy(messageText = it) },
                    label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    supportingText = { Text("${message.length} characters" + (parts?.let { " · ${it[0]} SMS" } ?: "")) },
                )
                Text("Delivery", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = r.delivery == Delivery.AUTO, enabled = BuildConfig.SMS_AUTO,
                        onClick = {
                            r = r.copy(delivery = Delivery.AUTO)
                            if (!Sms.hasPermission(ctx)) smsPermission.launch(Manifest.permission.SEND_SMS)
                        },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Send automatically") }
                    SegmentedButton(
                        selected = r.delivery == Delivery.CONFIRM || !BuildConfig.SMS_AUTO,
                        onClick = { r = r.copy(delivery = Delivery.CONFIRM) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Ask me first") }
                }
                Text(
                    when {
                        !BuildConfig.SMS_AUTO -> "This version can't send texts by itself. At the set time you'll get a notification. Tap Send and your SMS app opens with the message ready."
                        r.delivery == Delivery.AUTO -> "The text is sent by itself at the set time. You'll get a notification once it's sent."
                        else -> "At the set time you'll get a notification with Send and Snooze buttons."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(Modifier.fillMaxWidth()) {
                if (!isNew) TextButton(onClick = { vm.deleteReminder(initial); onDismiss() }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                Button(enabled = valid, onClick = {
                    askNotifications()
                    val delivery = if (BuildConfig.SMS_AUTO) r.delivery else Delivery.CONFIRM
                    vm.saveReminder(
                        r.copy(
                            title = r.title.trim(),
                            messageText = if (isMessage) message.trim() else null,
                            recipientPhone = if (isMessage) r.recipientPhone?.trim() else null,
                            recipientName = if (isMessage) r.recipientName?.trim() else null,
                            delivery = delivery,
                        )
                    )
                    onDismiss()
                }) { Text(if (isNew) "Save" else "Update") }
            }
        }
    }
    if (pickDate) DatePickDialog(LocalDate.ofEpochDay(r.date), onDismiss = { pickDate = false }, onPick = { r = r.copy(date = it.toEpochDay()) })
    if (pickTime) TimePickDialog(r.minuteOfDay, onDismiss = { pickTime = false }, onPick = { r = r.copy(minuteOfDay = it) })
}
