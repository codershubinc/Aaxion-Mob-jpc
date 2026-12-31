package com.codershubinc.aaxion_mob.feature.music.player

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaSessionConstants
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.server.ServerHandler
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
    private var noisyReceiverRegistered = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            val handler = MusicPlayerHandler.getInstance(applicationContext)
            if (handler.state.value.isPlaying || handler.state.value.isBuffering) {
                handler.pause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_CLEAR_AND_STOP -> {
                // Guard against a stale logout intent arriving after login / session restore
                if (TokenManager.getInstance(applicationContext).authState.value.isLoggedIn &&
                    intent.getBooleanExtra(EXTRA_ONLY_IF_LOGGED_OUT, false)
                ) {
                    return START_NOT_STICKY
                }
                val handler = MusicPlayerHandler.getInstance(applicationContext)
                if (handler.state.value.isPlaying || handler.state.value.isBuffering) {
                    runCatching { handler.pause() }
                }
                releaseKeepAwakeLocks()
                MusicBackgroundPrefs.setWasPlayingBeforeKill(applicationContext, false)
                AaxionMediaSessionManager.getInstance(applicationContext).clear()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                // Never leave orphaned audio playing without a foreground service/notification
                val handler = MusicPlayerHandler.getInstance(applicationContext)
                if (handler.state.value.isPlaying || handler.state.value.isBuffering) {
                    handler.pause()
                }
                releaseKeepAwakeLocks()
                MusicBackgroundPrefs.setWasPlayingBeforeKill(applicationContext, false)
                handler.restoreLastPlayedNotificationIfIdle()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                return START_STICKY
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
                val savedItem = RecentPlaybackManager.getInstance(applicationContext).savedAudioQueue.value?.activeTrack
                val savedArtUrl = resolveSavedArtworkUrl(savedItem?.imagePath, savedItem?.artworkUrl)
                val title = savedItem?.title ?: "Aaxion Audio"
                val subtitle = savedItem?.artist?.takeIf { it.isNotBlank() } ?: "Aaxion Audio"
                if (savedItem != null) {
                    AaxionMediaSessionManager.getInstance(applicationContext).updateForMedia(
                        title = title,
                        subtitle = subtitle,
                        album = savedItem.album.ifBlank { "Aaxion Library" },
                        positionMs = RecentPlaybackManager.getInstance(applicationContext).savedAudioQueue.value?.positionMs ?: 0L,
                        durationMs = savedItem.durationMs,
                        artworkUrl = savedArtUrl,
                        isPlaying = true
                    )
                }
                promoteForeground(title = title, subtitle = subtitle, isPlaying = true)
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
                val savedItem = savedQueue?.activeTrack
                if (!handler.hasActiveBackgroundSession() && savedItem == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val title = handler.state.value.displayTitle ?: savedItem?.title ?: "Aaxion Audio"
                val subtitle = handler.state.value.displayArtist ?: savedItem?.artist?.takeIf { it.isNotBlank() } ?: "Aaxion Audio"
                val artUrl = handler.state.value.artworkUrl ?: resolveSavedArtworkUrl(savedItem?.imagePath, savedItem?.artworkUrl)
                AaxionMediaSessionManager.getInstance(applicationContext).updateForMedia(
                    title = title,
                    subtitle = subtitle,
                    album = handler.state.value.displayAlbum ?: savedItem?.album?.ifBlank { "Aaxion Library" } ?: "Aaxion Library",
                    positionMs = if (handler.hasActiveBackgroundSession()) handler.state.value.currentPositionMs else (savedQueue?.positionMs ?: 0L),
                    durationMs = if (handler.hasActiveBackgroundSession()) handler.state.value.durationMs else (savedItem?.durationMs ?: 0L),
                    artworkUrl = artUrl,
                    isPlaying = shouldResume
                )
                promoteForeground(title = title, subtitle = subtitle, isPlaying = shouldResume)
                if (shouldResume) {
                    acquireKeepAwakeLocks()
                    serviceScope.launch {
                        handler.wakeAndResumeFromBackground(autoPlay = true)
                    }
                } else {
                    releaseKeepAwakeLocks()
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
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
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                }
                return START_STICKY
            }
        }
    }

    private fun resolveSavedArtworkUrl(imagePath: String?, artworkUrl: String?): String? {
        val base = ServerHandler.getServerUri(applicationContext)
        val token = TokenManager.getInstance(applicationContext).accessTokenState.value.orEmpty()
        if (!imagePath.isNullOrBlank() && base.isNotBlank()) {
            return AaxionUrlBuilder.buildMusicArtworkUrl(base, imagePath, token)
        }
        return artworkUrl?.takeIf { it.isNotBlank() }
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
                when (action) {
                    ACTION_NEXT -> if (handler.hasNextTrack()) handler.playNext()
                    ACTION_PREVIOUS -> handler.playPrevious()
                    ACTION_REWIND -> handler.seekRelative(-10_000L)
                    ACTION_FORWARD -> handler.seekRelative(10_000L)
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
        if (!handler.state.value.isPlaying && !handler.state.value.isBuffering) {
            // Keep the paused last-played notification visible in the shade without holding wake locks
            releaseKeepAwakeLocks()
            handler.restoreLastPlayedNotificationIfIdle()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(becomingNoisyReceiver) }
            noisyReceiverRegistered = false
        }
        // Prevent orphaned background audio playing without a foreground service / notification
        val handler = MusicPlayerHandler.getInstance(applicationContext)
        if (handler.state.value.isPlaying || handler.state.value.isBuffering) {
            runCatching { handler.pause() }
        }
        releaseKeepAwakeLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MusicPlaybackService"

        const val ACTION_START = "com.codershubinc.aaxion_mob.music.START_FOREGROUND"
        const val ACTION_DETACH = "com.codershubinc.aaxion_mob.music.DETACH_FOREGROUND"
        const val ACTION_STOP = "com.codershubinc.aaxion_mob.music.STOP_FOREGROUND"
        const val ACTION_CLEAR_AND_STOP = "com.codershubinc.aaxion_mob.music.CLEAR_AND_STOP"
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
        private const val EXTRA_ONLY_IF_LOGGED_OUT = "extra_only_if_logged_out"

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
            wakeWithAction(context, ACTION_WAKE_PLAY)
        }

        fun wakeWithAction(context: Context, action: String) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                this.action = action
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

        fun stopAndClear(context: Context, onlyIfLoggedOut: Boolean = false) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_CLEAR_AND_STOP
                putExtra(EXTRA_ONLY_IF_LOGGED_OUT, onlyIfLoggedOut)
            }
            runCatching { context.startService(intent) }
        }
    }
}
