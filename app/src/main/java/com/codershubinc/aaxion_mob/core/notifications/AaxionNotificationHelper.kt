package com.codershubinc.aaxion_mob.core.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.codershubinc.aaxion_mob.MainActivity
import com.codershubinc.aaxion_mob.R

/**
 * Manages Aaxion notification channels, de-duplicated server alert popups,
 * and the persistent low-priority background listener notification.
 */
object AaxionNotificationHelper {
    const val CHANNEL_LISTENER_ID = "aaxion_bg_listener"
    const val CHANNEL_ALERTS_ID = "aaxion_alerts"
    const val LISTENER_NOTIFICATION_ID = 4100
    private const val PREFS_NAME = "aaxion_notif_prefs"
    private const val KEY_BG_ENABLED = "bg_listener_enabled"
    private const val KEY_LAST_NOTIF_ID = "last_notified_id"

    private val seenLock = Any()
    private val seenIds = LinkedHashSet<Long>()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val listenerChannel = NotificationChannel(
            CHANNEL_LISTENER_ID,
            "Background Connection",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Keeps Aaxion connected for real-time server alerts."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            "Aaxion Server Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Approvals, guest uploads, new logins, and account alerts."
            enableVibration(true)
        }

        nm.createNotificationChannel(listenerChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    fun isBgListenerEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BG_ENABLED, true)
    }

    fun setBgListenerEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BG_ENABLED, enabled)
            .apply()
    }

    fun getLastNotifiedId(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_NOTIF_ID, 0L)
    }

    private fun markNotified(context: Context, notifId: Long): Boolean {
        if (notifId <= 0L) return true
        synchronized(seenLock) {
            if (!seenIds.add(notifId)) return false
            if (seenIds.size > 200) {
                val it = seenIds.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prev = prefs.getLong(KEY_LAST_NOTIF_ID, 0L)
        if (notifId > prev) {
            prefs.edit().putLong(KEY_LAST_NOTIF_ID, notifId).apply()
        }
        return true
    }

    fun seedLastNotifiedId(context: Context, maxId: Long) {
        if (maxId <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (maxId > prefs.getLong(KEY_LAST_NOTIF_ID, 0L)) {
            prefs.edit().putLong(KEY_LAST_NOTIF_ID, maxId).apply()
        }
    }

    fun buildListenerNotification(context: Context, statusText: String): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            4101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AaxionNotificationService::class.java).apply {
            action = AaxionNotificationService.ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            context,
            4102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_LISTENER_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Aaxion Alerts")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    fun showAlertNotification(context: Context, notifId: Long, title: String, message: String) {
        if (title.isBlank() && message.isBlank()) return
        if (!markNotified(context, notifId)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            (notifId.toInt() and 0x7FFF) + 5000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "Aaxion" })
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val androidId = if (notifId > 0L) (4200 + (notifId % 10000).toInt()) else (System.currentTimeMillis() and 0x7FFF).toInt()
        nm.notify(androidId, notification)
    }
}
