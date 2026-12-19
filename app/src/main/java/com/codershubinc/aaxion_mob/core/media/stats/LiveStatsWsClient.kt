package com.codershubinc.aaxion_mob.core.media.stats

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

/**
 * Pure URL conversion helper converting `http(s)://host:port` into `ws(s)://host:port/api/v1/music/stats/ws?...`.
 */
internal fun buildStatsWebSocketUrl(baseUrl: String, deviceId: String, deviceName: String): String {
    val clean = baseUrl.trim().trimEnd('/')
    if (clean.isBlank()) return ""
    val wsBase = when {
        clean.startsWith("https://", ignoreCase = true) -> "wss://${clean.substring(8)}"
        clean.startsWith("http://", ignoreCase = true) -> "ws://${clean.substring(7)}"
        clean.startsWith("wss://", ignoreCase = true) || clean.startsWith("ws://", ignoreCase = true) -> clean
        else -> "ws://$clean"
    }
    val encId = URLEncoder.encode(deviceId, StandardCharsets.UTF_8.name())
    val encName = URLEncoder.encode(deviceName, StandardCharsets.UTF_8.name())
    return "$wsBase${ApiEndpoints.MUSIC_STATS.WS}?deviceId=$encId&deviceName=$encName"
}

/**
 * Live WebSocket client for real-time playback telemetry (`LIVE_TICK`, `SESSION_DELTA`,
 * `HELLO_SNAPSHOT`, `SESSION_ACK`, `STATS_UPDATED`, `RESUME_UPDATED`, `ARTWORK_NEEDED`, and remote `COMMAND`).
 * Gracefully stops reconnect attempts if the server returns `404`/`501` during HTTP upgrade.
 */
class LiveStatsWsClient(
    private val appContext: Context,
    private val syncManager: StatsSyncManager
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val gson = Gson()
    private val connected = AtomicBoolean(false)
    private val stoppedBy404 = AtomicBoolean(false)
    private val sentSnapshots = ConcurrentHashMap<String, Pair<Long, Boolean>>()

    @Volatile
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var pingJob: Job? = null
    private var reconnectAttempt = 0
    private var lastLiveTickSentAtMs = 0L
    private var lastLiveStatusSent = ""
    private var lastLiveSessionId = ""

    fun isConnected(): Boolean = connected.get()

    fun connectIfReady(forceReconnect: Boolean = false) {
        if (forceReconnect) {
            stoppedBy404.set(false)
            reconnectAttempt = 0
            disconnect()
        }
        if (stoppedBy404.get() || connected.get() || webSocket != null) return
        scope.launch {
            openSocket()
        }
    }

    fun disconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        pingJob?.cancel()
        pingJob = null
        connected.set(false)
        syncManager.onWsConnectionChanged(false)
        webSocket?.close(1000, "Client shutdown")
        webSocket = null
    }

    fun sendLiveTick(
        session: LocalPlaySession,
        playbackStatus: String,
        positionMs: Long,
        artworkUrlOrPath: String?,
        forceImmediate: Boolean = false
    ) {
        val ws = webSocket ?: return
        if (!connected.get()) return
        val now = System.currentTimeMillis()
        val stateChanged = (playbackStatus != lastLiveStatusSent) || (session.sessionId != lastLiveSessionId)
        if (!forceImmediate && !stateChanged && (now - lastLiveTickSentAtMs) < LIVE_TICK_THROTTLE_MS) {
            return
        }
        lastLiveTickSentAtMs = now
        lastLiveStatusSent = playbackStatus
        lastLiveSessionId = session.sessionId

        val artHash = artworkUrlOrPath?.takeIf { it.isNotBlank() }?.let {
            MusicArtworkCache.hashIdentifier(it)
        }.orEmpty()

        val payload = JSONObject().apply {
            put("type", "LIVE_TICK")
            put("sessionId", session.sessionId)
            put("songKey", session.songKey)
            put("playbackStatus", playbackStatus)
            put("title", session.title)
            put("artists", JSONArray(session.artists))
            put("album", session.album)
            put("trackId", session.trackId)
            put("positionMs", positionMs.coerceAtLeast(0L))
            put("durationMs", session.durationMs.coerceAtLeast(0L))
            put("listenedMs", session.listenedMs.coerceAtLeast(0L))
            put("sourceApp", session.sourceApp)
            if (artHash.isNotBlank()) put("artworkHash", artHash)
        }
        ws.send(payload.toString())
    }

    fun sendSessionDelta(session: LocalPlaySession) {
        val ws = webSocket ?: return
        if (!connected.get()) return
        sentSnapshots[session.sessionId] = Pair(session.listenedMs, session.countedPlay)
        val payload = JSONObject().apply {
            put("type", "SESSION_DELTA")
            put("eventId", session.sessionId)
            put("sessionId", session.sessionId)
            put("songKey", session.songKey)
            put("trackId", session.trackId)
            put("rawPath", session.rawPath)
            put("title", session.title)
            put("artists", JSONArray(session.artists))
            put("album", session.album)
            put("sourceApp", session.sourceApp)
            put("playedAtMs", session.startedAtMs)
            put("dateLocal", session.dateLocal)
            put("tzOffsetMin", session.tzOffsetMin)
            put("listenedMs", session.listenedMs)
            put("durationMs", session.durationMs)
            put("countedPlay", session.countedPlay)
            put("completed", session.completed)
        }
        ws.send(payload.toString())
    }

    private fun openSocket() {
        val base = ServerHandler.getServerUri(appContext)
        val token = TokenManager.getInstance(appContext).accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return

        val identity = DataStoreManager.getOrCreateStatsIdentity(appContext)
        val wsUrl = buildStatsWebSocketUrl(base, identity.deviceId, identity.deviceName)
        if (wsUrl.isBlank()) return

        val req = Request.Builder()
            .url(wsUrl)
            .header("Authorization", "Bearer $token")
            .build()

        webSocket = HttpClientFactory.baseClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                connected.set(true)
                reconnectAttempt = 0
                syncManager.onWsConnectionChanged(true)
                syncManager.onServerEndpointSupported()
                startPingLoop(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onSocketLost(code = code)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val httpCode = response?.code
                if (httpCode == 404 || httpCode == 501) {
                    stoppedBy404.set(true)
                    this@LiveStatsWsClient.webSocket = null
                    connected.set(false)
                    pingJob?.cancel()
                    syncManager.onServerEndpointMissing()
                    return
                }
                if (httpCode == 401) {
                    scope.launch {
                        TokenManager.getInstance(appContext).handleUnauthorizedAndRegenerate(base)
                        onSocketLost(code = 401)
                    }
                    return
                }
                onSocketLost(code = httpCode ?: -1)
            }
        })
    }

    private fun startPingLoop(socket: WebSocket) {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive && connected.get()) {
                delay(WS_PING_INTERVAL_MS)
                if (!connected.get()) break
                val ping = JSONObject().apply {
                    put("type", "PING")
                    put("ts", System.currentTimeMillis())
                }
                socket.send(ping.toString())
            }
        }
    }

    private fun onSocketLost(code: Int) {
        webSocket = null
        pingJob?.cancel()
        pingJob = null
        connected.set(false)
        syncManager.onWsConnectionChanged(false)
        if (stoppedBy404.get() || code == 1000) return

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val baseDelayMs = (2_000L * (1L shl reconnectAttempt.coerceAtMost(5))).coerceAtMost(60_000L)
            val jitter = Random.nextLong(200L, 1200L)
            reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(10)
            delay(baseDelayMs + jitter)
            openSocket()
        }
    }

    private fun handleIncomingMessage(text: String) {
        runCatching {
            val json = JSONObject(text)
            when (json.optString("type").uppercase()) {
                "HELLO_SNAPSHOT" -> {
                    val serverTime = json.optLong("serverTimeMs", System.currentTimeMillis())
                    syncManager.onWsHelloSnapshot(serverTime)
                }
                "SESSION_ACK" -> {
                    val ackArr = json.optJSONArray("ackedIds") ?: JSONArray()
                    val ids = buildList {
                        for (i in 0 until ackArr.length()) {
                            val id = ackArr.optString(i)
                            if (id.isNotBlank()) add(id)
                        }
                    }
                    val missingArr = json.optJSONArray("missingArtworkSongIds")
                    if (missingArr != null) {
                        for (i in 0 until missingArr.length()) {
                            val songId = missingArr.optString(i)
                            if (songId.isNotBlank()) syncManager.uploadArtworkForSongKey(songId)
                        }
                    }
                    MusicStatsDb.getInstance(appContext).markSessionsAcked(ids, sentSnapshots)
                    ids.forEach { sentSnapshots.remove(it) }
                }
                "STATS_UPDATED" -> {
                    val summaryJson = json.optJSONObject("summary")
                    val summary = if (summaryJson != null) {
                        runCatching {
                            gson.fromJson(summaryJson.toString(), MusicStatsSummaryResponse::class.java)
                        }.getOrNull()
                    } else null
                    syncManager.onWsStatsUpdated(summary)
                }
                "RESUME_UPDATED" -> {
                    val itemJson = json.optJSONObject("item") ?: return
                    val dto = runCatching {
                        gson.fromJson(itemJson.toString(), PlaybackSyncItemDto::class.java)
                    }.getOrNull() ?: return
                    RecentPlaybackManager.getInstance(appContext).applyRemotePlaybackItem(
                        VideoPlaybackMeta(
                            rawPath = dto.rawPath,
                            title = dto.title,
                            streamUrl = "",
                            durationMs = dto.durationMs,
                            positionMs = dto.positionMs,
                            fileSize = dto.fileSize,
                            lastWatchedTs = dto.updatedAtMs,
                            source = "REMOTE_WS",
                            dirty = false,
                            mediaType = dto.mediaType,
                            isWatched = dto.isWatched,
                            artworkHint = VideoPlaybackMeta.sanitizeArtworkHint(dto.artworkHint),
                            audioDelayUs = dto.audioDelayUs,
                            subtitleDelayUs = dto.subtitleDelayUs,
                            subtitle = dto.subtitle,
                            musicTrackId = dto.musicTrackId
                        )
                    )
                }
                "ARTWORK_NEEDED" -> {
                    val songId = json.optString("songId").ifBlank { json.optString("songKey") }
                    if (songId.isNotBlank()) {
                        syncManager.uploadArtworkForSongKey(songId)
                    }
                }
                "COMMAND" -> {
                    val action = json.optString("action").ifBlank { json.optString("command") }
                    val seekMs = json.optLong("positionMs", -1L)
                    dispatchRemoteCommand(action, seekMs)
                }
            }
        }
    }

    private fun dispatchRemoteCommand(action: String, seekMs: Long) {
        val musicHandler = MusicPlayerHandler.getInstance(appContext)
        val musicActive = musicHandler.state.value.isVisible
        when (action.trim().lowercase()) {
            "playpause", "toggle" -> {
                if (musicActive) {
                    musicHandler.togglePlayPause()
                } else {
                    VlcPlayerManager.getInstance(appContext).getInAppController()?.togglePlayPause()
                }
            }
            "play" -> {
                if (musicActive) musicHandler.play()
                else VlcPlayerManager.getInstance(appContext).getInAppController()?.play()
            }
            "pause" -> {
                if (musicActive) musicHandler.pause()
                else VlcPlayerManager.getInstance(appContext).getInAppController()?.pause()
            }
            "next" -> if (musicActive) musicHandler.playNext()
            "previous", "prev" -> if (musicActive) musicHandler.playPrevious()
            "seek" -> if (seekMs >= 0L) {
                if (musicActive) musicHandler.seekTo(seekMs)
                else VlcPlayerManager.getInstance(appContext).getInAppController()?.seekTo(seekMs)
            }
        }
    }

    companion object {
        private const val LIVE_TICK_THROTTLE_MS = 1_500L
        private const val WS_PING_INTERVAL_MS = 25_000L
    }
}
