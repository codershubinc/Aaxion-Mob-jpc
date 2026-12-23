package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaFormat
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import android.util.Log
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.formatAudioSpecLabel
import java.util.concurrent.atomic.AtomicLong

/**
 * Process-wide singleton wrapper around a single reusable Android [MediaPlayer] instance.
 * Guarantees at the native layer that two audio tracks can never prepare or play concurrently.
 */
internal class GlobalAudioEngine(private val appContext: Context) {

    private val lock = Any()
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .build()

    @Volatile
    private var globalPlayer: MediaPlayer? = null

    @Volatile
    private var activeDataSource: RangeHttpMediaDataSource? = null

    private var activeFocusRequest: AudioFocusRequest? = null
    private var pausedByFocusLoss: Boolean = false
    private var onFocusLostPause: (() -> Unit)? = null
    private var onFocusGainedResume: (() -> Unit)? = null

    val generation = AtomicLong(0L)

    @Volatile
    var pauseBeforePrepared: Boolean = false

    @Volatile
    private var desiredSpeed: Float = 1.0f

    @Volatile
    private var onSeekCompletedCallback: (() -> Unit)? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isCurrentlyPlaying()) {
                    pausedByFocusLoss = focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    onFocusLostPause?.invoke()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                synchronized(lock) {
                    runCatching { globalPlayer?.setVolume(0.25f, 0.25f) }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                synchronized(lock) {
                    runCatching { globalPlayer?.setVolume(1.0f, 1.0f) }
                }
                if (pausedByFocusLoss) {
                    pausedByFocusLoss = false
                    onFocusGainedResume?.invoke()
                }
            }
        }
    }

    fun registerFocusCallbacks(onPause: () -> Unit, onResume: () -> Unit) {
        onFocusLostPause = onPause
        onFocusGainedResume = onResume
    }

    /**
     * Immediately bumps the active session token and resets the single global player instance
     * so any in-flight asynchronous prepare or previous playback stops at once.
     */
    fun beginNewGenerationAndReset(): Long {
        val token = generation.incrementAndGet()
        pauseBeforePrepared = false
        pausedByFocusLoss = false
        synchronized(lock) {
            closeActiveDataSourceLocked()
            globalPlayer?.let { mp ->
                safeStopAndReset(mp)
            }
        }
        return token
    }

    /**
     * Reuses the single global [MediaPlayer] (creating it once lazily if needed) and starts
     * asynchronous preparation guarded strictly by [sessionToken].
     */
    fun prepareAndPlay(
        sessionToken: Long,
        file: FileItem,
        streamUrl: String,
        authToken: String?,
        isLooping: Boolean,
        playbackSpeed: Float,
        initialSeekMs: Long = 0L,
        rangeDataSource: RangeHttpMediaDataSource? = null,
        onPrepared: (durationMs: Long, specLabel: String, autoStarted: Boolean) -> Unit,
        onBufferingChanged: ((Boolean) -> Unit)? = null,
        onCompletion: () -> Unit,
        onError: (what: Int, extra: Int) -> Unit
    ) {
        if (generation.get() != sessionToken) {
            runCatching { rangeDataSource?.close() }
            return
        }

        synchronized(lock) {
            if (generation.get() != sessionToken) {
                runCatching { rangeDataSource?.close() }
                return
            }

            val mp = obtainReadyPlayerLocked()
            closeActiveDataSourceLocked()
            activeDataSource = rangeDataSource

            mp.setAudioAttributes(audioAttributes)
            runCatching { mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK) }
            runCatching { mp.setVolume(1.0f, 1.0f) }

            val uri = Uri.parse(streamUrl)
            Log.d(
                TAG,
                "prepareAndPlay gen=$sessionToken file=${file.rawPath} url=${redactUrlForLog(streamUrl)} scheme=${uri.scheme} useRangeSource=${rangeDataSource != null} hasAuthHeader=${!authToken.isNullOrBlank()} initialSeekMs=$initialSeekMs"
            )
            try {
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    mp.setDataSource(uri.path!!)
                } else if (rangeDataSource != null) {
                    mp.setDataSource(rangeDataSource)
                } else if (!authToken.isNullOrBlank()) {
                    mp.setDataSource(appContext, uri, mapOf("Authorization" to "Bearer $authToken"))
                } else {
                    mp.setDataSource(appContext, uri)
                }
            } catch (e: Exception) {
                closeActiveDataSourceLocked()
                Log.e(
                    TAG,
                    "setDataSource failed gen=$sessionToken file=${file.rawPath} url=${redactUrlForLog(streamUrl)}: ${e.message}",
                    e
                )
                throw e
            }

            mp.setOnPreparedListener { preparedPlayer ->
                if (generation.get() != sessionToken || preparedPlayer !== globalPlayer) {
                    safeStopAndReset(preparedPlayer)
                    return@setOnPreparedListener
                }

                val durationMs = runCatching { preparedPlayer.duration.toLong().coerceAtLeast(0L) }
                    .getOrDefault(0L)
                val knownTotalSize = activeDataSource?.knownTotalSize() ?: -1L
                val specLabel = extractPreparedAudioSpec(preparedPlayer, file, durationMs, knownTotalSize)
                runCatching { preparedPlayer.isLooping = isLooping }
                desiredSpeed = playbackSpeed

                if (initialSeekMs > 0L && (durationMs <= 0L || initialSeekMs < durationMs)) {
                    runCatching { preparedPlayer.seekTo(initialSeekMs.toInt()) }
                }

                val shouldAutoStart = !pauseBeforePrepared
                if (shouldAutoStart) {
                    requestAudioFocus()
                    runCatching { preparedPlayer.start() }
                    // Apply playbackParams only when active so Android MediaPlayer doesn't auto-start while paused
                    if (desiredSpeed != 1.0f) {
                        applySpeedSafely(preparedPlayer, desiredSpeed)
                    }
                }
                Log.d(
                    TAG,
                    "onPrepared gen=$sessionToken durationMs=$durationMs spec='$specLabel' autoStart=$shouldAutoStart speed=$desiredSpeed"
                )
                onPrepared(durationMs, specLabel, shouldAutoStart)
            }

            mp.setOnInfoListener { infoPlayer, what, extra ->
                if (generation.get() == sessionToken && infoPlayer === globalPlayer) {
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> onBufferingChanged?.invoke(true)
                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> onBufferingChanged?.invoke(false)
                        else -> Log.d(TAG, "onInfo gen=$sessionToken what=${decodeMediaInfoWhat(what)}($what) extra=$extra")
                    }
                }
                false
            }

            mp.setOnSeekCompleteListener { seekPlayer ->
                if (generation.get() == sessionToken && seekPlayer === globalPlayer) {
                    onSeekCompletedCallback?.invoke()
                }
            }

            mp.setOnCompletionListener { completedPlayer ->
                if (generation.get() != sessionToken || completedPlayer !== globalPlayer) {
                    return@setOnCompletionListener
                }
                Log.d(TAG, "onCompletion gen=$sessionToken file=${file.rawPath}")
                onCompletion()
            }

            mp.setOnErrorListener { errorPlayer, what, extra ->
                val activeGen = generation.get()
                Log.e(
                    TAG,
                    "onError gen=$sessionToken activeGen=$activeGen samePlayer=${errorPlayer === globalPlayer} " +
                        "what=${decodeMediaErrorWhat(what)}($what) extra=${decodeMediaErrorExtra(extra)}($extra) " +
                        "file=${file.rawPath} url=${redactUrlForLog(streamUrl)}"
                )
                if (activeGen != sessionToken || errorPlayer !== globalPlayer) {
                    return@setOnErrorListener true
                }
                onError(what, extra)
                true
            }

            if (generation.get() == sessionToken) {
                mp.prepareAsync()
            }
        }
    }

    fun registerSeekCompleteCallback(callback: () -> Unit) {
        onSeekCompletedCallback = callback
    }

    fun start(): Boolean {
        return synchronized(lock) {
            val mp = globalPlayer ?: return@synchronized false
            pauseBeforePrepared = false
            requestAudioFocus()
            runCatching {
                if (!mp.isPlaying) {
                    mp.start()
                }
                if (desiredSpeed != 1.0f) {
                    applySpeedSafely(mp, desiredSpeed)
                }
                true
            }.getOrDefault(false)
        }
    }

    fun pause() {
        pauseBeforePrepared = true
        pausedByFocusLoss = false
        synchronized(lock) {
            val mp = globalPlayer ?: return@synchronized
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    fun seekTo(positionMs: Long, durationMs: Long): Long {
        val clamped = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        synchronized(lock) {
            val mp = globalPlayer ?: return clamped
            runCatching { mp.seekTo(clamped.toInt()) }
        }
        return clamped
    }

    fun setLooping(looping: Boolean) {
        synchronized(lock) {
            runCatching { globalPlayer?.isLooping = looping }
        }
    }

    fun setSpeed(speed: Float) {
        desiredSpeed = speed
        synchronized(lock) {
            val mp = globalPlayer ?: return@synchronized
            // Calling setPlaybackParams when paused resumes playback on Android MediaPlayer; defer until start()
            if (runCatching { mp.isPlaying }.getOrDefault(false)) {
                applySpeedSafely(mp, speed)
            }
        }
    }

    fun isCurrentlyPlaying(): Boolean {
        return synchronized(lock) {
            runCatching { globalPlayer?.isPlaying == true }.getOrDefault(false)
        }
    }

    fun currentPositionAndDuration(): Pair<Long, Long>? {
        return synchronized(lock) {
            val mp = globalPlayer ?: return@synchronized null
            runCatching {
                if (!mp.isPlaying) return@synchronized null
                val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                val dur = mp.duration.toLong().coerceAtLeast(0L)
                pos to dur
            }.getOrNull()
        }
    }

    fun stopAndReset() {
        generation.incrementAndGet()
        pauseBeforePrepared = false
        pausedByFocusLoss = false
        abandonAudioFocus()
        synchronized(lock) {
            closeActiveDataSourceLocked()
            globalPlayer?.let { mp -> safeStopAndReset(mp) }
        }
    }

    fun release() {
        generation.incrementAndGet()
        pauseBeforePrepared = false
        pausedByFocusLoss = false
        abandonAudioFocus()
        synchronized(lock) {
            closeActiveDataSourceLocked()
            globalPlayer?.let { mp ->
                safeStopAndReset(mp)
                runCatching { mp.release() }
            }
            globalPlayer = null
        }
    }

    private fun closeActiveDataSourceLocked() {
        val prev = activeDataSource ?: return
        activeDataSource = null
        runCatching { prev.close() }
    }

    private fun obtainReadyPlayerLocked(): MediaPlayer {
        val existing = globalPlayer
        if (existing != null) {
            val resetOk = safeStopAndReset(existing)
            if (resetOk) return existing
            runCatching { existing.release() }
        }
        return MediaPlayer().also { globalPlayer = it }
    }

    private fun safeStopAndReset(mp: MediaPlayer): Boolean {
        runCatching { mp.setOnPreparedListener(null) }
        runCatching { mp.setOnInfoListener(null) }
        runCatching { mp.setOnSeekCompleteListener(null) }
        runCatching { mp.setOnCompletionListener(null) }
        runCatching { mp.setOnErrorListener(null) }
        runCatching {
            if (mp.isPlaying) {
                mp.stop()
            }
        }
        return runCatching {
            mp.reset()
            true
        }.getOrDefault(false)
    }

    private fun applySpeedSafely(mp: MediaPlayer, speed: Float) {
        runCatching {
            val params = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
        }
    }

    private fun requestAudioFocus() {
        val mgr = audioManager ?: return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        activeFocusRequest = req
        runCatching { mgr.requestAudioFocus(req) }
    }

    private fun abandonAudioFocus() {
        val mgr = audioManager ?: return
        val req = activeFocusRequest ?: return
        activeFocusRequest = null
        runCatching { mgr.abandonAudioFocusRequest(req) }
    }

    private fun extractPreparedAudioSpec(
        player: MediaPlayer,
        file: FileItem,
        durationMs: Long,
        knownTotalSize: Long = -1L
    ): String {
        val codec = file.extension.uppercase().ifBlank { "AUDIO" }
        var sampleRate = 0
        var channels = 2
        var bitrateKbps = 0

        runCatching {
            val audioTrack = player.trackInfo?.firstOrNull {
                it.trackType == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO
            }
            val fmt = audioTrack?.format
            if (fmt != null) {
                if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    bitrateKbps = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                }
            }
        }

        val effectiveFileSize = maxOf(file.size, knownTotalSize)
        if (bitrateKbps <= 0 && effectiveFileSize > 0L && durationMs > 0L) {
            val est = ((effectiveFileSize * 8.0) / durationMs).toInt()
            if (est in 32..6000) bitrateKbps = est
        }

        return formatAudioSpecLabel(
            codec = codec,
            sampleRateHz = sampleRate,
            channelCount = channels,
            bitrateKbps = bitrateKbps
        )
    }

    companion object {
        private const val TAG = "GlobalAudioEngine"
        private val TOKEN_QUERY_REGEX = Regex("""([?&]tkn=)[^&]+""")

        fun redactUrlForLog(url: String): String {
            return TOKEN_QUERY_REGEX.replace(url, "$1***")
        }

        fun decodeMediaErrorWhat(what: Int): String = when (what) {
            MediaPlayer.MEDIA_ERROR_UNKNOWN -> "MEDIA_ERROR_UNKNOWN"
            MediaPlayer.MEDIA_ERROR_SERVER_DIED -> "MEDIA_ERROR_SERVER_DIED"
            else -> "WHAT_$what"
        }

        fun decodeMediaErrorExtra(extra: Int): String = when (extra) {
            MediaPlayer.MEDIA_ERROR_IO -> "MEDIA_ERROR_IO"
            MediaPlayer.MEDIA_ERROR_MALFORMED -> "MEDIA_ERROR_MALFORMED"
            MediaPlayer.MEDIA_ERROR_UNSUPPORTED -> "MEDIA_ERROR_UNSUPPORTED"
            MediaPlayer.MEDIA_ERROR_TIMED_OUT -> "MEDIA_ERROR_TIMED_OUT"
            Int.MIN_VALUE -> "UNKNOWN_ERROR"
            else -> "EXTRA_$extra"
        }

        fun decodeMediaInfoWhat(what: Int): String = when (what) {
            MediaPlayer.MEDIA_INFO_UNKNOWN -> "MEDIA_INFO_UNKNOWN"
            MediaPlayer.MEDIA_INFO_BUFFERING_START -> "BUFFERING_START"
            MediaPlayer.MEDIA_INFO_BUFFERING_END -> "BUFFERING_END"
            MediaPlayer.MEDIA_INFO_BAD_INTERLEAVING -> "BAD_INTERLEAVING"
            MediaPlayer.MEDIA_INFO_NOT_SEEKABLE -> "NOT_SEEKABLE"
            MediaPlayer.MEDIA_INFO_METADATA_UPDATE -> "METADATA_UPDATE"
            else -> "INFO_$what"
        }
    }
}
