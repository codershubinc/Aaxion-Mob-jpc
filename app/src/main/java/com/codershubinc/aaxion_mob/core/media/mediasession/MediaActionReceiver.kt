package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager

/**
 * Handles action clicks from the system Media Notification shade.
 */
open class MediaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val vlc = VlcPlayerManager.getInstance(context)
        val vlcSession = vlc.activeSession.value
        val isVlcActive = vlcSession != null && vlcSession.isVisible

        if (isVlcActive) {
            when (intent.action) {
                MediaSessionConstants.ACTION_PLAY_PAUSE -> vlc.togglePlayPause()
                MediaSessionConstants.ACTION_REWIND -> vlc.seekRelative(-10000L)
                MediaSessionConstants.ACTION_FORWARD -> vlc.seekRelative(10000L)
                MediaSessionConstants.ACTION_STOP -> vlc.stopSession()
            }
        } else {
            val manager = MediaPlayerManager.getInstance(context)
            when (intent.action) {
                MediaSessionConstants.ACTION_PLAY_PAUSE -> manager.togglePlayPause()
                MediaSessionConstants.ACTION_REWIND -> manager.seekRelative(-10000L)
                MediaSessionConstants.ACTION_FORWARD -> manager.seekRelative(10000L)
                MediaSessionConstants.ACTION_STOP -> manager.close()
            }
        }
    }
}
