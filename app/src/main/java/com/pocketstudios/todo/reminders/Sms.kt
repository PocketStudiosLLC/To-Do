package com.pocketstudios.todo.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.pocketstudios.todo.BuildConfig

object Sms {
    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    /** True only in the "full" flavor with the permission granted (spec §7.2). */
    fun canSend(ctx: Context) = BuildConfig.SMS_AUTO && hasPermission(ctx)

    private fun manager(ctx: Context): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java)
        else @Suppress("DEPRECATION") SmsManager.getDefault()

    fun send(ctx: Context, phone: String, text: String, sent: PendingIntent, delivered: PendingIntent) {
        val m = manager(ctx)
        val parts = m.divideMessage(text)
        if (parts.size <= 1) {
            m.sendTextMessage(phone, null, text, sent, delivered)
        } else {
            m.sendMultipartTextMessage(phone, null, parts, ArrayList(List(parts.size) { sent }), ArrayList(List(parts.size) { delivered }))
        }
    }

    /** Opens the user's SMS app with the text filled in (Play flavor / no permission). */
    fun composeIntent(phone: String, text: String): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone)))
            .putExtra("sms_body", text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
