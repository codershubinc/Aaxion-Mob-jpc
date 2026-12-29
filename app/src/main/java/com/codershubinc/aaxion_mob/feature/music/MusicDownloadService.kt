package com.codershubinc.aaxion_mob.feature.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.codershubinc.aaxion_mob.MainActivity
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Foreground Service that downloads/adds a shared YouTube/YouTube Music URL to the Aaxion server
 * in the background and posts a notification when the download finishes.
 */
class MusicDownloadService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var notificationManager: NotificationManager? = null
    private val activeJobs = AtomicInteger(0)
    private val notificationSeq = AtomicInteger(3100)
    private var isForeground = false

    companion object {
        const val CHANNEL_PROGRESS_ID = "aaxion_music_download_progress"
        const val CHANNEL_RESULT_ID = "aaxion_music_download_result"
        const val FOREGROUND_NOTIFICATION_ID = 3001
        const val EXTRA_MUSIC_URL = "extra_music_url"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sharedUrl = intent?.getStringExtra(EXTRA_MUSIC_URL)?.trim().orEmpty()
        if (sharedUrl.isBlank()) {
            if (activeJobs.get() == 0) {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        val ongoing = buildProgressNotification(sharedUrl)
        if (!isForeground) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    FOREGROUND_NOTIFICATION_ID,
                    ongoing,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(FOREGROUND_NOTIFICATION_ID, ongoing)
            }
            isForeground = true
        } else {
            notificationManager?.notify(FOREGROUND_NOTIFICATION_ID, ongoing)
        }

        activeJobs.incrementAndGet()
        serviceScope.launch {
            try {
                executeDownload(sharedUrl)
            } finally {
                if (activeJobs.decrementAndGet() <= 0) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    isForeground = false
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun executeDownload(sharedUrl: String) {
        HttpClientFactory.initialize(applicationContext)
        val tokenManager = TokenManager.getInstance(applicationContext)
        if (!tokenManager.isInitialized.value) {
            tokenManager.loadInitialTokens()
        }

        val serverHandler = ServerHandler.initialize(applicationContext)
        if (ServerHandler.getServerUri(applicationContext).isBlank()) {
            serverHandler.start(serviceScope)
            repeat(24) {
                if (ServerHandler.getServerUri(applicationContext).isNotBlank()) return@repeat
                delay(250L)
            }
        }

        val baseUrl = ServerHandler.getServerUri(applicationContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (baseUrl.isBlank() || token.isBlank()) {
            val errMsg = if (token.isBlank()) {
                "Sign in to Aaxion first before downloading music."
            } else {
                "Could not reach Aaxion server."
            }
            showResultNotification(
                title = "Music download failed",
                message = errMsg
            )
            return
        }

        try {
            val apiService = Fetcher.getInstance().getService(baseUrl)
            val response = tokenManager.withAuthRetry(baseUrl, token) { auth ->
                apiService.addMusicTrack(sharedUrl, "Bearer $auth")
            }

            if (response.isSuccessful) {
                val body = response.body()
                val downloaded = body?.downloaded ?: 0
                val msg = body?.message?.takeIf { it.isNotBlank() }
                    ?: "Downloaded $downloaded track(s) to Aaxion Music"
                val latestToken = tokenManager.accessTokenState.value.orEmpty().ifBlank { token }
                MusicLibraryRepository.getInstance().ensureTracksLoaded(
                    baseUrl = baseUrl,
                    token = latestToken,
                    tokenManager = tokenManager,
                    context = applicationContext,
                    forceRefresh = true
                )
                showResultNotification(
                    title = "Added to Aaxion Music",
                    message = msg
                )
            } else {
                showResultNotification(
                    title = "Music download failed",
                    message = com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatRetrofitError(
                        response = response,
                        fallbackAction = "add_music",
                        fallbackMessage = "Could not download track"
                    )
                )
            }
        } catch (e: Exception) {
            showResultNotification(
                title = "Music download failed",
                message = e.message ?: "Network error while downloading track"
            )
        }
    }

    private fun buildProgressNotification(sharedUrl: String): Notification {
        val pendingIntent = createOpenAppPendingIntent()
        return NotificationCompat.Builder(this, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Adding to Aaxion Music")
            .setContentText(sharedUrl)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun showResultNotification(title: String, message: String) {
        val pendingIntent = createOpenAppPendingIntent()
        val notification = NotificationCompat.Builder(this, CHANNEL_RESULT_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        notificationManager?.notify(notificationSeq.incrementAndGet(), notification)
    }

    private fun createOpenAppPendingIntent(): PendingIntent {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS_ID,
                "Aaxion Music Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress while adding shared music links"
                setShowBadge(false)
            }
            val resultChannel = NotificationChannel(
                CHANNEL_RESULT_ID,
                "Aaxion Music Download Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when a shared track finishes downloading"
            }
            notificationManager?.createNotificationChannel(progressChannel)
            notificationManager?.createNotificationChannel(resultChannel)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
