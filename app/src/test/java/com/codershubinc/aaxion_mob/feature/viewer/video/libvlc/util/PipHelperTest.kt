package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PipHelperTest {

    @Test
    fun `unknown or non-positive video dimensions fall back to 16 by 9`() {
        assertEquals(16 to 9, PipHelper.computeClampedAspectRatio(0, 0))
        assertEquals(16 to 9, PipHelper.computeClampedAspectRatio(-1920, 1080))
        assertEquals(16 to 9, PipHelper.computeClampedAspectRatio(1920, 0))
    }

    @Test
    fun `standard 16 by 9 and 4 by 3 ratios are preserved`() {
        assertEquals(1920 to 1080, PipHelper.computeClampedAspectRatio(1920, 1080))
        assertEquals(1440 to 1080, PipHelper.computeClampedAspectRatio(1440, 1080))
        assertEquals(1080 to 1080, PipHelper.computeClampedAspectRatio(1080, 1080))
    }

    @Test
    fun `ultrawide aspect ratios are clamped within Android PiP bounds`() {
        assertEquals(238 to 100, PipHelper.computeClampedAspectRatio(3840, 1000))
        assertEquals(238 to 100, PipHelper.computeClampedAspectRatio(2100, 700))
    }

    @Test
    fun `vertical ultratall aspect ratios are clamped within Android PiP bounds`() {
        assertEquals(100 to 238, PipHelper.computeClampedAspectRatio(720, 2400))
        assertEquals(100 to 238, PipHelper.computeClampedAspectRatio(900, 2500))
    }
}
