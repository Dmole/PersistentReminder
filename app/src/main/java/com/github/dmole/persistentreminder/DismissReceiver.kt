package com.github.dmole.persistentreminder

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderListenerService.ACTION_DISMISS) {
            context.getSystemService(NotificationManager::class.java)
                .cancel(ReminderListenerService.REMINDER_ID)
            context.getSharedPreferences("min_reminder", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("reminder_active", false)
                .apply()
            AlarmReceiver.cancel(context)
        }
    }
}
