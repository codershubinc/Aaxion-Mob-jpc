package com.codershubinc.aaxion_mob.feature.music.player

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaSessionConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground mediaPlayback service keeping audio streaming, CPU wake-locks, and Wi-Fi locks alive
 * in the background and supporting on-demand wake-up even after process restart or task removal.
 */
class MusicPlaybackService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_STOP -> {
                releaseKeepAwakeLocks()
                MusicBackgroundPrefs.setWasPlayingBeforeKill(applicationContext, false)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_DETACH -> {
                releaseKeepAwakeLocks()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                return START_STICKY
            }
            ACTION_REFRESH_LOCKS -> {
                val handler = MusicPlayerHandler.getInstance(applicationContext)
                if (handler.state.value.isPlaying || handler.state.value.isBuffering) {
                    acquireKeepAwakeLocks()
                } else {
                    releaseKeepAwakeLocks()
                }
                return START_STICKY
            }
            ACTION_WAKE_PLAY,
            ACTION_PLAY_PAUSE,
            ACTION_NEXT,
            ACTION_PREVIOUS,
            ACTION_REWIND,
            ACTION_FORWARD -> {
                val savedQueue = RecentPlaybackManager.getInstance(applicationContext).savedAudioQueue.value
                val savedTitle = savedQueue?.items?.getOrNull(savedQueue.currentIndex)?.title
                promoteForeground(
                    title = savedTitle ?: "Aaxion Audio",
                    subtitle = "Waking playback...",
                    isPlaying = true
                )
                acquireKeepAwakeLocks()
                handleWakeActionAsync(action)
                return START_STICKY
            }
            null -> {
                // System restarted STICKY service after process termination
                val handler = MusicPlayerHandler.getInstance(applicationContext)
                val shouldResume = MusicBackgroundPrefs.isKeepAwakeEnabled(applicationContext) &&
                    MusicBackgroundPrefs.wasPlayingBeforeKill(applicationContext)
                val savedQueue = RecentPlaybackManager.getInstance(applicationContext).savedAudioQueue.value
                val savedItem = savedQueue?.items?.getOrNull(savedQueue.currentIndex)
                if (!handler.hasActiveBackgroundSession() && savedItem == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                promoteForeground(
                    title = handler.state.value.displayTitle ?: savedItem?.title ?: "Aaxion Audio",
                    subtitle = handler.state.value.displayArtist ?: savedItem?.artist ?: "Ready to play",
                    isPlaying = shouldResume
                )
                if (shouldResume) {
                    acquireKeepAwakeLocks()
                    serviceScope.launch {
                        handler.wakeAndResumeFromBackground(autoPlay = true)
                    }
                }
                return START_STICKY
            }
            else -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Aaxion Audio" }
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty().ifBlank { "Playing" }
                val isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, true)

                promoteForeground(title = title, subtitle = subtitle, isPlaying = isPlaying)
                if (isPlaying) {
                    acquireKeepAwakeLocks()
                } else {
                    releaseKeepAwakeLocks()
                }
                return START_STICKY
            }
        }
    }

    private fun handleWakeActionAsync(action: String) {
        serviceScope.launch {
            val handler = MusicPlayerHandler.getInstance(applicationContext)
            if (!handler.hasActiveBackgroundSession()) {
                val autoPlay = action == ACTION_WAKE_PLAY ||
                    action == ACTION_PLAY_PAUSE ||
                    action == ACTION_NEXT ||
                    action == ACTION_PREVIOUS
                val restored = handler.wakeAndResumeFromBackground(autoPlay = autoPlay)
                if (!restored) {
                    releaseKeepAwakeLocks()
                    ServiceCompat.stopForeground(this@MusicPlaybackService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@launch
                }
                if (action == ACTION_NEXT && handler.hasNextTrack()) {
                    handler.playNext()
                } else if (action == ACTION_PREVIOUS && handler.hasPreviousTrack()) {
                    handler.playPrevious()
                }
                return@launch
            }

            when (action) {
                ACTION_WAKE_PLAY -> if (!handler.state.value.isPlaying) handler.play()
                ACTION_PLAY_PAUSE -> handler.togglePlayPause()
                ACTION_NEXT -> {
                    if (handler.hasNextTrack()) handler.playNext() else handler.seekRelative(10_000L)
                }
                ACTION_PREVIOUS -> handler.playPrevious()
                ACTION_REWIND -> handler.seekRelative(-10_000L)
                ACTION_FORWARD -> handler.seekRelative(10_000L)
            }
        }
    }

    private fun promoteForeground(title: String, subtitle: String, isPlaying: Boolean) {
        val sessionManager = AaxionMediaSessionManager.getInstance(applicationContext)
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
        }.onFailure { err ->
            Log.w(TAG, "startForeground failed: ${err.message}")
        }
    }

    private fun acquireKeepAwakeLocks() {
        if (!MusicBackgroundPrefs.isKeepAwakeEnabled(applicationContext)) {
            releaseKeepAwakeLocks()
            return
        }
        runCatching {
            if (wakeLock == null) {
                val pm = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aaxion:MusicPlaybackWakeLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                // Safety timeout of 6 hours per active acquisition; re-acquired on track changes
                wakeLock?.acquire(6 * 60 * 60 * 1000L)
            }
        }
        runCatching {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "aaxion:MusicWifiLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseKeepAwakeLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val handler = MusicPlayerHandler.getInstance(applicationContext)
        val keepAwake = MusicBackgroundPrefs.isKeepAwakeEnabled(applicationContext)
        if (!handler.state.value.isPlaying && !(keepAwake && handler.hasActiveBackgroundSession())) {
            releaseKeepAwakeLocks()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseKeepAwakeLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MusicPlaybackService"

        const val ACTION_START = "com.codershubinc.aaxion_mob.music.START_FOREGROUND"
        const val ACTION_DETACH = "com.codershubinc.aaxion_mob.music.DETACH_FOREGROUND"
        const val ACTION_STOP = "com.codershubinc.aaxion_mob.music.STOP_FOREGROUND"
        const val ACTION_WAKE_PLAY = "com.codershubinc.aaxion_mob.music.WAKE_PLAY"
        const val ACTION_PLAY_PAUSE = "com.codershubinc.aaxion_mob.music.PLAY_PAUSE"
        const val ACTION_NEXT = "com.codershubinc.aaxion_mob.music.NEXT"
        const val ACTION_PREVIOUS = "com.codershubinc.aaxion_mob.music.PREVIOUS"
        const val ACTION_REWIND = "com.codershubinc.aaxion_mob.music.REWIND"
        const val ACTION_FORWARD = "com.codershubinc.aaxion_mob.music.FORWARD"
        const val ACTION_REFRESH_LOCKS = "com.codershubinc.aaxion_mob.music.REFRESH_LOCKS"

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

        fun wakeAndPlay(context: Context) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_WAKE_PLAY
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun refreshKeepAwakeLocks(context: Context) {
            val handler = MusicPlayerHandler.getInstance(context.applicationContext)
            if (!handler.hasActiveBackgroundSession()) return
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_REFRESH_LOCKS
            }
            runCatching { context.startService(intent) }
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
