package com.pocketstudios.todo.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pocketstudios.todo.BuildConfig
import com.pocketstudios.todo.data.Delivery
import com.pocketstudios.todo.reminders.Alarms
import com.pocketstudios.todo.reminders.Sms
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.common.TimePickDialog
import com.pocketstudios.todo.ui.common.rememberNotificationPermission
import com.pocketstudios.todo.ui.common.timeLabel
import com.pocketstudios.todo.ui.theme.ThemeColor
import com.pocketstudios.todo.ui.theme.ThemeMode
import com.pocketstudios.todo.ui.theme.swatchColor
import com.pocketstudios.todo.ui.todo.ColorDot

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var pickSummaryTime by remember { mutableStateOf(false) }
    var signature by remember(s.signature) { mutableStateOf(s.signature) }
    val askNotifications = rememberNotificationPermission()
    // Re-check permissions when coming back from system settings.
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { refresh++ } }
    val smsGranted = remember(refresh) { Sms.hasPermission(ctx) }
    val exactOk = remember(refresh) { Alarms.canExact(ctx) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Section("Appearance")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                ThemeMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = s.themeMode == m, onClick = { vm.updateSettings { it.copy(themeMode = m) } },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(if (m == ThemeMode.DARK) "Dark" else "Light") }
                }
            }
            // Background: the solid one for the mode above, or Transparent: the phone's wallpaper (as in Gym).
            Text("Background", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                listOf(false to if (s.themeMode == ThemeMode.DARK) "Dark background" else "Light background", true to "Transparent")
                    .forEachIndexed { i, (wallpaper, label) ->
                        SegmentedButton(
                            selected = s.wallpaper == wallpaper, onClick = { vm.updateSettings { it.copy(wallpaper = wallpaper) } },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(label, maxLines = 1) }
                    }
            }
            if (s.wallpaper) {
                Text(
                    "Shows your phone's wallpaper behind the app.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                )
            }
            Text("Accent color · ${s.themeColor.label}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                ThemeColor.entries.forEach { c ->
                    ColorDot(swatchColor(c), selected = s.themeColor == c) { vm.updateSettings { it.copy(themeColor = c) } }
                }
            }

            Section("To-Do")
            ListItem(
                headlineContent = { Text("Completed tasks clear at midnight") },
                supportingContent = { Text("Long-press a list chip to rename, recolor or delete a list") },
                trailingContent = { TextButton(onClick = vm::clearAllCompleted) { Text("Clear now") } },
            )

            Section("Messages")
            if (BuildConfig.SMS_AUTO) {
                Text("Default delivery", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SegmentedButton(
                        selected = s.defaultDelivery == Delivery.AUTO, onClick = { vm.updateSettings { it.copy(defaultDelivery = Delivery.AUTO) } },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Send automatically") }
                    SegmentedButton(
                        selected = s.defaultDelivery == Delivery.CONFIRM, onClick = { vm.updateSettings { it.copy(defaultDelivery = Delivery.CONFIRM) } },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Ask me first") }
                }
                if (!smsGranted) {
                    ListItem(
                        headlineContent = { Text("SMS permission not granted") },
                        supportingContent = { Text("Without it, message reminders ask you to tap Send.") },
                        trailingContent = { TextButton(onClick = { smsLauncher.launch(Manifest.permission.SEND_SMS) }) { Text("Grant") } },
                    )
                }
            } else {
                ListItem(
                    headlineContent = { Text("Tap to send") },
                    supportingContent = { Text("This version can't send texts by itself. At the set time you'll get a notification with a Send button.") },
                )
            }
            OutlinedTextField(
                signature, { signature = it; vm.updateSettings { s -> s.copy(signature = it) } },
                label = { Text("Signature (optional)") }, placeholder = { Text("— sent by To-Do") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Section("Daily summary")
            ListItem(
                headlineContent = { Text("Morning summary") },
                supportingContent = { Text("\"4 to-dos (1 overdue) and 2 reminders today\"") },
                trailingContent = {
                    Switch(s.summaryEnabled, { v -> if (v) askNotifications(); vm.updateSettings { it.copy(summaryEnabled = v) } })
                },
            )
            if (s.summaryEnabled) {
                ListItem(
                    headlineContent = { Text("Time") },
                    trailingContent = { TextButton(onClick = { pickSummaryTime = true }) { Text(timeLabel(s.summaryMinute)) } },
                )
            }

            Section("Notifications")
            ListItem(
                headlineContent = { Text("Notification settings") },
                trailingContent = {
                    TextButton(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                    }) { Text("Open") }
                },
            )
            ListItem(
                headlineContent = { Text("Exact alarms") },
                supportingContent = { Text(if (exactOk) "Allowed: reminders fire on time" else "Not allowed: reminders may be a few minutes late") },
                trailingContent = {
                    if (!exactOk && Build.VERSION.SDK_INT >= 31) TextButton(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
                    }) { Text("Allow") }
                },
            )

            Section("About")
            ListItem(headlineContent = { Text("To-Do ${BuildConfig.VERSION_NAME}") }, supportingContent = { Text("Build: ${BuildConfig.FLAVOR}") })
        }
    }
    if (pickSummaryTime) TimePickDialog(s.summaryMinute, onDismiss = { pickSummaryTime = false }, onPick = { m -> vm.updateSettings { it.copy(summaryMinute = m) } })
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 16.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp))
}
