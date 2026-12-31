package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.Context
import android.content.Intent

/**
 * Dedicated exported receiver strictly accepting system/Bluetooth [Intent.ACTION_MEDIA_BUTTON]
 * broadcasts while keeping internal notification action intents non-exported in [MediaActionReceiver].
 */
class MediaButtonReceiver : MediaActionReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        super.onReceive(context, intent)
    }
}
