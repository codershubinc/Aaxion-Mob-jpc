package com.codershubinc.aaxion_mob.core.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground listener that keeps Aaxion's WebSocket alive in the background so server
 * notifications (permission requests, approvals, guest uploads, new logins) surface immediately
 * as Android notifications, with a lightweight fallback poll when WS is offline.
 */
class AaxionNotificationService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AaxionNotificationHelper.setBgListenerEnabled(applicationContext, false)
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = AaxionNotificationHelper.buildListenerNotification(
            applicationContext,
            "Listening for server notifications"
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    AaxionNotificationHelper.LISTENER_NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(AaxionNotificationHelper.LISTENER_NOTIFICATION_ID, notif)
            }
        }.onFailure { err ->
            Log.w(TAG, "Unable to enter foreground: ${err.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        startListeningLoop()
        return START_STICKY
    }

    private fun startListeningLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            val tokenManager = TokenManager.getInstance(applicationContext)
            val syncManager = StatsSyncManager.getInstance(applicationContext)
            var seeded = AaxionNotificationHelper.getLastNotifiedId(applicationContext) > 0L

            while (isActive) {
                val auth = tokenManager.authState.value
                if (!auth.isLoggedIn || !AaxionNotificationHelper.isBgListenerEnabled(applicationContext)) {
                    stopSelf()
                    return@launch
                }

                val uri = ServerHandler.getServerUri(applicationContext)
                if (uri.isNotBlank()) {
                    // Ensure live WS stays connected in background
                    runCatching { syncManager.wsClient.connectIfReady() }

                    // Catch missed unread notifications on startup or while WS is disconnected
                    if (!seeded || !syncManager.wsClient.isConnected()) {
                        runCatching {
                            val api = Fetcher.getInstance().getService(uri)
                            val res = tokenManager.withAuthRetry(uri) { t ->
                                api.getNotifications(token = "Bearer $t")
                            }
                            if (res.isSuccessful) {
                                val list = res.body()?.notifications.orEmpty().filter { !it.isRead }
                                val maxId = list.maxOfOrNull { it.id } ?: 0L
                                if (!seeded) {
                                    // Avoid flooding user with historical unread alerts on very first launch
                                    AaxionNotificationHelper.seedLastNotifiedId(applicationContext, maxId)
                                    seeded = true
                                } else {
                                    val lastSeen = AaxionNotificationHelper.getLastNotifiedId(applicationContext)
                                    list.filter { it.id > lastSeen }
                                        .sortedBy { it.id }
                                        .forEach { n ->
                                            AaxionNotificationHelper.showAlertNotification(
                                                applicationContext,
                                                n.id,
                                                n.title,
                                                n.message
                                            )
                                        }
                                }
                                tokenManager.onIncomingNotification(res.body()?.unreadCount)
                            }
                        }
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AaxionNotifSvc"
        const val ACTION_STOP = "com.codershubinc.aaxion_mob.STOP_NOTIF_LISTENER"
        private const val POLL_INTERVAL_MS = 60_000L

        fun start(context: Context) {
            if (!AaxionNotificationHelper.isBgListenerEnabled(context)) return
            val intent = Intent(context, AaxionNotificationService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                Log.w(TAG, "Deferred startForegroundService: ${err.message}")
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, AaxionNotificationService::class.java))
            }
        }
    }
}
