package com.codershubinc.aaxion_mob.core.media.mediasession

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.os.Build
import com.codershubinc.aaxion_mob.MainActivity
import com.codershubinc.aaxion_mob.R

/**
 * Encapsulates Android Media Notification creation, channel lifecycle,
 * and dispatching transport controls with lockscreen visibility.
 */
class MediaNotificationHandler(
    private val context: Context,
    private val mediaSession: MediaSession
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                MediaSessionConstants.CHANNEL_ID,
                "Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Aaxion media playback controls and background streaming status"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Builds a system MediaStyle notification for foreground service promotion or updates.
     */
    fun buildNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artworkBitmap: Bitmap?
    ): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = if (isPlaying) {
            val prevIntent = Intent(MediaSessionConstants.ACTION_PREVIOUS).setPackage(context.packageName)
            PendingIntent.getBroadcast(
                context,
                5,
                prevIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val svcIntent = Intent(context, com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService::class.java).apply {
                action = com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService.ACTION_PREVIOUS
            }
            PendingIntent.getForegroundService(
                context,
                5,
                svcIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val rewPending = if (isPlaying) {
            val rewIntent = Intent(MediaSessionConstants.ACTION_REWIND).setPackage(context.packageName)
            PendingIntent.getBroadcast(
                context,
                1,
                rewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val svcIntent = Intent(context, com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService::class.java).apply {
                action = com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService.ACTION_REWIND
            }
            PendingIntent.getForegroundService(
                context,
                1,
                svcIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val playPausePending = if (isPlaying) {
            val playPauseIntent = Intent(MediaSessionConstants.ACTION_PLAY_PAUSE).setPackage(context.packageName)
            PendingIntent.getBroadcast(
                context,
                2,
                playPauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val wakeIntent = Intent(context, com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService::class.java).apply {
                action = com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService.ACTION_WAKE_PLAY
            }
            PendingIntent.getForegroundService(
                context,
                2,
                wakeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val fwdPending = if (isPlaying) {
            val fwdIntent = Intent(MediaSessionConstants.ACTION_FORWARD).setPackage(context.packageName)
            PendingIntent.getBroadcast(
                context,
                3,
                fwdIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val svcIntent = Intent(context, com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService::class.java).apply {
                action = com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService.ACTION_FORWARD
            }
            PendingIntent.getForegroundService(
                context,
                3,
                svcIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val nextPending = if (isPlaying) {
            val nextIntent = Intent(MediaSessionConstants.ACTION_NEXT).setPackage(context.packageName)
            PendingIntent.getBroadcast(
                context,
                6,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val svcIntent = Intent(context, com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService::class.java).apply {
                action = com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService.ACTION_NEXT
            }
            PendingIntent.getForegroundService(
                context,
                6,
                svcIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val dismissIntent = Intent(MediaSessionConstants.ACTION_DISMISS).setPackage(context.packageName)
        val dismissPending = PendingIntent.getBroadcast(
            context,
            4,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notifBuilder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, MediaSessionConstants.CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        notifBuilder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openPending)
            .setDeleteIntent(dismissPending)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, android.R.drawable.ic_media_previous),
                    "Previous",
                    prevPending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(
                        context,
                        if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                    ),
                    if (isPlaying) "Pause" else "Play",
                    playPausePending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, android.R.drawable.ic_media_next),
                    "Next",
                    nextPending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, android.R.drawable.ic_media_rew),
                    "-10s",
                    rewPending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, android.R.drawable.ic_media_ff),
                    "+10s",
                    fwdPending
                ).build()
            )
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )

        if (artworkBitmap != null) {
            notifBuilder.setLargeIcon(artworkBitmap)
        }

        return notifBuilder.build()
    }

    /**
     * Builds and posts the system notification with transport controls and lockscreen artwork.
     */
    fun postNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artworkBitmap: Bitmap?
    ) {
        try {
            notificationManager.notify(
                MediaSessionConstants.NOTIFICATION_ID,
                buildNotification(title, subtitle, isPlaying, artworkBitmap)
            )
        } catch (_: Exception) {}
    }

    /**
     * Cancels the active playback notification.
     */
    fun cancelNotification() {
        try {
            notificationManager.cancel(MediaSessionConstants.NOTIFICATION_ID)
        } catch (_: Exception) {}
    }
}
