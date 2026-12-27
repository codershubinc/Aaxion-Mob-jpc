package com.codershubinc.aaxion_mob.feature.music

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Translucent share-target activity invoked from external apps (such as YouTube Music).
 * Extracts the shared URL, dispatches [MusicDownloadService] in the background, and
 * immediately finishes so the user returns directly to the calling app.
 */
class ShareAddMusicActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent?.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: intent?.dataString
        val sharedUrl = extractSharedMusicUrl(sharedText)

        if (!sharedUrl.isNullOrBlank()) {
            val serviceIntent = Intent(this, MusicDownloadService::class.java).apply {
                putExtra(MusicDownloadService.EXTRA_MUSIC_URL, sharedUrl)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            Toast.makeText(
                applicationContext,
                "Adding to Aaxion Music in background...",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                applicationContext,
                "No valid music link found to download.",
                Toast.LENGTH_SHORT
            ).show()
        }

        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
