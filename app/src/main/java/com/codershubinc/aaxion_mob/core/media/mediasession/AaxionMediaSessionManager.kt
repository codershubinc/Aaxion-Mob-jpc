package com.codershubinc.aaxion_mob.core.media.mediasession

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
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
    private var lastDuration: Long = 0L

    val mediaSession: MediaSession = MediaSession(appContext, "AaxionMediaSession").apply {
        setCallback(MediaSessionCallbackHandler(appContext) { clear() })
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
        speed: Float = 1.0f
    ) {
        if (!mediaSession.isActive) {
            mediaSession.isActive = true
        }

        lastTitle = title
        lastSubtitle = subtitle
        lastAlbum = album
        lastDuration = durationMs

        // 1. Update PlaybackState for lockscreen & bluetooth controllers
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_FAST_FORWARD or
            PlaybackState.ACTION_REWIND or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP

        val pState = PlaybackState.Builder()
            .setActions(actions)
            .setState(
                if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                positionMs,
                speed
            )
            .build()
        mediaSession.setPlaybackState(pState)

        // 2. Artwork loading with disk cache support
        if (artworkUrl != currentArtworkUrl) {
            currentArtworkUrl = artworkUrl
            artworkJob?.cancel()
            currentArtworkBitmap = null

            if (!artworkUrl.isNullOrBlank()) {
                artworkJob = scope.launch {
                    val bmp = artworkLoader.loadArtworkBitmap(artworkUrl)
                    if (isActive && bmp != null) {
                        currentArtworkBitmap = bmp
                        pushMetadata(title, subtitle, album, durationMs, bmp)
                        notificationHandler.postNotification(title, subtitle, isPlaying, bmp)
                    }
                }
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
            .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)

        if (artworkBitmap != null) {
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artworkBitmap)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, artworkBitmap)
        }

        try {
            mediaSession.setMetadata(metaBuilder.build())
        } catch (_: Exception) {}
    }

    /**
     * Returns a playback notification built with the active session metadata and artwork.
     */
    fun buildPlaybackNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean
    ): Notification {
        return notificationHandler.buildNotification(
            title = title,
            subtitle = subtitle,
            isPlaying = isPlaying,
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
