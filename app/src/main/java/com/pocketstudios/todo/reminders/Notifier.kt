package com.pocketstudios.todo.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pocketstudios.todo.MainActivity
import com.pocketstudios.todo.R
import com.pocketstudios.todo.data.Reminder

object Notifier {
    private const val CH_REMINDERS = "reminders"
    private const val CH_PROMPTS = "message_prompts"
    private const val CH_STATUS = "message_status"
    private const val CH_SUMMARY = "daily_summary"
    private const val ID_SUMMARY = -10
    private const val PROMPT_BASE = 100_000

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_PROMPTS, "Messages to send", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "\"Ask me first\" message reminders" },
                NotificationChannel(CH_STATUS, "Message status", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Sent and failed texts" },
                NotificationChannel(CH_SUMMARY, "Daily summary", NotificationManager.IMPORTANCE_DEFAULT),
            )
        )
    }

    fun promptId(reminderId: Long) = PROMPT_BASE + reminderId.toInt()

    private fun openApp(ctx: Context, tab: Int, requestCode: Int): PendingIntent = PendingIntent.getActivity(
        ctx, requestCode,
        Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun builder(ctx: Context, channel: String) =
        NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_todo)
            .setColor(0xFF8B85FF.toInt())
            .setAutoCancel(true)

    @SuppressLint("MissingPermission")
    private fun post(ctx: Context, id: Int, b: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(id, b.build())
    }

    fun cancel(ctx: Context, id: Int) = NotificationManagerCompat.from(ctx).cancel(id)

    fun who(r: Reminder) = r.recipientName?.takeIf { it.isNotBlank() } ?: r.recipientPhone ?: "contact"

    fun reminder(ctx: Context, r: Reminder) = post(
        ctx, r.id.toInt(),
        builder(ctx, CH_REMINDERS)
            .setContentTitle(r.title)
            .setContentText("Reminder")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp(ctx, 0, r.id.toInt())),
    )

    /** "Ask me first": Send + Snooze. Send texts directly when allowed, otherwise opens the SMS app. */
    fun messagePrompt(ctx: Context, r: Reminder, logId: Long, text: String) {
        val phone = r.recipientPhone ?: return
        val send = if (Sms.canSend(ctx)) {
            Alarms.broadcast(ctx, Alarms.ACTION_SEND, 200_000 + r.id.toInt(), r.id, logId)
        } else {
            PendingIntent.getActivity(
                ctx, 200_000 + r.id.toInt(), Sms.composeIntent(phone, text),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val snooze = Alarms.broadcast(ctx, Alarms.ACTION_SNOOZE, 300_000 + r.id.toInt(), r.id, logId)
        post(
            ctx, promptId(r.id),
            builder(ctx, CH_PROMPTS)
                .setContentTitle("Text ${who(r)}")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(send)
                .addAction(0, "Send", send)
                .addAction(0, "Snooze 10m", snooze),
        )
    }

    fun sent(ctx: Context, r: Reminder, text: String) = post(
        ctx, promptId(r.id),
        builder(ctx, CH_STATUS)
            .setContentTitle("Sent to ${who(r)}")
            .setContentText(text)
            .setContentIntent(openApp(ctx, 0, r.id.toInt())),
    )

    fun failed(ctx: Context, r: Reminder, logId: Long) = post(
        ctx, promptId(r.id),
        builder(ctx, CH_PROMPTS)
            .setContentTitle("Couldn't text ${who(r)}")
            .setContentText("Tap Retry to try again.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp(ctx, 0, r.id.toInt()))
            .addAction(0, "Retry", Alarms.broadcast(ctx, Alarms.ACTION_SEND, 200_000 + r.id.toInt(), r.id, logId)),
    )

    fun summary(ctx: Context, text: String, lines: List<String>) = post(
        ctx, ID_SUMMARY,
        builder(ctx, CH_SUMMARY)
            .setContentTitle("Good morning")
            .setContentText(text)
            .setStyle(NotificationCompat.InboxStyle().setSummaryText(text).also { s -> lines.take(5).forEach { s.addLine(it) } })
            .setContentIntent(openApp(ctx, 0, ID_SUMMARY)),
    )
}
