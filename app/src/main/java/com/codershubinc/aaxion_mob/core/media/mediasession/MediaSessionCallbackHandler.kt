package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.Context
import android.media.session.MediaSession
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager

/**
 * Handles incoming transport controls from system MediaSession (Bluetooth, Lockscreen, Android Auto).
 * Intelligently routes actions to the currently active playback engine (In-App VLC, External VLC, or Audio Player).
 */
class MediaSessionCallbackHandler(
    private val context: Context,
    private val onClearSession: () -> Unit
) : MediaSession.Callback() {

    override fun onPlay() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.play()
        } else {
            MediaPlayerManager.getInstance(context).play()
        }
    }

    override fun onPause() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.pause()
        } else {
            MediaPlayerManager.getInstance(context).pause()
        }
    }

    override fun onSkipToNext() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.seekRelative(10000L)
        } else {
            val mgr = MediaPlayerManager.getInstance(context)
            if (mgr.hasNextTrack()) {
                mgr.playNext()
            } else {
                mgr.seekRelative(10000L)
            }
        }
    }

    override fun onSkipToPrevious() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.seekRelative(-10000L)
        } else {
            val mgr = MediaPlayerManager.getInstance(context)
            if (mgr.hasPreviousTrack()) {
                mgr.playPrevious()
            } else {
                mgr.seekRelative(-10000L)
            }
        }
    }

    override fun onSeekTo(pos: Long) {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            val diff = pos - vlcSession.meta.positionMs
            vlc.seekRelative(diff)
        } else {
            MediaPlayerManager.getInstance(context).seekTo(pos)
        }
    }

    override fun onFastForward() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.seekRelative(10000L)
        } else {
            MediaPlayerManager.getInstance(context).seekRelative(10000L)
        }
    }

    override fun onRewind() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.seekRelative(-10000L)
        } else {
            MediaPlayerManager.getInstance(context).seekRelative(-10000L)
        }
    }

    override fun onStop() {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        if (vlcSession != null && vlcSession.isVisible) {
            vlc.stopSession()
        } else {
            MediaPlayerManager.getInstance(context).close()
            onClearSession()
        }
    }
}
