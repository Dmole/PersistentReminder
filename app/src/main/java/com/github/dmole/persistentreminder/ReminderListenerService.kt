package com.github.dmole.persistentreminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.media.RingtoneManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class ReminderListenerService : NotificationListenerService() {

    companion object {
        const val CHANNEL_ID = "missed_reminder_default"
        const val REMINDER_ID = 1001
        const val ACTION_DISMISS = "com.github.dmole.persistentreminder.ACTION_DISMISS"
        const val SILENT_CHANNEL_ID = "missed_reminder_silent"
    }

    private val activeKeys = ConcurrentHashMap.newKeySet<String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        ensureChannel()
        activeKeys.clear()
        activeNotifications?.forEach { sbn ->
            if (bePersistent(sbn)) {
                activeKeys.add(sbn.key)
            }
        }
        if (activeKeys.isNotEmpty()) {
            postReminder(activeKeys.size)
            setReminderActive(true)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (dontPersist(sbn)){
            return
        }
        ensureChannel()
        activeKeys.add(sbn.key)
        postReminder(activeKeys.size)
        setReminderActive(true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (dontPersist(sbn)){
            return
        }
        activeKeys.remove(sbn.key)
        if (activeKeys.isEmpty()) {
            cancelReminder()
            setReminderActive(false)
        } else {
            postReminder(activeKeys.size)
        }
    }

    private fun setReminderActive(active: Boolean) {
	    getSharedPreferences("min_reminder", MODE_PRIVATE)
		.edit()
		.putBoolean("reminder_active", active)
		.apply()
	    if (active) {
		AlarmReceiver.schedule(this)
	    } else {
		AlarmReceiver.cancel(this)
	    }
	}
    private fun bePersistent(sbn: StatusBarNotification): Boolean {
        return !isOwnReminder(sbn)
		&& !isMediaNotification(sbn)
		&& !isOngoing(sbn)
		&& !isSystemNotification(sbn)
    }
    private fun dontPersist(sbn: StatusBarNotification): Boolean {
	    return isOwnReminder(sbn)
	    	|| isMediaNotification(sbn)
		|| isOngoing(sbn)
		|| isSystemNotification(sbn)
     }

    private fun isOwnReminder(sbn: StatusBarNotification): Boolean =
        sbn.packageName == packageName && sbn.id == REMINDER_ID

    private fun isMediaNotification(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        return n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            n.category == Notification.CATEGORY_TRANSPORT
    }

    private fun isOngoing(sbn: StatusBarNotification): Boolean {
        val flags = sbn.notification.flags
        return (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
    }

    private fun isSystemNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName
        val cat = sbn.notification.category
        return pkg == "android" ||
            pkg == "com.android.systemui" ||
            cat == Notification.CATEGORY_SYSTEM ||
            cat == Notification.CATEGORY_STATUS
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(SILENT_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                SILENT_CHANNEL_ID,
                "Missed notifications",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun postReminder(count: Int) {
        val dismissIntent = Intent(this, DismissReceiver::class.java).apply {
            action = ACTION_DISMISS
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = Notification.Builder(this, SILENT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Missed notifications")
            .setContentText(
                if (count == 1) "1 unread notification" else "$count unread notifications"
            )
            .setAutoCancel(true)
            .setDeleteIntent(deletePendingIntent)
            .build()

        getSystemService(NotificationManager::class.java).notify(REMINDER_ID, notification)
    }

    private fun cancelReminder() {
        getSystemService(NotificationManager::class.java).cancel(REMINDER_ID)
    }
}
