package com.codershubinc.aaxion_mob.feature.music.player

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaSessionConstants

/**
 * Foreground mediaPlayback service keeping audio streaming alive when the screen is off
 * or while the user switches to other apps.
 */
class MusicPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_DETACH -> {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                return START_NOT_STICKY
            }
            else -> {
                val sessionManager = AaxionMediaSessionManager.getInstance(applicationContext)
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Aaxion Audio" }
                val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty().ifBlank { "Playing" }
                val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true

                val notification = sessionManager.buildPlaybackNotification(
                    title = title,
                    subtitle = subtitle,
                    isPlaying = isPlaying
                )
                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else 0
                runCatching {
                    ServiceCompat.startForeground(
                        this,
                        MediaSessionConstants.NOTIFICATION_ID,
                        notification,
                        serviceType
                    )
                }
                return START_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val handler = MusicPlayerHandler.getInstance(applicationContext)
        if (!handler.state.value.isPlaying) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        private const val ACTION_START = "com.codershubinc.aaxion_mob.music.START_FOREGROUND"
        private const val ACTION_DETACH = "com.codershubinc.aaxion_mob.music.DETACH_FOREGROUND"
        private const val ACTION_STOP = "com.codershubinc.aaxion_mob.music.STOP_FOREGROUND"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"

        fun startOrUpdate(context: Context, title: String, subtitle: String, isPlaying: Boolean) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun detachOnPause(context: Context) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_DETACH
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
