package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler

/**
 * Handles action clicks from the system Media Notification shade, PiP controls,
 * and hardware/Bluetooth media button broadcasts. Can wake background music playback anytime.
 */
open class MediaActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val resolvedAction = resolveAction(intent) ?: return
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        val isVlcActive = vlc.inAppPlayerRequest.value != null ||
            vlc.getInAppController() != null ||
            (vlcSession != null && vlcSession.isVisible)
        val musicHandler = MusicPlayerHandler.getInstance(context)
        val mediaPlayerMgr = MediaPlayerManager.getInstance(context)

        when {
            isVlcActive -> {
                when (resolvedAction) {
                    MediaSessionConstants.ACTION_PLAY_PAUSE -> vlc.togglePlayPause()
                    MediaSessionConstants.ACTION_PREVIOUS,
                    MediaSessionConstants.ACTION_REWIND -> vlc.seekRelative(-10000L)
                    MediaSessionConstants.ACTION_NEXT,
                    MediaSessionConstants.ACTION_FORWARD -> vlc.seekRelative(10000L)
                    MediaSessionConstants.ACTION_STOP -> vlc.stopSession()
                }
            }
            musicHandler.state.value.isVisible -> {
                when (resolvedAction) {
                    MediaSessionConstants.ACTION_PLAY_PAUSE -> musicHandler.togglePlayPause()
                    MediaSessionConstants.ACTION_PREVIOUS -> {
                        if (musicHandler.hasPreviousTrack() || musicHandler.state.value.currentPositionMs > 3000L) {
                            musicHandler.playPrevious()
                        } else {
                            musicHandler.seekRelative(-10000L)
                        }
                    }
                    MediaSessionConstants.ACTION_NEXT -> {
                        if (musicHandler.hasNextTrack()) musicHandler.playNext() else musicHandler.seekRelative(10000L)
                    }
                    MediaSessionConstants.ACTION_REWIND -> musicHandler.seekRelative(-10000L)
                    MediaSessionConstants.ACTION_FORWARD -> musicHandler.seekRelative(10000L)
                    MediaSessionConstants.ACTION_STOP,
                    MediaSessionConstants.ACTION_DISMISS -> {
                        // Pause and release foreground wake locks while keeping last-played notification resumable
                        musicHandler.pause()
                    }
                }
            }
            mediaPlayerMgr.state.value.isVisible -> {
                when (resolvedAction) {
                    MediaSessionConstants.ACTION_PLAY_PAUSE -> mediaPlayerMgr.togglePlayPause()
                    MediaSessionConstants.ACTION_PREVIOUS -> {
                        if (mediaPlayerMgr.hasPreviousTrack() || mediaPlayerMgr.state.value.currentPositionMs > 3000L) {
                            mediaPlayerMgr.playPrevious()
                        } else {
                            mediaPlayerMgr.seekRelative(-10000L)
                        }
                    }
                    MediaSessionConstants.ACTION_NEXT -> {
                        if (mediaPlayerMgr.hasNextTrack()) mediaPlayerMgr.playNext() else mediaPlayerMgr.seekRelative(10000L)
                    }
                    MediaSessionConstants.ACTION_REWIND -> mediaPlayerMgr.seekRelative(-10000L)
                    MediaSessionConstants.ACTION_FORWARD -> mediaPlayerMgr.seekRelative(10000L)
                    MediaSessionConstants.ACTION_STOP -> mediaPlayerMgr.close()
                    MediaSessionConstants.ACTION_DISMISS -> mediaPlayerMgr.pause()
                }
            }
            else -> {
                // Background / cold-state wake-up for persisted music queue or offline tracks
                val hasSavedQueue = RecentPlaybackManager.getInstance(context).savedAudioQueue.value != null
                val hasOffline = MusicOfflineCacheManager.getInstance(context).offlineRecords.value.isNotEmpty()
                if (hasSavedQueue || hasOffline) {
                    when (resolvedAction) {
                        MediaSessionConstants.ACTION_PLAY_PAUSE ->
                            MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_WAKE_PLAY)
                        MediaSessionConstants.ACTION_NEXT ->
                            MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_NEXT)
                        MediaSessionConstants.ACTION_PREVIOUS ->
                            MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_PREVIOUS)
                        MediaSessionConstants.ACTION_REWIND ->
                            MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_REWIND)
                        MediaSessionConstants.ACTION_FORWARD ->
                            MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_FORWARD)
                        MediaSessionConstants.ACTION_STOP,
                        MediaSessionConstants.ACTION_DISMISS ->
                            MusicPlaybackService.detachOnPause(context)
                    }
                }
            }
        }
    }

    private fun resolveAction(intent: Intent): String? {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return intent.action
        val event = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        } ?: return null
        if (event.action != KeyEvent.ACTION_DOWN) return null
        return resolveMediaKeyAction(event.keyCode)
    }

    companion object {
        internal fun resolveMediaKeyAction(keyCode: Int): String? = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> MediaSessionConstants.ACTION_PLAY_PAUSE
            KeyEvent.KEYCODE_MEDIA_NEXT -> MediaSessionConstants.ACTION_NEXT
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> MediaSessionConstants.ACTION_PREVIOUS
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> MediaSessionConstants.ACTION_FORWARD
            KeyEvent.KEYCODE_MEDIA_REWIND -> MediaSessionConstants.ACTION_REWIND
            KeyEvent.KEYCODE_MEDIA_STOP -> MediaSessionConstants.ACTION_STOP
            else -> null
        }
    }
}
