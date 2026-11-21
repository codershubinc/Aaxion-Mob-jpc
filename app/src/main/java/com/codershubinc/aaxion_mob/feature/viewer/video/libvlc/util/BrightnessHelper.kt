package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import android.view.WindowManager

/**
 * Utility for reading and dynamically adjusting the screen brightness of the current window.
 */
object BrightnessHelper {

    /**
     * Resolves the enclosing [Activity] from a given [Context].
     */
    fun findActivity(context: Context): Activity? {
        var currentContext = context
        while (currentContext is ContextWrapper) {
            if (currentContext is Activity) return currentContext
            currentContext = currentContext.baseContext
        }
        return null
    }

    /**
     * Retrieves the current brightness as a normalized float [0f..1f].
     */
    fun getScreenBrightness(context: Context): Float {
        val activity = findActivity(context) ?: return 0.5f
        val window = activity.window ?: return 0.5f
        val lp = window.attributes
        if (lp.screenBrightness in 0f..1f) {
            return lp.screenBrightness
        }

        // Fallback to system brightness
        return try {
            val systemBrightness = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128
            )
            (systemBrightness / 255f).coerceIn(0.01f, 1f)
        } catch (_: Exception) {
            0.5f
        }
    }

    /**
     * Updates the window brightness directly without requiring system write settings permission.
     * @param brightness normalized value in [0.01f..1.0f].
     */
    fun setScreenBrightness(context: Context, brightness: Float) {
        val activity = findActivity(context) ?: return
        val window = activity.window ?: return
        val lp = window.attributes
        lp.screenBrightness = brightness.coerceIn(0.01f, 1.0f)
        window.attributes = lp
    }

    /**
     * Restores default system-managed screen brightness upon closing the player.
     */
    fun restoreDefaultBrightness(context: Context) {
        val activity = findActivity(context) ?: return
        val window = activity.window ?: return
        val lp = window.attributes
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = lp
    }
}
