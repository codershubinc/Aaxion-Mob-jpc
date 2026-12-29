package com.codershubinc.aaxion_mob.core.network

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.IMDbCacheResponseDto
import com.codershubinc.aaxion_mob.core.model.IMDbCustomCacheRequestDto
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import com.google.gson.JsonParser
import retrofit2.Response
import java.util.Collections
import java.util.Locale

/**
 * Operational state of the Aaxion Server's IMDb / OMDb metadata cache endpoint.
 */
enum class ServerImdbStatus {
    UNKNOWN,
    ACTIVE,
    KEY_NOT_CONFIGURED,
    AUTH_REQUIRED,
    ERROR
}

/**
 * Structured result returned by server IMDb cache requests so callers can differentiate
 * cache misses (404) from missing server API keys (503), auth errors (401/403), and upstream errors.
 */
sealed class ServerImdbResult {
    data class Success(val item: OmdbMediaItem, val cachedOnServer: Boolean) : ServerImdbResult()
    data class NotFound(val message: String) : ServerImdbResult()
    data class NotConfigured(val message: String) : ServerImdbResult()
    data class AuthError(val message: String) : ServerImdbResult()
    data class Failure(val message: String) : ServerImdbResult()

    val itemOrNull: OmdbMediaItem?
        get() = (this as? Success)?.item

    val errorMessageOrNull: String?
        get() = when (this) {
            is Success -> null
            is NotFound -> message
            is NotConfigured -> message
            is AuthError -> message
            is Failure -> message
        }
}

/**
 * Client for Aaxion Server's IMDb / OMDb metadata cache endpoints:
 * - GET /api/v1/imdb/cache
 * - POST /api/v1/imdb/cache/custom
 */
object OmdbClient {

    private val attemptedPaths = Collections.synchronizedSet(mutableSetOf<String>())
    private val imdbIdRegex = Regex("""(tt\d{5,12})""", RegexOption.IGNORE_CASE)

    private val _serverStatus = MutableStateFlow(ServerImdbStatus.UNKNOWN)
    val serverStatus: StateFlow<ServerImdbStatus> = _serverStatus.asStateFlow()

    fun clearLocalAttemptTracking() {
        attemptedPaths.clear()
    }

    /**
     * Derives the cache key filename parameter expected by the Aaxion server.
     */
    internal fun resolveCacheFilename(
        fileName: String?,
        rawPath: String,
        fallbackTitle: String
    ): String {
        return fileName?.trim()?.takeIf { it.isNotBlank() }
            ?: rawPath.substringAfterLast('/').trim().takeIf { it.isNotBlank() }
            ?: fallbackTitle.trim().ifBlank { "unknown_media" }
    }

    /**
     * Returns an isolated local cache key for per-file custom IMDb ID overrides so they never
     * leak across different files that happen to share a parsed title.
     */
    internal fun customCacheKey(rawPath: String, fallbackFilename: String = ""): String {
        val identity = rawPath.trim().ifBlank { fallbackFilename.trim() }.lowercase(Locale.US)
        return "custom:$identity"
    }

    /**
     * Maps MediaType strings to the server's accepted values: movie | series | episode.
     */
    internal fun normalizeServerType(type: String?): String? {
        return when (type?.trim()?.lowercase(Locale.US)) {
            "movie", "series", "episode" -> type.trim().lowercase(Locale.US)
            else -> null
        }
    }

    /**
     * Validates an optional poster URL (`http://`, `https://`, blank, or `"N/A"`).
     */
    fun isValidPosterUrlInput(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.equals("N/A", ignoreCase = true)) return true
        val lower = trimmed.lowercase(Locale.US)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    /**
     * Queries server IMDb cache for a single item by filename and path, with optional refresh bypass.
     */
    suspend fun fetchMovieMetadata(
        context: Context,
        fileName: String,
        rawPath: String,
        isSeries: Boolean = false,
        forceRefresh: Boolean = false
    ): OmdbMediaItem? = fetchMovieMetadataResult(
        context = context,
        fileName = fileName,
        rawPath = rawPath,
        isSeries = isSeries,
        forceRefresh = forceRefresh
    ).itemOrNull

    suspend fun fetchMovieMetadataResult(
        context: Context,
        fileName: String,
        rawPath: String,
        isSeries: Boolean = false,
        forceRefresh: Boolean = false
    ): ServerImdbResult = withContext(Dispatchers.IO) {
        val info = MediaTitleParser.parse(fileName, isSeriesHint = isSeries)
        fetchMetadataResult(
            context = context,
            info = info,
            rawPath = rawPath,
            fileName = fileName,
            forceRefresh = forceRefresh
        )
    }

    /**
     * Queries server IMDb cache for a given parsed media info with local SQLite cache lookup.
     */
    suspend fun fetchMetadata(
        context: Context,
        info: ParsedMediaInfo,
        rawPath: String,
        fileName: String? = null
    ): OmdbMediaItem? = fetchMetadataResult(
        context = context,
        info = info,
        rawPath = rawPath,
        fileName = fileName,
        forceRefresh = false
    ).itemOrNull

    suspend fun fetchMetadataResult(
        context: Context,
        info: ParsedMediaInfo,
        rawPath: String,
        fileName: String? = null,
        forceRefresh: Boolean = false
    ): ServerImdbResult = withContext(Dispatchers.IO) {
        val cacheDb = OmdbMetadataCacheDb.getInstance(context)

        if (!forceRefresh) {
            val existing = cacheDb.getForMedia(info, rawPath)
            if (existing != null) {
                return@withContext if (existing.isNotFound) {
                    ServerImdbResult.NotFound("No match cached locally")
                } else {
                    ServerImdbResult.Success(existing, cachedOnServer = true)
                }
            }
            if (attemptedPaths.contains(rawPath)) {
                return@withContext ServerImdbResult.NotFound("Already attempted")
            }
        }

        val exactFilename = resolveCacheFilename(fileName ?: info.rawName, rawPath, info.cleanTitle)
        attemptedPaths.add(rawPath)

        val result = resolveFromServerCandidates(
            context = context,
            info = info,
            rawPath = rawPath,
            exactFilename = exactFilename,
            refresh = forceRefresh
        )

        handleServerFetchPersistence(
            context = context,
            cacheDb = cacheDb,
            info = info,
            rawPath = rawPath,
            result = result,
            persistSharedKeys = true,
            cacheNotFoundSentinel = true,
            asyncScope = this
        )
        result
    }

    /**
     * Resolves metadata across candidate title variations via GET /api/v1/imdb/cache.
     * Note: the server matches by exact filename first, then normalized title, then live OMDb fetch.
     */
    private suspend fun resolveFromServerCandidates(
        context: Context,
        info: ParsedMediaInfo,
        rawPath: String,
        exactFilename: String,
        refresh: Boolean
    ): ServerImdbResult {
        val candidates = info.getCandidateTitles().distinct().ifEmpty { listOf(info.cleanTitle) }
        val mediaType = if (info.isSeries) "series" else null
        var bestWithoutPoster: ServerImdbResult.Success? = null

        // Pass 1: When year is parsed for a movie, query primary title with year first for exact match.
        if (!info.year.isNullOrBlank() && !info.isSeries) {
            val primaryCand = candidates.first()
            val res = executeServerCacheLookup(
                context = context,
                title = primaryCand,
                filename = exactFilename,
                year = info.year,
                type = mediaType,
                refresh = refresh,
                queryKey = info.queryKey,
                rawPath = rawPath
            )
            when (res) {
                is ServerImdbResult.Success -> if (res.item.hasPoster) return res else bestWithoutPoster = res
                is ServerImdbResult.NotConfigured,
                is ServerImdbResult.AuthError,
                is ServerImdbResult.Failure -> return res
                is ServerImdbResult.NotFound -> Unit
            }
        }

        // Pass 2: Try candidate titles without year filter (handles scene/festival year variance).
        var lastNotFound: ServerImdbResult.NotFound = ServerImdbResult.NotFound("No match found")
        for ((index, cand) in candidates.withIndex()) {
            // Avoid bypassing server's cached title check repeatedly when trying secondary candidates.
            val useRefresh = refresh && index == 0
            val res = executeServerCacheLookup(
                context = context,
                title = cand,
                filename = exactFilename,
                year = null,
                type = mediaType,
                refresh = useRefresh,
                queryKey = info.queryKey,
                rawPath = rawPath
            )
            when (res) {
                is ServerImdbResult.Success -> {
                    if (res.item.hasPoster) return res
                    if (bestWithoutPoster == null) bestWithoutPoster = res
                }
                is ServerImdbResult.NotConfigured,
                is ServerImdbResult.AuthError,
                is ServerImdbResult.Failure -> return res
                is ServerImdbResult.NotFound -> lastNotFound = res
            }
        }

        return bestWithoutPoster ?: lastNotFound
    }

    /**
     * Batch synchronizes metadata for files and folders inside designated Movies or Series directories.
     * Stops early if server OMDb is unconfigured (503) or unauthenticated (401/403).
     */
    suspend fun syncDirectory(
        context: Context,
        files: List<FileItem>,
        dirType: DirectoryMediaType
    ) = withContext(Dispatchers.IO) {
        if (dirType == DirectoryMediaType.NONE) return@withContext

        val ignoredFolderNames = setOf(
            "sample", "samples", "sub", "subs", "subtitle", "subtitles",
            "extra", "extras", "featurette", "featurettes"
        )
        val itemsToProcess = when (dirType) {
            DirectoryMediaType.MOVIES -> files.filter { it.isVideo }
            DirectoryMediaType.SERIES -> files.filter { file ->
                if (file.isVideo) true
                else if (file.isDir) file.name.lowercase(Locale.US).trim() !in ignoredFolderNames
                else false
            }
            DirectoryMediaType.NONE -> emptyList()
        }

        val cacheDb = OmdbMetadataCacheDb.getInstance(context)

        for (file in itemsToProcess) {
            val info = MediaTitleParser.parse(file.name, isSeriesHint = dirType == DirectoryMediaType.SERIES)
            if (cacheDb.getForMedia(info, file.rawPath) == null) {
                val res = fetchMetadataResult(
                    context = context,
                    info = info,
                    rawPath = file.rawPath,
                    fileName = file.name,
                    forceRefresh = false
                )
                if (res is ServerImdbResult.NotConfigured || res is ServerImdbResult.AuthError) {
                    break
                }
            }
        }
    }

    /**
     * Extracts an IMDb ID (e.g. "tt1877830") from a raw string, URL, or plain ID input.
     * Matches server rule: `^tt\d{5,12}$`.
     */
    fun extractImdbId(input: String): String? {
        val trimmed = input.trim()
        val match = imdbIdRegex.find(trimmed)
        if (match != null) {
            return match.value.lowercase(Locale.US)
        }
        if (trimmed.all { it.isDigit() } && trimmed.length in 6..9) {
            return "tt$trimmed"
        }
        return null
    }

    /**
     * Saves a custom per-filename IMDb override via POST /api/v1/imdb/cache/custom
     * and caches it locally isolated to [rawPath].
     */
    suspend fun fetchByImdbId(
        context: Context,
        imdbId: String,
        rawPath: String,
        queryKey: String = "",
        fileName: String? = null,
        titleHint: String? = null
    ): OmdbMediaItem? = fetchByImdbIdResult(
        context = context,
        imdbId = imdbId,
        rawPath = rawPath,
        fileName = fileName,
        titleHint = titleHint
    ).itemOrNull

    suspend fun fetchByImdbIdResult(
        context: Context,
        imdbId: String,
        rawPath: String,
        fileName: String? = null,
        titleHint: String? = null
    ): ServerImdbResult = withContext(Dispatchers.IO) {
        val cleanId = extractImdbId(imdbId)
            ?: return@withContext ServerImdbResult.Failure("Invalid IMDb ID format (expected tt followed by 5–12 digits)")

        val exactFilename = resolveCacheFilename(fileName, rawPath, cleanId)
        val result = executeCustomImdbSave(
            context = context,
            filename = exactFilename,
            imdbId = cleanId,
            title = titleHint?.trim()?.takeIf { it.isNotBlank() },
            rawPath = rawPath
        )

        if (result is ServerImdbResult.Success) {
            val cacheDb = OmdbMetadataCacheDb.getInstance(context)
            val customItem = result.item.copy(
                queryKey = customCacheKey(rawPath, exactFilename),
                rawPath = rawPath,
                isCustom = true
            )
            cacheDb.delete(rawPath)
            cacheDb.put(customItem)
            attemptedPaths.add(rawPath)
            if (customItem.hasPoster) {
                PosterCacheManager.getInstance(context).cachePosterAsync(customItem.posterUrl, this)
            }
            return@withContext ServerImdbResult.Success(customItem, result.cachedOnServer)
        }
        result
    }

    /**
     * Saves user-authored custom IMDb metadata and optional poster URL directly via
     * POST /api/v1/imdb/cache/custom (`manual = true`) and stores it locally for [rawPath].
     */
    suspend fun saveCustomManualMetadataResult(
        context: Context,
        fileName: String?,
        rawPath: String,
        title: String,
        year: String = "",
        type: String = "movie",
        posterUrl: String = "",
        imdbId: String = "",
        rating: String = "",
        runtime: String = "",
        genre: String = "",
        director: String = "",
        actors: String = "",
        plot: String = "",
        rated: String = ""
    ): ServerImdbResult = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            return@withContext ServerImdbResult.Failure("Title is required for custom IMDb metadata")
        }
        val cleanPoster = posterUrl.trim()
        if (!isValidPosterUrlInput(cleanPoster)) {
            return@withContext ServerImdbResult.Failure("Poster URL must start with http:// or https://")
        }
        val rawImdb = imdbId.trim()
        val normalizedImdb = if (rawImdb.isBlank()) {
            ""
        } else {
            extractImdbId(rawImdb)
                ?: return@withContext ServerImdbResult.Failure("Invalid IMDb ID format (expected tt followed by 5–12 digits)")
        }
        val normalizedType = normalizeServerType(type) ?: "movie"
        val exactFilename = resolveCacheFilename(fileName, rawPath, cleanTitle)

        val request = IMDbCustomCacheRequestDto(
            filename = exactFilename,
            title = cleanTitle,
            imdbId = normalizedImdb.ifBlank { null },
            year = year.trim().ifBlank { null },
            type = normalizedType,
            poster = cleanPoster.ifBlank { null },
            plot = plot.trim().ifBlank { null },
            genre = genre.trim().ifBlank { null },
            director = director.trim().ifBlank { null },
            actors = actors.trim().ifBlank { null },
            runtime = runtime.trim().ifBlank { null },
            imdbRating = rating.trim().ifBlank { null },
            rated = rated.trim().ifBlank { null },
            manual = true
        )

        val serverUri = ServerHandler.getServerUri(context)
        if (serverUri.isBlank()) {
            return@withContext ServerImdbResult.Failure("No active Aaxion server connected")
        }

        val result = try {
            val tokenManager = TokenManager.getInstance(context)
            val response = tokenManager.withAuthRetry(serverUri) { auth ->
                Fetcher.getInstance().getService(serverUri).saveCustomImdbCache(
                    body = request,
                    token = "Bearer $auth"
                )
            }
            mapServerResponse(
                response = response,
                queryKey = customCacheKey(rawPath, exactFilename),
                rawPath = rawPath,
                serverBaseUrl = serverUri
            )
        } catch (e: Exception) {
            ServerImdbResult.Failure(e.localizedMessage ?: "Failed to save custom IMDb info")
        }

        if (result is ServerImdbResult.Success) {
            val cacheDb = OmdbMetadataCacheDb.getInstance(context)
            val customItem = result.item.copy(
                queryKey = customCacheKey(rawPath, exactFilename),
                rawPath = rawPath,
                isCustom = true
            )
            cacheDb.delete(rawPath)
            cacheDb.put(customItem)
            attemptedPaths.add(rawPath)
            if (customItem.hasPoster) {
                PosterCacheManager.getInstance(context).cachePosterAsync(customItem.posterUrl, this)
            }
            return@withContext ServerImdbResult.Success(customItem, result.cachedOnServer)
        }
        result
    }

    /**
     * Resolves metadata via custom user query (auto-detecting IMDb ID -> /cache/custom,
     * or explicit title/year/type -> /cache?refresh=true) and caches locally.
     */
    suspend fun fetchByCustomQuery(
        context: Context,
        query: String,
        year: String? = null,
        isSeries: Boolean = false,
        rawPath: String,
        queryKey: String = "",
        fileName: String? = null,
        explicitType: String? = null
    ): OmdbMediaItem? = fetchByCustomQueryResult(
        context = context,
        query = query,
        year = year,
        isSeries = isSeries,
        rawPath = rawPath,
        queryKey = queryKey,
        fileName = fileName,
        explicitType = explicitType
    ).itemOrNull

    suspend fun fetchByCustomQueryResult(
        context: Context,
        query: String,
        year: String? = null,
        isSeries: Boolean = false,
        rawPath: String,
        queryKey: String = "",
        fileName: String? = null,
        explicitType: String? = null
    ): ServerImdbResult = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        val possibleId = extractImdbId(trimmedQuery)
        if (possibleId != null) {
            return@withContext fetchByImdbIdResult(
                context = context,
                imdbId = possibleId,
                rawPath = rawPath,
                fileName = fileName
            )
        }

        val exactFilename = resolveCacheFilename(fileName, rawPath, trimmedQuery)
        val effectiveType = normalizeServerType(explicitType) ?: if (isSeries) "series" else null
        val targetKey = queryKey.ifBlank { trimmedQuery.lowercase(Locale.US) }

        val result = executeServerCacheLookup(
            context = context,
            title = trimmedQuery,
            filename = exactFilename,
            year = year?.trim()?.takeIf { it.isNotBlank() },
            type = effectiveType,
            refresh = true,
            queryKey = targetKey,
            rawPath = rawPath
        )

        if (result is ServerImdbResult.Success) {
            val cacheDb = OmdbMetadataCacheDb.getInstance(context)
            val savedItem = result.item.copy(
                queryKey = targetKey,
                rawPath = rawPath
            )
            cacheDb.delete(rawPath)
            cacheDb.put(savedItem)
            attemptedPaths.add(rawPath)
            if (savedItem.hasPoster) {
                PosterCacheManager.getInstance(context).cachePosterAsync(savedItem.posterUrl, this)
            }
            return@withContext ServerImdbResult.Success(savedItem, result.cachedOnServer)
        }
        result
    }

    /**
     * Removes local cached IMDb metadata link for this path and query key.
     */
    suspend fun unlinkMetadata(
        context: Context,
        rawPath: String,
        queryKey: String? = null
    ) = withContext(Dispatchers.IO) {
        attemptedPaths.remove(rawPath)
        val cacheDb = OmdbMetadataCacheDb.getInstance(context)
        cacheDb.delete(rawPath, customCacheKey(rawPath))
        if (!queryKey.isNullOrBlank()) {
            cacheDb.delete(rawPath, queryKey)
        }
    }

    private fun handleServerFetchPersistence(
        context: Context,
        cacheDb: OmdbMetadataCacheDb,
        info: ParsedMediaInfo,
        rawPath: String,
        result: ServerImdbResult,
        persistSharedKeys: Boolean,
        cacheNotFoundSentinel: Boolean,
        asyncScope: CoroutineScope
    ) {
        when (result) {
            is ServerImdbResult.Success -> {
                val item = result.item
                if (item.isCustom) {
                    val customKey = customCacheKey(rawPath, item.title)
                    val customItem = item.copy(queryKey = customKey, rawPath = rawPath)
                    cacheDb.delete(rawPath)
                    cacheDb.put(customItem)
                } else {
                    cacheDb.delete(rawPath, customCacheKey(rawPath))
                    cacheDb.put(item)
                    if (persistSharedKeys) {
                        if (info.isSeries && info.seriesKey != item.queryKey) {
                            cacheDb.put(item.copy(queryKey = info.seriesKey))
                        }
                        val seasonKey = info.seasonKey
                        if (seasonKey != null && seasonKey != item.queryKey) {
                            cacheDb.put(item.copy(queryKey = seasonKey))
                        }
                    }
                }
                if (item.hasPoster) {
                    PosterCacheManager.getInstance(context).cachePosterAsync(item.posterUrl, asyncScope)
                }
            }
            is ServerImdbResult.NotFound -> {
                if (cacheNotFoundSentinel) {
                    val notFoundItem = OmdbMediaItem(
                        queryKey = info.queryKey,
                        rawPath = rawPath,
                        imdbId = "NOT_FOUND",
                        title = info.cleanTitle,
                        year = info.year ?: "",
                        type = if (info.isSeries) "series" else "movie",
                        posterUrl = "NOT_FOUND",
                        lastUpdatedTs = System.currentTimeMillis()
                    )
                    cacheDb.put(notFoundItem)
                }
            }
            else -> Unit
        }
    }

    private suspend fun executeServerCacheLookup(
        context: Context,
        title: String,
        filename: String,
        year: String?,
        type: String?,
        refresh: Boolean,
        queryKey: String,
        rawPath: String
    ): ServerImdbResult {
        val serverUri = ServerHandler.getServerUri(context)
        if (serverUri.isBlank()) {
            return ServerImdbResult.Failure("No active Aaxion server connected")
        }

        val tokenManager = TokenManager.getInstance(context)
        return try {
            val response = tokenManager.withAuthRetry(serverUri) { auth ->
                Fetcher.getInstance().getService(serverUri).getImdbCache(
                    title = title,
                    filename = filename,
                    year = year?.takeIf { it.isNotBlank() },
                    type = normalizeServerType(type),
                    refresh = if (refresh) true else null,
                    token = "Bearer $auth"
                )
            }
            mapServerResponse(
                response = response,
                queryKey = queryKey,
                rawPath = rawPath,
                serverBaseUrl = serverUri
            )
        } catch (e: Exception) {
            ServerImdbResult.Failure(e.localizedMessage ?: "Failed to reach server IMDb cache")
        }
    }

    private suspend fun executeCustomImdbSave(
        context: Context,
        filename: String,
        imdbId: String,
        title: String?,
        rawPath: String
    ): ServerImdbResult {
        val serverUri = ServerHandler.getServerUri(context)
        if (serverUri.isBlank()) {
            return ServerImdbResult.Failure("No active Aaxion server connected")
        }

        val tokenManager = TokenManager.getInstance(context)
        return try {
            val body = IMDbCustomCacheRequestDto(
                filename = filename,
                title = title,
                imdbId = imdbId
            )
            val response = tokenManager.withAuthRetry(serverUri) { auth ->
                Fetcher.getInstance().getService(serverUri).saveCustomImdbCache(
                    body = body,
                    token = "Bearer $auth"
                )
            }
            mapServerResponse(
                response = response,
                queryKey = customCacheKey(rawPath, filename),
                rawPath = rawPath,
                serverBaseUrl = serverUri
            )
        } catch (e: Exception) {
            ServerImdbResult.Failure(e.localizedMessage ?: "Failed to save custom IMDb override")
        }
    }

    internal fun mapServerResponse(
        response: Response<IMDbCacheResponseDto>,
        queryKey: String,
        rawPath: String,
        serverBaseUrl: String = ""
    ): ServerImdbResult {
        if (response.isSuccessful) {
            val body = response.body()
            val entry = body?.data
            if (entry != null && (entry.title.isNotBlank() || entry.imdbId.isNotBlank())) {
                _serverStatus.value = ServerImdbStatus.ACTIVE
                val effectiveKey = if (entry.isCustom) customCacheKey(rawPath, entry.filename) else queryKey
                return ServerImdbResult.Success(
                    item = entry.toOmdbMediaItem(
                        queryKey = effectiveKey,
                        rawPath = rawPath,
                        serverBaseUrl = serverBaseUrl
                    ),
                    cachedOnServer = body.cached
                )
            }
            return ServerImdbResult.NotFound("Empty metadata payload returned by server")
        }

        val errMsg = extractErrorMessage(response)
        return when (response.code()) {
            404 -> {
                _serverStatus.value = ServerImdbStatus.ACTIVE
                ServerImdbResult.NotFound(errMsg.ifBlank { "No match found" })
            }
            503 -> {
                _serverStatus.value = ServerImdbStatus.KEY_NOT_CONFIGURED
                ServerImdbResult.NotConfigured(errMsg.ifBlank { "OMDB_API_KEY is not configured on the server" })
            }
            401, 403 -> {
                _serverStatus.value = ServerImdbStatus.AUTH_REQUIRED
                ServerImdbResult.AuthError(
                    ApiErrorFormatter.formatRetrofitError(
                        response = response,
                        fallbackMessage = "You don't have permission to access media metadata."
                    )
                )
            }
            else -> {
                _serverStatus.value = ServerImdbStatus.ERROR
                ServerImdbResult.Failure(
                    errMsg.ifBlank {
                        ApiErrorFormatter.formatHttpError(
                            code = response.code(),
                            rawBody = null,
                            fallbackMessage = "Failed to load media metadata."
                        )
                    }
                )
            }
        }
    }

    internal fun extractErrorMessage(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty().trim()
        if (raw.isNotBlank()) {
            runCatching {
                val elem = JsonParser.parseString(raw)
                if (elem.isJsonObject) {
                    val msg = elem.asJsonObject.get("error")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    if (msg.isNotBlank()) return msg
                }
            }
            return raw.take(180)
        }
        return response.message().orEmpty()
    }
}
