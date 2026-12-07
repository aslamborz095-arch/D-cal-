package com.aslambek.decale

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray

/** Rappels du plan (inexacts, sans permission d'alarme exacte : quelques minutes de marge). */
object Reminders {
    const val CHANNEL = "plan"
    private const val MAX = 20

    fun createChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, c.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = c.getString(R.string.channel_desc)
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun pi(c: Context, i: Int, title: String = "", text: String = ""): PendingIntent {
        val it = Intent(c, ReminderReceiver::class.java).putExtra("id", i).putExtra("title", title).putExtra("text", text)
        return PendingIntent.getBroadcast(c, i, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(c: Context, json: String) {
        if (json == Prefs.reminders(c)) return
        Prefs.setReminders(c, json)
        apply(c, json)
    }

    fun apply(c: Context, json: String) {
        val am = c.getSystemService(AlarmManager::class.java)
        for (i in 0 until MAX) am.cancel(pi(c, i))
        val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
        val now = System.currentTimeMillis()
        var n = 0
        for (i in 0 until arr.length()) {
            if (n >= MAX) break
            val o = arr.getJSONObject(i)
            val at = o.optLong("at")
            if (at <= now) continue
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, n, o.optString("title"), o.optString("text")))
            n++
        }
    }

    fun show(c: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            c, 100, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setColor(0xFFF5B94A.toInt())
            .build()
        NotificationManagerCompat.from(c).notify(1000 + id, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Reminders.show(c, i.getIntExtra("id", 0), i.getStringExtra("title") ?: "Décalé", i.getStringExtra("text") ?: "")
        PlanWidget.refresh(c)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Reminders.createChannel(c)
        Reminders.apply(c, Prefs.reminders(c))
        PlanWidget.refresh(c)
    }
}
