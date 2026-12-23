package com.codershubinc.aaxion_mob.feature.music.player

import android.view.KeyEvent
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaActionReceiver
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaSessionConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicBackgroundConfigTest {

    @Test
    fun `background config defaults keep awake and worker enabled`() {
        val defaults = MusicBackgroundConfigState()
        assertTrue(defaults.keepAwakeEnabled)
        assertTrue(defaults.backgroundWorkerEnabled)
        assertEquals(0L, defaults.lastWorkerRunTs)
        assertEquals("Idle", defaults.lastWorkerStatus)
    }

    @Test
    fun `media button key codes map cleanly to media session actions`() {
        assertEquals(
            MediaSessionConstants.ACTION_PLAY_PAUSE,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_PLAY)
        )
        assertEquals(
            MediaSessionConstants.ACTION_PLAY_PAUSE,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_PAUSE)
        )
        assertEquals(
            MediaSessionConstants.ACTION_PLAY_PAUSE,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        )
        assertEquals(
            MediaSessionConstants.ACTION_PLAY_PAUSE,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_HEADSETHOOK)
        )
        assertEquals(
            MediaSessionConstants.ACTION_NEXT,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_NEXT)
        )
        assertEquals(
            MediaSessionConstants.ACTION_PREVIOUS,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        )
        assertEquals(
            MediaSessionConstants.ACTION_FORWARD,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        )
        assertEquals(
            MediaSessionConstants.ACTION_REWIND,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_REWIND)
        )
        assertEquals(
            MediaSessionConstants.ACTION_STOP,
            MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_MEDIA_STOP)
        )
        assertNull(MediaActionReceiver.resolveMediaKeyAction(KeyEvent.KEYCODE_VOLUME_UP))
    }
}
