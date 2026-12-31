package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.Context
import android.media.session.MediaSession
import android.os.Bundle
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler

/**
 * Handles incoming transport controls from system MediaSession (Bluetooth, Lockscreen, Android Auto).
 * Intelligently routes actions to the currently active playback engine (In-App VLC, Dedicated Music Handler, or Video Island).
 */
class MediaSessionCallbackHandler(
    private val context: Context,
    private val onClearSession: () -> Unit
) : MediaSession.Callback() {

    private fun musicHandler() = MusicPlayerHandler.getInstance(context)
    private fun isMusicActive(): Boolean = musicHandler().state.value.isVisible
    private fun canWakeMusic(): Boolean =
        RecentPlaybackManager.getInstance(context).savedAudioQueue.value != null ||
            MusicOfflineCacheManager.getInstance(context).offlineRecords.value.isNotEmpty()

    override fun onPlay() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.play()
            isMusicActive() -> musicHandler().play()
            MediaPlayerManager.getInstance(context).state.value.isVisible -> MediaPlayerManager.getInstance(context).play()
            canWakeMusic() -> MusicPlaybackService.wakeAndPlay(context)
        }
    }

    override fun onPause() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.pause()
            isMusicActive() -> musicHandler().pause()
            MediaPlayerManager.getInstance(context).state.value.isVisible -> MediaPlayerManager.getInstance(context).pause()
            else -> MusicPlaybackService.detachOnPause(context)
        }
    }

    override fun onSkipToNext() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.seekRelative(10000L)
            isMusicActive() -> {
                val handler = musicHandler()
                when {
                    handler.hasNextTrack() -> handler.playNext()
                    else -> handler.seekRelative(10000L)
                }
            }
            MediaPlayerManager.getInstance(context).state.value.isVisible -> {
                val mgr = MediaPlayerManager.getInstance(context)
                if (mgr.hasNextTrack()) mgr.playNext() else mgr.seekRelative(10000L)
            }
            canWakeMusic() -> MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_NEXT)
        }
    }

    override fun onSkipToPrevious() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.seekRelative(-10000L)
            isMusicActive() -> {
                val handler = musicHandler()
                if (handler.hasPreviousTrack() || handler.state.value.currentPositionMs > 3000L) {
                    handler.playPrevious()
                } else {
                    handler.seekRelative(-10000L)
                }
            }
            MediaPlayerManager.getInstance(context).state.value.isVisible -> {
                val mgr = MediaPlayerManager.getInstance(context)
                if (mgr.hasPreviousTrack()) mgr.playPrevious() else mgr.seekRelative(-10000L)
            }
            canWakeMusic() -> MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_PREVIOUS)
        }
    }

    override fun onSeekTo(pos: Long) {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> {
                val diff = pos - vlcSession.meta.positionMs
                vlc.seekRelative(diff)
            }
            isMusicActive() -> musicHandler().seekTo(pos)
            MediaPlayerManager.getInstance(context).state.value.isVisible -> MediaPlayerManager.getInstance(context).seekTo(pos)
            canWakeMusic() -> {
                RecentPlaybackManager.getInstance(context).savedAudioQueue.value?.let { saved ->
                    RecentPlaybackManager.getInstance(context).updateAudioQueueProgress(
                        index = saved.currentIndex,
                        positionMs = pos.coerceAtLeast(0L),
                        durationMs = saved.durationMs
                    )
                }
                musicHandler().restoreLastPlayedNotificationIfIdle()
            }
        }
    }

    override fun onFastForward() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.seekRelative(10000L)
            isMusicActive() -> musicHandler().seekRelative(10000L)
            MediaPlayerManager.getInstance(context).state.value.isVisible -> MediaPlayerManager.getInstance(context).seekRelative(10000L)
            canWakeMusic() -> MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_FORWARD)
        }
    }

    override fun onRewind() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.seekRelative(-10000L)
            isMusicActive() -> musicHandler().seekRelative(-10000L)
            MediaPlayerManager.getInstance(context).state.value.isVisible -> MediaPlayerManager.getInstance(context).seekRelative(-10000L)
            canWakeMusic() -> MusicPlaybackService.wakeWithAction(context, MusicPlaybackService.ACTION_REWIND)
        }
    }

    override fun onCustomAction(action: String, extras: Bundle?) {
        when (action) {
            MediaSessionConstants.ACTION_REWIND -> onRewind()
            MediaSessionConstants.ACTION_FORWARD -> onFastForward()
            MediaSessionConstants.ACTION_STOP -> onStop()
        }
    }

    override fun onStop() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        when {
            vlcSession != null && vlcSession.isVisible -> vlc.stopSession()
            isMusicActive() -> {
                // Keep the paused last-played media notification alive so playback can resume anytime
                musicHandler().pause()
            }
            MediaPlayerManager.getInstance(context).state.value.isVisible -> {
                MediaPlayerManager.getInstance(context).close()
                onClearSession()
            }
            else -> MusicPlaybackService.detachOnPause(context)
        }
    }
}
