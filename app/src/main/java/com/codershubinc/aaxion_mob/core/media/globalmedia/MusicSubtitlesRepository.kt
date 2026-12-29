package com.codershubinc.aaxion_mob.core.media.globalmedia

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.MusicSubtitleParser
import com.codershubinc.aaxion_mob.core.media.SubtitleCue
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter
import com.codershubinc.aaxion_mob.core.network.ApiService
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Response

/**
 * In-memory cached parsed lyrics/subtitles entry for a music track.
 */
data class CachedMusicSubtitles(
    val trackKey: String,
    val cues: List<SubtitleCue>,
    val language: String,
    val format: String,
    val subsPath: String,
    val isAutoCaptions: Boolean,
    val cachedOnServer: Boolean
)

/**
 * UI state emitted by [MusicSubtitlesRepository] for the currently active track.
 */
sealed interface MusicSubtitlesUiState {
    data object Idle : MusicSubtitlesUiState

    data class Loading(
        val trackKey: String,
        val tryingAutoCaptions: Boolean = false
    ) : MusicSubtitlesUiState

    data class Ready(
        val trackKey: String,
        val cues: List<SubtitleCue>,
        val language: String,
        val format: String,
        val subsPath: String,
        val isAutoCaptions: Boolean
    ) : MusicSubtitlesUiState

    data class NotFound(
        val trackKey: String,
        val message: String,
        val canTryAutoCaptions: Boolean,
        val isUnsupportedTrack: Boolean = false
    ) : MusicSubtitlesUiState

    data class Error(
        val trackKey: String,
        val message: String,
        val canTryAutoCaptions: Boolean = true
    ) : MusicSubtitlesUiState
}

private data class NegativeSubtitleRecord(
    val manualNotFound: Boolean = false,
    val autoNotFound: Boolean = false
)

/**
 * Global in-memory subtitle & synced-lyrics coordinator.
 *
 * Implements the Aaxion Music Subtitles API flow:
 * 1. Fast path via `GET /api/v1/music/subs/stream?id=...` when `track.subsPath` is already present.
 * 2. On-demand fallback to `POST /api/v1/music/subs?id=...&format=vtt` when `subsPath` is blank or stream 404s.
 * 3. Session-level LRU positive cache and negative `"no subs found"` cache to avoid hammering yt-dlp.
 * 4. Optional `auto=true` YouTube auto-caption fallback and `401` token refresh + single retry.
 */
class MusicSubtitlesRepository private constructor() {

    private val cacheLock = Any()

    // Bounded 48-entry LRU cache to keep heap overhead minimal across long listening sessions
    private val parsedCache = object : LinkedHashMap<String, CachedMusicSubtitles>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedMusicSubtitles>?): Boolean {
            return size > 48
        }
    }

    private val negativeCache = LinkedHashMap<String, NegativeSubtitleRecord>(64, 0.75f, true)

    @Volatile
    private var latestRequestedTrackKey: String = ""

    private val _uiState = MutableStateFlow<MusicSubtitlesUiState>(MusicSubtitlesUiState.Idle)
    val uiState: StateFlow<MusicSubtitlesUiState> = _uiState.asStateFlow()

    companion object {
        @Volatile
        private var instance: MusicSubtitlesRepository? = null

        fun getInstance(): MusicSubtitlesRepository {
            return instance ?: synchronized(this) {
                instance ?: MusicSubtitlesRepository().also { instance = it }
            }
        }

        fun buildTrackKey(trackId: Long?, videoId: String?, rawPath: String = ""): String {
            return when {
                trackId != null -> "id:$trackId"
                !videoId.isNullOrBlank() -> "vid:$videoId"
                rawPath.isNotBlank() -> "path:$rawPath"
                else -> "unknown"
            }
        }
    }

    /**
     * Resolves cached subtitles synchronously if already available in memory.
     */
    fun peekCached(trackKey: String): CachedMusicSubtitles? = synchronized(cacheLock) {
        parsedCache[trackKey]
    }

    /**
     * Loads subtitles/lyrics for the supplied track, honoring cached results and session negative cache.
     */
    suspend fun loadSubtitles(
        context: Context,
        trackId: Long?,
        subsPath: String = "",
        ytUri: String = "",
        rawPath: String = "",
        baseUrl: String = "",
        token: String = "",
        preferredLang: String? = null,
        tryAutoCaptions: Boolean = false,
        forceRefresh: Boolean = false,
        onSubsPathResolved: ((Long, String) -> Unit)? = null
    ) {
        val libraryTrack = trackId?.let { MusicLibraryRepository.getInstance().findTrackById(it) }
        val effectiveSubsPath = subsPath.ifBlank { libraryTrack?.subsPath.orEmpty() }
        val effectiveYtUri = ytUri.ifBlank { libraryTrack?.ytUri.orEmpty() }
        val extractedVideoId = MusicSubtitleParser.extractYouTubeVideoId(effectiveYtUri, rawPath)
        val trackKey = buildTrackKey(trackId, extractedVideoId, rawPath)
        latestRequestedTrackKey = trackKey

        if (trackId == null && extractedVideoId.isNullOrBlank()) {
            emitIfCurrent(
                trackKey,
                MusicSubtitlesUiState.NotFound(
                    trackKey = trackKey,
                    message = "Subtitles are only available for library or YouTube-linked tracks.",
                    canTryAutoCaptions = false,
                    isUnsupportedTrack = true
                )
            )
            return
        }

        if (!forceRefresh && !tryAutoCaptions) {
            val cached = synchronized(cacheLock) { parsedCache[trackKey] }
            if (cached != null && cached.cues.isNotEmpty()) {
                emitIfCurrent(
                    trackKey,
                    MusicSubtitlesUiState.Ready(
                        trackKey = trackKey,
                        cues = cached.cues,
                        language = cached.language,
                        format = cached.format,
                        subsPath = cached.subsPath,
                        isAutoCaptions = cached.isAutoCaptions
                    )
                )
                return
            }
        }

        if (!forceRefresh) {
            val neg = synchronized(cacheLock) { negativeCache[trackKey] }
            if (neg != null) {
                if (tryAutoCaptions && neg.autoNotFound) {
                    emitIfCurrent(
                        trackKey,
                        MusicSubtitlesUiState.NotFound(
                            trackKey = trackKey,
                            message = "No subtitles or auto-captions found for this track.",
                            canTryAutoCaptions = false
                        )
                    )
                    return
                }
                if (!tryAutoCaptions && neg.manualNotFound) {
                    emitIfCurrent(
                        trackKey,
                        MusicSubtitlesUiState.NotFound(
                            trackKey = trackKey,
                            message = "No official subtitles found for this track.",
                            canTryAutoCaptions = !neg.autoNotFound
                        )
                    )
                    return
                }
            }
        }

        emitIfCurrent(
            trackKey,
            MusicSubtitlesUiState.Loading(trackKey = trackKey, tryingAutoCaptions = tryAutoCaptions)
        )

        val effectiveBase = ServerHandler.getServerUri(context, fallback = baseUrl)
        if (effectiveBase.isBlank()) {
            emitIfCurrent(
                trackKey,
                MusicSubtitlesUiState.Error(
                    trackKey = trackKey,
                    message = "Server disconnected. Reconnect to load lyrics.",
                    canTryAutoCaptions = !tryAutoCaptions
                )
            )
            return
        }

        val tokenManager = TokenManager.getInstance(context)
        val activeToken = token.ifBlank {
            tokenManager.accessTokenState.value.orEmpty()
        }

        val result = withContext(Dispatchers.IO) {
            executeLoadFlow(
                apiService = Fetcher.getInstance().getService(effectiveBase),
                tokenManager = tokenManager,
                effectiveBase = effectiveBase,
                activeToken = activeToken,
                trackKey = trackKey,
                trackId = trackId,
                videoId = extractedVideoId,
                ytUri = effectiveYtUri,
                existingSubsPath = effectiveSubsPath,
                preferredLang = preferredLang,
                tryAutoCaptions = tryAutoCaptions,
                forceRefresh = forceRefresh,
                onSubsPathResolved = onSubsPathResolved
            )
        }

        emitIfCurrent(trackKey, result)
    }

    private suspend fun executeLoadFlow(
        apiService: ApiService,
        tokenManager: TokenManager,
        effectiveBase: String,
        activeToken: String,
        trackKey: String,
        trackId: Long?,
        videoId: String?,
        ytUri: String,
        existingSubsPath: String,
        preferredLang: String?,
        tryAutoCaptions: Boolean,
        forceRefresh: Boolean,
        onSubsPathResolved: ((Long, String) -> Unit)?
    ): MusicSubtitlesUiState {
        // 1. Fast Path: stream directly when track already has a non-empty subsPath
        if (!forceRefresh && !tryAutoCaptions && existingSubsPath.isNotBlank()) {
            val streamResp = tryStreamSubtitles(
                apiService = apiService,
                tokenManager = tokenManager,
                effectiveBase = effectiveBase,
                activeToken = activeToken,
                streamUrl = "",
                trackId = trackId,
                videoId = videoId
            )
            if (streamResp.isSuccessful) {
                val rawBody = streamResp.body()?.string().orEmpty()
                val formatHint = existingSubsPath.substringAfterLast('.', "vtt")
                val cues = MusicSubtitleParser.parse(rawBody, formatHint)
                if (cues.isNotEmpty()) {
                    val inferredLang = inferLanguageFromPath(existingSubsPath)
                    val entry = CachedMusicSubtitles(
                        trackKey = trackKey,
                        cues = cues,
                        language = inferredLang,
                        format = formatHint.lowercase(),
                        subsPath = existingSubsPath,
                        isAutoCaptions = false,
                        cachedOnServer = true
                    )
                    synchronized(cacheLock) { parsedCache[trackKey] = entry }
                    return MusicSubtitlesUiState.Ready(
                        trackKey = trackKey,
                        cues = cues,
                        language = inferredLang,
                        format = entry.format,
                        subsPath = existingSubsPath,
                        isAutoCaptions = false
                    )
                }
            } else if (streamResp.code() != 404) {
                val err = ApiErrorFormatter.formatRetrofitError(
                    response = streamResp,
                    fallbackAction = "load_music",
                    fallbackMessage = "Failed to load subtitles."
                )
                return MusicSubtitlesUiState.Error(trackKey, err, canTryAutoCaptions = !tryAutoCaptions)
            }
            // Fall through cleanly on 404 or empty file to POST /api/v1/music/subs
        }

        // 2. On-Demand Fetch: POST /api/v1/music/subs
        val fetchResponse = try {
            tokenManager.withAuthRetry(effectiveBase, activeToken) { auth ->
                apiService.fetchMusicSubtitles(
                    id = trackId?.toString() ?: videoId,
                    trackId = trackId,
                    videoId = if (trackId == null) videoId else null,
                    uri = if (trackId == null && videoId == null) ytUri.takeIf { it.isNotBlank() } else null,
                    lang = preferredLang?.takeIf { it.isNotBlank() },
                    format = "vtt",
                    auto = tryAutoCaptions,
                    force = forceRefresh,
                    token = "Bearer $auth"
                )
            }
        } catch (e: Exception) {
            return MusicSubtitlesUiState.Error(
                trackKey = trackKey,
                message = e.message ?: "Network error while checking subtitles.",
                canTryAutoCaptions = !tryAutoCaptions
            )
        }

        if (!fetchResponse.isSuccessful) {
            val rawErr = fetchResponse.errorBody()?.string()
            val errMsg = parseApiError(rawErr)
            val isNoSubs = fetchResponse.code() == 404 ||
                (errMsg?.contains("no subs", ignoreCase = true) == true)
            if (isNoSubs) {
                val updatedNeg = synchronized(cacheLock) {
                    val prev = negativeCache[trackKey] ?: NegativeSubtitleRecord()
                    val next = if (tryAutoCaptions) {
                        prev.copy(manualNotFound = true, autoNotFound = true)
                    } else {
                        prev.copy(manualNotFound = true)
                    }
                    negativeCache[trackKey] = next
                    next
                }
                return MusicSubtitlesUiState.NotFound(
                    trackKey = trackKey,
                    message = if (tryAutoCaptions) {
                        "No subtitles or auto-captions found for this track."
                    } else {
                        "No subtitles/lyrics available for this track."
                    },
                    canTryAutoCaptions = !tryAutoCaptions && !updatedNeg.autoNotFound
                )
            }

            if (errMsg != null &&
                (errMsg.contains("valid YouTube URI", ignoreCase = true) ||
                    errMsg.contains("Track not found", ignoreCase = true))
            ) {
                return MusicSubtitlesUiState.NotFound(
                    trackKey = trackKey,
                    message = errMsg,
                    canTryAutoCaptions = false,
                    isUnsupportedTrack = true
                )
            }

            return MusicSubtitlesUiState.Error(
                trackKey = trackKey,
                message = ApiErrorFormatter.formatHttpError(
                    code = fetchResponse.code(),
                    rawBody = rawErr,
                    fallbackAction = "load_music",
                    fallbackMessage = "Failed to fetch subtitles."
                ),
                canTryAutoCaptions = !tryAutoCaptions
            )
        }

        val subsMeta = fetchResponse.body()
        if (subsMeta == null) {
            return MusicSubtitlesUiState.Error(
                trackKey = trackKey,
                message = "Empty response from subtitles service.",
                canTryAutoCaptions = !tryAutoCaptions
            )
        }

        val resolvedSubsPath = subsMeta.subsPath.ifBlank { existingSubsPath }
        val resolvedTrackId = subsMeta.trackId ?: trackId
        if (resolvedTrackId != null && resolvedSubsPath.isNotBlank()) {
            MusicLibraryRepository.getInstance().updateTrackSubsPath(resolvedTrackId, resolvedSubsPath)
            onSubsPathResolved?.invoke(resolvedTrackId, resolvedSubsPath)
        }
        synchronized(cacheLock) { negativeCache.remove(trackKey) }

        // 3. Stream subtitle content body
        val bodyResp = tryStreamSubtitles(
            apiService = apiService,
            tokenManager = tokenManager,
            effectiveBase = effectiveBase,
            activeToken = activeToken,
            streamUrl = subsMeta.streamUrl,
            trackId = resolvedTrackId,
            videoId = subsMeta.videoId ?: videoId
        )

        if (!bodyResp.isSuccessful) {
            val rawBodyErr = runCatching { bodyResp.errorBody()?.string() }.getOrNull()
            val errMsg = parseApiError(rawBodyErr)
            if (bodyResp.code() == 404) {
                return MusicSubtitlesUiState.NotFound(
                    trackKey = trackKey,
                    message = errMsg ?: "Subtitle file not found on server.",
                    canTryAutoCaptions = !tryAutoCaptions
                )
            }
            return MusicSubtitlesUiState.Error(
                trackKey = trackKey,
                message = ApiErrorFormatter.formatHttpError(
                    code = bodyResp.code(),
                    rawBody = rawBodyErr,
                    fallbackAction = "load_music",
                    fallbackMessage = "Failed to stream subtitles."
                ),
                canTryAutoCaptions = !tryAutoCaptions
            )
        }

        val rawText = bodyResp.body()?.string().orEmpty()
        val format = subsMeta.format.ifBlank {
            resolvedSubsPath.substringAfterLast('.', "vtt")
        }.lowercase()
        val cues = MusicSubtitleParser.parse(rawText, format)

        if (cues.isEmpty()) {
            return MusicSubtitlesUiState.NotFound(
                trackKey = trackKey,
                message = "No timed lines found in subtitle file.",
                canTryAutoCaptions = !tryAutoCaptions
            )
        }

        val language = subsMeta.language.ifBlank { inferLanguageFromPath(resolvedSubsPath) }
        val cachedEntry = CachedMusicSubtitles(
            trackKey = trackKey,
            cues = cues,
            language = language,
            format = format,
            subsPath = resolvedSubsPath,
            isAutoCaptions = tryAutoCaptions,
            cachedOnServer = subsMeta.cached
        )
        synchronized(cacheLock) { parsedCache[trackKey] = cachedEntry }

        return MusicSubtitlesUiState.Ready(
            trackKey = trackKey,
            cues = cues,
            language = language,
            format = format,
            subsPath = resolvedSubsPath,
            isAutoCaptions = tryAutoCaptions
        )
    }

    private suspend fun tryStreamSubtitles(
        apiService: ApiService,
        tokenManager: TokenManager,
        effectiveBase: String,
        activeToken: String,
        streamUrl: String,
        trackId: Long?,
        videoId: String?
    ): Response<okhttp3.ResponseBody> {
        return tokenManager.withAuthRetry(effectiveBase, activeToken) { auth ->
            when {
                streamUrl.isNotBlank() -> {
                    val fullUrl = ApiEndpoints.url(effectiveBase, streamUrl)
                    apiService.streamMusicSubtitlesUrl(fullUrl, "Bearer $auth")
                }
                trackId != null -> apiService.streamMusicSubtitlesById(trackId, "Bearer $auth")
                !videoId.isNullOrBlank() -> apiService.streamMusicSubtitlesByVideoId(videoId, "Bearer $auth")
                else -> throw IllegalArgumentException("Missing trackId or videoId for subtitle stream")
            }
        }
    }

    private fun emitIfCurrent(trackKey: String, state: MusicSubtitlesUiState) {
        if (latestRequestedTrackKey == trackKey) {
            _uiState.value = state
        }
    }

    fun clearSessionCache() {
        synchronized(cacheLock) {
            parsedCache.clear()
            negativeCache.clear()
        }
        latestRequestedTrackKey = ""
        _uiState.value = MusicSubtitlesUiState.Idle
    }

    private fun parseApiError(rawError: String?): String? {
        if (rawError.isNullOrBlank()) return null
        return try {
            JSONObject(rawError).optString("error").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            rawError.trim().take(160).takeIf { it.isNotBlank() }
        }
    }

    private fun inferLanguageFromPath(subsPath: String): String {
        val filename = subsPath.substringAfterLast('/')
        val segments = filename.split('.')
        return if (segments.size >= 3) {
            segments[segments.size - 2].uppercase()
        } else {
            ""
        }
    }
}
