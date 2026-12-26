package com.github.dmole.persistentreminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.SystemClock

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TICK = "com.github.dmole.persistentreminder.ACTION_TICK"
        const val CHIME_CHANNEL_ID = "missed_reminder_chime"
        const val CHIME_ID = 1002
        const val INTERVAL_MS = 60_000L

        fun schedule(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java)
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + INTERVAL_MS,
                pendingIntent(context)
            )
        }

        fun cancel(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java)
            am.cancel(pendingIntent(context))
            context.getSystemService(NotificationManager::class.java).cancel(CHIME_ID)
        }

        private fun pendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_TICK
            }
            return PendingIntent.getBroadcast(
                context,
                1,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TICK) return

        val prefs = context.getSharedPreferences("min_reminder", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("reminder_active", false)) {
            cancel(context)
            return
        }

        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHIME_CHANNEL_ID) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val channel = NotificationChannel(
                CHIME_CHANNEL_ID,
                "Missed reminder chime",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setSound(soundUri, Notification.AUDIO_ATTRIBUTES_DEFAULT)
            }
            nm.createNotificationChannel(channel)
        }

        // Brief sound-only alert; replace/cancel on next tick or dismiss
        val chime = Notification.Builder(context, CHIME_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Missed notifications still unread")
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(15_000L)
            .build()

        nm.notify(CHIME_ID, chime)
        schedule(context)
    }
}
