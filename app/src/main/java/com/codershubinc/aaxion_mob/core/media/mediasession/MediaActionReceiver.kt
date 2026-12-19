package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler

/**
 * Handles action clicks from the system Media Notification shade.
 */
open class MediaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        val isVlcActive = vlcSession != null && vlcSession.isVisible
        val musicHandler = MusicPlayerHandler.getInstance(context)

        when {
            isVlcActive -> {
                when (intent.action) {
                    MediaSessionConstants.ACTION_PLAY_PAUSE -> vlc.togglePlayPause()
                    MediaSessionConstants.ACTION_PREVIOUS,
                    MediaSessionConstants.ACTION_REWIND -> vlc.seekRelative(-10000L)
                    MediaSessionConstants.ACTION_NEXT,
                    MediaSessionConstants.ACTION_FORWARD -> vlc.seekRelative(10000L)
                    MediaSessionConstants.ACTION_STOP -> vlc.stopSession()
                }
            }
            musicHandler.state.value.isVisible -> {
                when (intent.action) {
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
                    MediaSessionConstants.ACTION_STOP -> musicHandler.close()
                }
            }
            else -> {
                val manager = MediaPlayerManager.getInstance(context)
                when (intent.action) {
                    MediaSessionConstants.ACTION_PLAY_PAUSE -> manager.togglePlayPause()
                    MediaSessionConstants.ACTION_PREVIOUS -> {
                        if (manager.hasPreviousTrack() || manager.state.value.currentPositionMs > 3000L) {
                            manager.playPrevious()
                        } else {
                            manager.seekRelative(-10000L)
                        }
                    }
                    MediaSessionConstants.ACTION_NEXT -> {
                        if (manager.hasNextTrack()) manager.playNext() else manager.seekRelative(10000L)
                    }
                    MediaSessionConstants.ACTION_REWIND -> manager.seekRelative(-10000L)
                    MediaSessionConstants.ACTION_FORWARD -> manager.seekRelative(10000L)
                    MediaSessionConstants.ACTION_STOP -> manager.close()
                }
            }
        }
    }
}
