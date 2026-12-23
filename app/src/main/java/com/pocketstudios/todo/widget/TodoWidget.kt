package com.pocketstudios.todo.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.pocketstudios.todo.MainActivity
import com.pocketstudios.todo.R
import com.pocketstudios.todo.TodoApp
import com.pocketstudios.todo.data.Task
import com.pocketstudios.todo.ui.common.dayLabel
import com.pocketstudios.todo.ui.theme.ThemeMode
import com.pocketstudios.todo.ui.theme.swatchColor
import java.time.LocalDate

private val TaskIdKey = ActionParameters.Key<Long>("taskId")

/** spec §4.7: today's and overdue to-dos from every list, then undated ones from the last-used list. */
class TodoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as TodoApp
        val s = app.settings.current()
        val items = app.repo.widgetTasks(s.lastListId ?: -1)
        val palette = WidgetPalette(dark = s.themeMode == ThemeMode.DARK, accent = swatchColor(s.themeColor))
        provideContent { WidgetContent(context, items, palette) }
    }
}

private data class WidgetPalette(val dark: Boolean, val accent: Color) {
    val bg = if (dark) Color(0xFF1E1E21) else Color(0xFFFFFFFF)
    val fg = if (dark) Color(0xFFE6E1E5) else Color(0xFF1B1B1F)
    val muted = if (dark) Color(0xFFC7C5CE) else Color(0xFF5E5E66)
    val overdue = if (dark) Color(0xFFFFB4A9) else Color(0xFFBA1A1A)
}

@Composable
private fun WidgetContent(context: Context, items: List<Task>, p: WidgetPalette) {
    val today = LocalDate.now().toEpochDay()
    val open = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, 0)
    val add = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ADD_TASK, true)
    Column(GlanceModifier.fillMaxSize().background(p.bg).cornerRadius(20.dp).padding(12.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Today · ${items.size}",
                style = TextStyle(color = ColorProvider(p.accent), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(open)),
            )
            Image(
                ImageProvider(R.drawable.ic_widget_add), contentDescription = "Add task",
                colorFilter = ColorFilter.tint(ColorProvider(p.accent)),
                modifier = GlanceModifier.size(32.dp).padding(4.dp).clickable(actionStartActivity(add)),
            )
        }
        if (items.isEmpty()) {
            Text("All done for today 🎉", style = TextStyle(color = ColorProvider(p.muted), fontSize = 14.sp), modifier = GlanceModifier.padding(top = 8.dp))
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(items, itemId = { it.id }) { t ->
                    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(
                            checked = false,
                            onCheckedChange = actionRunCallback<CompleteTaskAction>(actionParametersOf(TaskIdKey to t.id)),
                            colors = CheckboxDefaults.colors(checkedColor = ColorProvider(p.accent), uncheckedColor = ColorProvider(p.muted)),
                        )
                        Column(
                            GlanceModifier.defaultWeight().clickable(
                                actionStartActivity(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_LIST, t.listId))
                            )
                        ) {
                            Text(t.title, maxLines = 1, style = TextStyle(color = ColorProvider(p.fg), fontSize = 14.sp))
                            t.dueDate?.let { d ->
                                Text(
                                    dayLabel(d), maxLines = 1,
                                    style = TextStyle(color = ColorProvider(if (d < today) p.overdue else p.muted), fontSize = 11.sp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Checking a box in the widget completes the task without opening the app. */
class CompleteTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskIdKey] ?: return
        (context.applicationContext as TodoApp).repo.setDone(id, true) // refreshes every widget
    }
}

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoWidget()
}
