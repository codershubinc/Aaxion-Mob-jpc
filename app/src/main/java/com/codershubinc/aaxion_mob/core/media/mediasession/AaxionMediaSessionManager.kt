package com.codershubinc.aaxion_mob.core.media.mediasession

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import com.codershubinc.aaxion_mob.MainActivity
import com.codershubinc.aaxion_mob.core.media.MediaPlaybackState
import kotlinx.coroutines.*

/**
 * Modular central manager coordinating system-level MediaSession, lockscreen integration,
 * media notifications, and background artwork loading across all audio & video players.
 */
class AaxionMediaSessionManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val artworkLoader = MediaArtworkLoader(appContext)

    private var currentArtworkUrl: String? = null
    private var currentArtworkBitmap: Bitmap? = null
    private var artworkJob: Job? = null

    private var lastTitle: String = ""
    private var lastSubtitle: String = ""
    private var lastAlbum: String = ""
    private var lastPositionMs: Long = 0L
    private var lastDuration: Long = 0L
    private var lastIsPlaying: Boolean = false
    private var lastSpeed: Float = 1.0f
    private var lastStateTimestampElapsedMs: Long = 0L

    val mediaSession: MediaSession = MediaSession(appContext, "AaxionMediaSession").apply {
        @Suppress("DEPRECATION")
        setFlags(
            MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
        )
        setCallback(MediaSessionCallbackHandler(appContext) { clear() })
        val mediaButtonIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            setClass(appContext, MediaButtonReceiver::class.java)
        }
        val mediaButtonPending = PendingIntent.getBroadcast(
            appContext,
            11,
            mediaButtonIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setMediaButtonReceiver(mediaButtonPending)
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            appContext,
            10,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setSessionActivity(sessionActivity)
        isActive = false
    }

    private val notificationHandler = MediaNotificationHandler(appContext, mediaSession)

    /**
     * Updates playback metadata from a comprehensive [MediaPlaybackState] (e.g. from Music player).
     */
    fun update(state: MediaPlaybackState) {
        if (!state.isVisible || state.currentFile == null) {
            clear()
            return
        }

        val fileName = state.displayTitle ?: state.currentFile?.name ?: "Media"
        val subtitle = state.displayArtist ?: if (state.isVideo) "Aaxion Video" else "Aaxion Audio"
        val album = state.displayAlbum ?: "Aaxion Library"

        updateForMedia(
            title = fileName,
            subtitle = subtitle,
            album = album,
            positionMs = state.currentPositionMs,
            durationMs = state.durationMs,
            artworkUrl = state.artworkUrl,
            isPlaying = state.isPlaying,
            speed = state.playbackSpeed
        )
    }

    /**
     * Updates system MediaSession metadata, playback state, and notifications for video or audio.
     */
    fun updateForMedia(
        title: String,
        subtitle: String,
        album: String,
        positionMs: Long,
        durationMs: Long,
        artworkUrl: String?,
        isPlaying: Boolean,
        speed: Float = 1.0f,
        canSkipPrevious: Boolean = true,
        canSkipNext: Boolean = true
    ) {
        if (!mediaSession.isActive) {
            mediaSession.isActive = true
        }

        val prevTitle = lastTitle
        val prevSubtitle = lastSubtitle
        val isSameTrack = title == prevTitle && subtitle == prevSubtitle

        lastTitle = title
        lastSubtitle = subtitle
        lastAlbum = album
        lastPositionMs = positionMs
        lastDuration = durationMs
        lastIsPlaying = isPlaying
        lastSpeed = speed
        lastStateTimestampElapsedMs = SystemClock.elapsedRealtime()

        // 1. Update PlaybackState for Android 13+ SystemUI, lockscreen & Bluetooth controllers
        var actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_FAST_FORWARD or
            PlaybackState.ACTION_REWIND or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP
        if (canSkipPrevious) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        if (canSkipNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT

        val rewAction = PlaybackState.CustomAction.Builder(
            MediaSessionConstants.ACTION_REWIND,
            "-10s",
            android.R.drawable.ic_media_rew
        ).build()
        val fwdAction = PlaybackState.CustomAction.Builder(
            MediaSessionConstants.ACTION_FORWARD,
            "+10s",
            android.R.drawable.ic_media_ff
        ).build()

        val pState = PlaybackState.Builder()
            .setActions(actions)
            .addCustomAction(rewAction)
            .addCustomAction(fwdAction)
            .setState(
                if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                positionMs,
                if (isPlaying) speed else 0f,
                lastStateTimestampElapsedMs
            )
            .build()
        mediaSession.setPlaybackState(pState)

        // 2. Artwork loading with disk cache support; retries if previous fetch returned null
        val urlChanged = artworkUrl != currentArtworkUrl
        val needsRetry = !artworkUrl.isNullOrBlank() && currentArtworkBitmap == null && artworkJob?.isActive != true
        if (urlChanged || needsRetry) {
            if (!artworkUrl.isNullOrBlank()) {
                currentArtworkUrl = artworkUrl
                if (urlChanged) {
                    artworkJob?.cancel()
                    if (!isSameTrack) {
                        currentArtworkBitmap = null
                    }
                }
                val requestedUrl = artworkUrl
                artworkJob = scope.launch {
                    val bmp = artworkLoader.loadArtworkBitmap(requestedUrl)
                    if (isActive && bmp != null && requestedUrl == currentArtworkUrl && mediaSession.isActive) {
                        currentArtworkBitmap = bmp
                        pushMetadata(lastTitle, lastSubtitle, lastAlbum, lastDuration, bmp)
                        notificationHandler.postNotification(lastTitle, lastSubtitle, lastIsPlaying, bmp)
                    }
                }
            } else if (!isSameTrack) {
                currentArtworkUrl = null
                artworkJob?.cancel()
                currentArtworkBitmap = null
            }
        }

        pushMetadata(title, subtitle, album, durationMs, currentArtworkBitmap)
        notificationHandler.postNotification(title, subtitle, isPlaying, currentArtworkBitmap)
    }

    private fun pushMetadata(
        title: String,
        subtitle: String,
        album: String,
        durationMs: Long,
        artworkBitmap: Bitmap?
    ) {
        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, album)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, subtitle)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION, album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)

        if (artworkBitmap != null) {
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artworkBitmap)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, artworkBitmap)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artworkBitmap)
        }

        try {
            mediaSession.setMetadata(metaBuilder.build())
        } catch (e: Exception) {
            android.util.Log.w("AaxionMediaSession", "setMetadata failed: ${e.message}")
        }
    }

    /**
     * Returns a playback notification built with the latest live session metadata and artwork,
     * falling back to supplied defaults when called before the session has populated.
     */
    fun buildPlaybackNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean
    ): Notification {
        val activeTitle = if (mediaSession.isActive && lastTitle.isNotBlank()) lastTitle else title
        val activeSubtitle = if (mediaSession.isActive && lastSubtitle.isNotBlank()) lastSubtitle else subtitle
        val activePlaying = if (mediaSession.isActive) lastIsPlaying else isPlaying
        return notificationHandler.buildNotification(
            title = activeTitle,
            subtitle = activeSubtitle,
            isPlaying = activePlaying,
            artworkBitmap = currentArtworkBitmap
        )
    }

    /**
     * Clears notification and deactivates the media session.
     */
    fun clear() {
        artworkJob?.cancel()
        currentArtworkUrl = null
        currentArtworkBitmap = null
        lastTitle = ""
        lastSubtitle = ""
        lastAlbum = ""
        lastPositionMs = 0L
        lastDuration = 0L
        lastIsPlaying = false
        notificationHandler.cancelNotification()
        try {
            if (mediaSession.isActive) {
                mediaSession.isActive = false
            }
        } catch (_: Exception) {}
    }

    /**
     * Completely releases session resources.
     */
    fun release() {
        clear()
        scope.cancel()
        try {
            mediaSession.release()
        } catch (_: Exception) {}
        synchronized(Companion) {
            if (instance === this) {
                instance = null
            }
        }
    }

    companion object {
        const val CHANNEL_ID = MediaSessionConstants.CHANNEL_ID
        const val NOTIFICATION_ID = MediaSessionConstants.NOTIFICATION_ID

        const val ACTION_PLAY_PAUSE = MediaSessionConstants.ACTION_PLAY_PAUSE
        const val ACTION_REWIND = MediaSessionConstants.ACTION_REWIND
        const val ACTION_FORWARD = MediaSessionConstants.ACTION_FORWARD
        const val ACTION_STOP = MediaSessionConstants.ACTION_STOP

        @Volatile
        private var instance: AaxionMediaSessionManager? = null

        fun getInstance(context: Context): AaxionMediaSessionManager {
            return instance ?: synchronized(this) {
                instance ?: AaxionMediaSessionManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
