package com.codershubinc.aaxion_mob.core.media.stats

import android.content.Context
import android.util.Log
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
    private var volumeDebounceJob: Job? = null
    private var reconnectAttempt = 0
    private var lastLiveTickSentAtMs = 0L
    private var lastLiveStatusSent = ""
    private var lastLiveSessionId = ""
    private var lastQueueCursorSentAtMs = 0L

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
            put("playCountWeight", session.playCountWeight)
            put("completed", session.completed)
        }
        ws.send(payload.toString())
    }

    /**
     * Streams lightweight cross-device video/series resume progress over WS (`< 1 KB`, zero tokens).
     */
    fun sendPlaybackProgress(item: PlaybackSyncItemDto) {
        val ws = webSocket ?: return
        if (!connected.get()) return
        val sanitized = item.copy(
            artworkHint = VideoPlaybackMeta.sanitizeArtworkHint(item.artworkHint)
        )
        val payload = JSONObject().apply {
            put("type", "PLAYBACK_PROGRESS")
            put("item", JSONObject(gson.toJson(sanitized)))
        }
        ws.send(payload.toString())
    }

    /**
     * Dispatches a remote transport command to another connected Aaxion device (full `access` scope).
     */
    fun sendRemoteCommand(targetDeviceId: String, action: String, positionMs: Long = 0L) {
        val ws = webSocket ?: return
        if (!connected.get() || targetDeviceId.isBlank() || action.isBlank()) return
        val payload = JSONObject().apply {
            put("type", "COMMAND")
            put("targetDeviceId", targetDeviceId)
            put("action", action)
            if (positionMs > 0L) put("positionMs", positionMs)
        }
        ws.send(payload.toString())
    }

    fun sendQueueReplace(queue: SyncedAudioQueueDto) {
        val ws = webSocket ?: return
        if (!connected.get()) return
        val payload = JSONObject().apply {
            put("type", "QUEUE_REPLACE")
            put("queue", JSONObject(gson.toJson(queue)))
        }
        ws.send(payload.toString())
    }

    fun sendQueueCursor(
        revision: Long,
        currentIndex: Int,
        positionMs: Long,
        durationMs: Long,
        isShuffled: Boolean,
        forceImmediate: Boolean = false
    ) {
        val ws = webSocket ?: return
        if (!connected.get()) return
        val now = System.currentTimeMillis()
        if (!forceImmediate && (now - lastQueueCursorSentAtMs) < 10_000L) return
        lastQueueCursorSentAtMs = now
        val payload = JSONObject().apply {
            put("type", "QUEUE_CURSOR")
            put("revision", revision)
            put("currentIndex", currentIndex)
            put("positionMs", positionMs.coerceAtLeast(0L))
            put("durationMs", durationMs.coerceAtLeast(0L))
            put("isShuffled", isShuffled)
            put("updatedAtMs", now)
        }
        ws.send(payload.toString())
    }

    fun sendVolumeSync(
        action: String,
        volume: Float? = null,
        step: Float? = null,
        muted: Boolean? = null,
        targetDeviceId: String? = null
    ) {
        val ws = webSocket ?: return
        if (!connected.get() || action.isBlank()) return
        val payload = JSONObject().apply {
            put("type", "VOLUME_SYNC")
            if (!targetDeviceId.isNullOrBlank()) put("targetDeviceId", targetDeviceId)
            put("action", action)
            if (volume != null) put("volume", volume.coerceIn(0f, 1f).toDouble())
            if (step != null) put("step", step.coerceIn(0f, 1f).toDouble())
            if (muted != null) put("muted", muted)
        }
        ws.send(payload.toString())
    }

    fun sendVolumeSetDebounced(volume: Float, targetDeviceId: String? = null) {
        volumeDebounceJob?.cancel()
        volumeDebounceJob = scope.launch {
            delay(120L)
            sendVolumeSync(
                action = "vol_set",
                volume = volume.coerceIn(0f, 1f),
                targetDeviceId = targetDeviceId
            )
        }
    }

    fun sendQueueAction(
        action: String,
        payload: JSONObject = JSONObject(),
        targetDeviceId: String? = null
    ) {
        val ws = webSocket ?: return
        if (!connected.get() || action.isBlank()) return
        val msg = JSONObject().apply {
            put("type", "COMMAND")
            if (!targetDeviceId.isNullOrBlank()) put("targetDeviceId", targetDeviceId)
            put("action", action)
            put("payload", payload)
        }
        ws.send(msg.toString())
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
                    val summary = json.optJSONObject("summary")?.let { s ->
                        runCatching {
                            gson.fromJson(s.toString(), MusicStatsSummaryResponse::class.java)
                        }.getOrNull()
                    }
                    val activeNowPlaying = json.optJSONObject("activeNowPlaying")?.let { np ->
                        runCatching {
                            gson.fromJson(np.toString(), NowPlayingStateDto::class.java)
                        }.getOrNull()
                    }
                    val states = parseDeviceStates(json.optJSONArray("deviceStates"))
                    val queueMeta = json.optJSONObject("queueMeta")?.let { qm ->
                        runCatching {
                            gson.fromJson(qm.toString(), SyncedQueueMetaDto::class.java)
                        }.getOrNull()
                    }
                    syncManager.onWsHelloSnapshot(
                        serverTimeMs = serverTime,
                        inlineSummary = summary,
                        activeNowPlaying = activeNowPlaying,
                        deviceStates = states,
                        queueMeta = queueMeta
                    )
                }
                "QUEUE_ACK" -> {
                    val rev = json.optLong("revision", 0L)
                    syncManager.onWsQueueAck(rev)
                }
                "QUEUE_UPDATED" -> {
                    val metaJson = json.optJSONObject("queueMeta") ?: json.optJSONObject("meta")
                    val meta = metaJson?.let {
                        runCatching { gson.fromJson(it.toString(), SyncedQueueMetaDto::class.java) }.getOrNull()
                    }
                    syncManager.onWsQueueUpdated(meta)
                }
                "NOW_PLAYING" -> {
                    val activeNowPlaying = json.optJSONObject("activeNowPlaying")?.let { np ->
                        runCatching {
                            gson.fromJson(np.toString(), NowPlayingStateDto::class.java)
                        }.getOrNull()
                    }
                    val states = parseDeviceStates(json.optJSONArray("deviceStates"))
                    syncManager.onWsNowPlaying(activeNowPlaying, states)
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
                    val activeVideoPath = VlcPlayerManager.getInstance(appContext).activeSession.value?.rawPath
                    if (!shouldApplyRemoteResumeItem(dto.rawPath, activeVideoPath)) {
                        return
                    }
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
                "ERROR" -> {
                    val code = json.optString("code")
                    val message = json.optString("message")
                    when (code) {
                        "forbidden_scope", "target_offline", "unknown_type" -> {
                            Log.w("LiveStatsWsClient", "WS server error ($code): $message")
                        }
                        else -> {
                            Log.w("LiveStatsWsClient", "WS server error code=$code message=$message")
                        }
                    }
                }
                "ARTWORK_NEEDED" -> {
                    val songId = json.optString("songId").ifBlank { json.optString("songKey") }
                    if (songId.isNotBlank()) {
                        syncManager.uploadArtworkForSongKey(songId)
                    }
                }
                "VOLUME_SYNC" -> {
                    if (isFromLocalDevice(json)) return
                    handleVolumeSync(json)
                }
                "QUEUE_REPLACE" -> {
                    if (isFromLocalDevice(json)) return
                    handleQueueReplace(json)
                }
                "QUEUE_CURSOR" -> {
                    if (isFromLocalDevice(json)) return
                    val cursorIndex = json.optInt("cursorIndex", json.optInt("currentIndex", -1))
                    if (cursorIndex >= 0) {
                        MusicPlayerHandler.getInstance(appContext).playQueueAtIndex(cursorIndex)
                    }
                }
                "QUEUE_ACTION" -> {
                    if (isFromLocalDevice(json)) return
                    val action = json.optString("action")
                    val payload = json.optJSONObject("payload") ?: json
                    dispatchQueueAction(action, payload)
                }
                "NOTIFICATION" -> {
                    val unread = if (json.has("unreadCount")) json.optInt("unreadCount") else null
                    TokenManager.getInstance(appContext).onIncomingNotification(unread)
                    val notifObj = json.optJSONObject("notification")
                    val notifId = notifObj?.optLong("id", 0L) ?: 0L
                    val title = notifObj?.optString("title").orEmpty().ifBlank { json.optString("title") }
                    val message = notifObj?.optString("message").orEmpty().ifBlank { json.optString("message") }
                    if (title.isNotBlank() || message.isNotBlank()) {
                        com.codershubinc.aaxion_mob.core.notifications.AaxionNotificationHelper
                            .showAlertNotification(appContext, notifId, title, message)
                    }
                }
                "PERMISSIONS_UPDATED" -> {
                    val role = json.optString("role")
                    val arr = json.optJSONArray("scopes") ?: JSONArray()
                    val scopes = buildList {
                        for (i in 0 until arr.length()) {
                            val s = arr.optString(i)
                            if (s.isNotBlank()) add(s)
                        }
                    }
                    scope.launch {
                        TokenManager.getInstance(appContext).applyPermissionsUpdated(role, scopes)
                        TokenManager.getInstance(appContext).refreshUserProfile()
                    }
                }
                "COMMAND" -> {
                    if (isFromLocalDevice(json)) return
                    val action = json.optString("action").ifBlank { json.optString("command") }
                    val seekMs = json.optLong("positionMs", -1L)
                    val payload = json.optJSONObject("payload") ?: json
                    if (action.trim().lowercase().startsWith("queue_")) {
                        dispatchQueueAction(action, payload)
                    } else {
                        dispatchRemoteCommand(action, seekMs)
                    }
                }
            }
        }
    }

    private fun parseDeviceStates(arr: JSONArray?): List<NowPlayingStateDto> {
        if (arr == null || arr.length() == 0) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                runCatching {
                    gson.fromJson(obj.toString(), NowPlayingStateDto::class.java)
                }.getOrNull()?.let { add(it) }
            }
        }
    }

    private fun isFromLocalDevice(json: JSONObject): Boolean {
        val senderId = json.optString("senderId").ifBlank { json.optString("deviceId") }
        if (senderId.isBlank()) return false
        val localId = DataStoreManager.getOrCreateStatsIdentity(appContext).deviceId
        return senderId == localId
    }

    private fun handleVolumeSync(json: JSONObject) {
        val musicHandler = MusicPlayerHandler.getInstance(appContext)
        when (json.optString("action").trim().lowercase()) {
            "vol_set" -> {
                if (json.has("volume")) {
                    musicHandler.setVolume(json.optDouble("volume", 0.75).toFloat().coerceIn(0f, 1f))
                }
            }
            "vol_inc" -> {
                val step = json.optDouble("step", 0.05).toFloat().coerceIn(0f, 1f)
                musicHandler.adjustVolume(step)
            }
            "vol_dec" -> {
                val step = json.optDouble("step", 0.05).toFloat().coerceIn(0f, 1f)
                musicHandler.adjustVolume(-step)
            }
            "vol_mute" -> musicHandler.setMuted(true)
            "vol_unmute" -> musicHandler.setMuted(false)
            "vol_toggle_mute" -> musicHandler.toggleMute()
        }
    }

    private fun handleQueueReplace(json: JSONObject) {
        val queueObj = json.optJSONObject("queue") ?: json
        val dto = runCatching {
            gson.fromJson(queueObj.toString(), SyncedAudioQueueDto::class.java)
        }.getOrNull() ?: return
        val base = ServerHandler.getServerUri(appContext)
        val token = TokenManager.getInstance(appContext).accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank() || dto.items.isEmpty()) return
        val tracks = dto.items.map { item ->
            com.codershubinc.aaxion_mob.core.model.MusicTrack(
                id = item.id ?: 0L,
                title = item.title,
                artist = item.artist,
                album = item.album,
                releaseYear = 0,
                duration = item.durationMs / 1000.0,
                filePath = item.rawPath,
                ytUri = "",
                imagePath = "",
                size = 0L,
                createdAt = ""
            )
        }
        val startIndex = dto.currentIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        MusicPlayerHandler.getInstance(appContext).playMusicQueue(
            tracks = tracks,
            startIndex = startIndex,
            token = token,
            baseUrl = base
        )
    }

    private fun dispatchQueueAction(action: String, payload: JSONObject) {
        val musicHandler = MusicPlayerHandler.getInstance(appContext)
        val base = ServerHandler.getServerUri(appContext)
        val token = TokenManager.getInstance(appContext).accessTokenState.value.orEmpty()
        when (action.trim().lowercase()) {
            "queue_move" -> {
                val fromIndex = if (payload.has("fromIndex")) {
                    payload.optInt("fromIndex", -1)
                } else {
                    payload.optInt("index", -1)
                }
                val toIndex = if (payload.has("toIndex")) {
                    payload.optInt("toIndex", -1)
                } else {
                    when (payload.optString("direction").trim().lowercase()) {
                        "up" -> fromIndex - 1
                        "down" -> fromIndex + 1
                        else -> -1
                    }
                }
                if (fromIndex >= 0 && toIndex >= 0) {
                    musicHandler.moveQueueItem(fromIndex, toIndex)
                }
            }
            "queue_play_next" -> {
                val trackObj = payload.optJSONObject("track") ?: return
                val track = parseMusicTrack(trackObj) ?: return
                if (base.isNotBlank() && token.isNotBlank()) {
                    musicHandler.playNextInQueue(track, token, base)
                }
            }
            "queue_append" -> {
                val arr = payload.optJSONArray("tracks") ?: return
                if (base.isBlank() || token.isBlank()) return
                for (i in 0 until arr.length()) {
                    val track = arr.optJSONObject(i)?.let { parseMusicTrack(it) } ?: continue
                    musicHandler.addToQueue(track, token, base)
                }
            }
            "queue_insert" -> {
                val arr = payload.optJSONArray("tracks") ?: return
                if (base.isBlank() || token.isBlank()) return
                for (i in 0 until arr.length()) {
                    val track = arr.optJSONObject(i)?.let { parseMusicTrack(it) } ?: continue
                    musicHandler.addToQueue(track, token, base)
                }
            }
            "queue_remove" -> {
                val idx = payload.optInt("index", -1)
                if (idx >= 0) {
                    musicHandler.removeQueueItem(idx)
                }
            }
            "queue_clear" -> {
                val keepCurrent = payload.optBoolean("keepCurrent", true)
                val state = musicHandler.state.value
                val currentIdx = state.queueIndex
                val size = musicHandler.queueItems.value.size
                for (i in (size - 1) downTo 0) {
                    if (!keepCurrent || i != currentIdx) {
                        musicHandler.removeQueueItem(i)
                    }
                }
            }
            "queue_jump" -> {
                val idx = payload.optInt("index", -1)
                if (idx >= 0) {
                    musicHandler.playQueueAtIndex(idx)
                }
            }
            "queue_shuffle" -> {
                val enabled = payload.optBoolean("enabled", !musicHandler.state.value.isShuffle)
                musicHandler.setShuffleEnabled(enabled)
            }
            "queue_repeat" -> {
                val mode = payload.optString("mode", "off")
                musicHandler.setRepeatMode(mode)
            }
        }
    }

    private fun parseMusicTrack(obj: JSONObject): com.codershubinc.aaxion_mob.core.model.MusicTrack? {
        val rawPath = obj.optString("filePath").ifBlank {
            obj.optString("rawPath").ifBlank { obj.optString("raw_path") }
        }
        val title = obj.optString("title").ifBlank { return null }
        return com.codershubinc.aaxion_mob.core.model.MusicTrack(
            id = obj.optLong("id", obj.optLong("musicTrackId", obj.optLong("trackId", 0L))),
            title = title,
            artist = obj.optString("artist"),
            album = obj.optString("album"),
            releaseYear = obj.optInt("releaseYear", 0),
            duration = obj.optDouble("duration", obj.optDouble("durationMs", 0.0) / 1000.0),
            filePath = rawPath,
            ytUri = obj.optString("ytUri"),
            imagePath = obj.optString("imagePath").ifBlank {
                obj.optString("artworkUrl").ifBlank { obj.optString("artworkHint") }
            },
            size = obj.optLong("size", 0L),
            createdAt = obj.optString("createdAt")
        )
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
