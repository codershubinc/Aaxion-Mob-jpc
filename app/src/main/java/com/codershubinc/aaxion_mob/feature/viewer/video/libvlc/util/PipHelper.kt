package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaActionReceiver
import com.codershubinc.aaxion_mob.core.media.mediasession.MediaSessionConstants

/**
 * Helper for building Android Picture-in-Picture (PiP) parameters, remote playback actions,
 * and safe aspect ratio clamping within Android platform constraints.
 */
object PipHelper {

    private const val MIN_SAFE_RATIO = 0.42
    private const val MAX_SAFE_RATIO = 2.38

    private const val REQ_PIP_REWIND = 3001
    private const val REQ_PIP_PLAY_PAUSE = 3002
    private const val REQ_PIP_FORWARD = 3003

    fun isPipSupported(context: Context): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    /**
     * Computes a safe (width, height) aspect ratio pair clamped within Android's PiP limits
     * (~1:2.39 to 2.39:1), defaulting to 16:9 when video dimensions are unknown.
     */
    fun computeClampedAspectRatio(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 16 to 9
        val ratio = width.toDouble() / height.toDouble()
        return when {
            ratio > MAX_SAFE_RATIO -> 238 to 100
            ratio < MIN_SAFE_RATIO -> 100 to 238
            else -> width to height
        }
    }

    fun buildPipParams(
        context: Context,
        isPlaying: Boolean,
        videoWidth: Int,
        videoHeight: Int,
        sourceRectHint: Rect? = null,
        autoEnterEnabled: Boolean = true
    ): PictureInPictureParams {
        val (safeW, safeH) = computeClampedAspectRatio(videoWidth, videoHeight)
        val actions = listOf(
            buildRemoteAction(
                context = context,
                iconRes = R.drawable.ic_pip_replay_10,
                title = "Rewind 10s",
                action = MediaSessionConstants.ACTION_REWIND,
                requestCode = REQ_PIP_REWIND
            ),
            buildRemoteAction(
                context = context,
                iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
                title = if (isPlaying) "Pause" else "Play",
                action = MediaSessionConstants.ACTION_PLAY_PAUSE,
                requestCode = REQ_PIP_PLAY_PAUSE
            ),
            buildRemoteAction(
                context = context,
                iconRes = R.drawable.ic_pip_forward_10,
                title = "Forward 10s",
                action = MediaSessionConstants.ACTION_FORWARD,
                requestCode = REQ_PIP_FORWARD
            )
        )

        return PictureInPictureParams.Builder().apply {
            setAspectRatio(Rational(safeW, safeH))
            setActions(actions)
            if (sourceRectHint != null && !sourceRectHint.isEmpty) {
                setSourceRectHint(sourceRectHint)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setAutoEnterEnabled(autoEnterEnabled)
                setSeamlessResizeEnabled(true)
            }
        }.build()
    }

    fun buildDisabledAutoEnterParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return PictureInPictureParams.Builder()
            .setAutoEnterEnabled(false)
            .build()
    }

    private fun buildRemoteAction(
        context: Context,
        iconRes: Int,
        title: String,
        action: String,
        requestCode: Int
    ): RemoteAction {
        val intent = Intent(context, MediaActionReceiver::class.java).apply {
            this.action = action
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return RemoteAction(
            Icon.createWithResource(context, iconRes),
            title,
            title,
            pendingIntent
        )
    }
}
