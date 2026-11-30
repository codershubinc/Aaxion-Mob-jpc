package com.codershubinc.aaxion_mob.feature.mediahub

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryResult
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Watch Library REST API client for the Movies & Series Hub.
 * Fetches movies and series directly from `/api/movies` and `/api/series`,
 * orders by modification/creation date, and pre-caches poster artwork locally.
 */
object WatchLibraryApi {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLibrary(context: Context): WatchLibraryResult<List<WatchLibraryMediaEntry>> =
        withContext(Dispatchers.IO) {
            val baseUrl = WatchLibraryManager.getBaseUrl(context)
            val apiKey = WatchLibraryManager.getApiKey(context)

            if (baseUrl.isBlank()) {
                return@withContext WatchLibraryResult.Error("Watch Library server URL is not configured in Settings")
            }

            try {
                coroutineScope {
                    val moviesDeferred = async {
                        fetchEndpoint(baseUrl, apiKey, ApiEndpoints.WATCH_LIBRARY.MOVIES, DirectoryMediaType.MOVIES)
                    }
                    val seriesDeferred = async {
                        fetchEndpoint(baseUrl, apiKey, ApiEndpoints.WATCH_LIBRARY.SERIES, DirectoryMediaType.SERIES)
                    }

                    val moviesRes = moviesDeferred.await()
                    val seriesRes = seriesDeferred.await()

                    if (moviesRes is WatchLibraryResult.Error && seriesRes is WatchLibraryResult.Error) {
                        return@coroutineScope WatchLibraryResult.Error(moviesRes.message)
                    }

                    val combined = mutableListOf<WatchLibraryMediaEntry>()
                    if (moviesRes is WatchLibraryResult.Success) combined.addAll(moviesRes.data)
                    if (seriesRes is WatchLibraryResult.Success) combined.addAll(seriesRes.data)

                    val sorted = combined.sortedByDescending { it.effectiveSortMs }

                    // Pre-cache poster images onto local disk cache
                    val posterCache = PosterCacheManager.getInstance(context)
                    sorted.forEach { entry ->
                        if (entry.hasPoster) {
                            posterCache.cachePosterAsync(entry.posterUrl, this)
                        }
                    }

                    WatchLibraryResult.Success(sorted)
                }
            } catch (e: Exception) {
                WatchLibraryResult.Error(e.localizedMessage ?: "Failed to load Watch Library")
            }
        }

    private fun fetchEndpoint(
        baseUrl: String,
        apiKey: String,
        endpoint: String,
        defaultType: DirectoryMediaType
    ): WatchLibraryResult<List<WatchLibraryMediaEntry>> {
        val url = ApiEndpoints.url(baseUrl, endpoint)
        val cleanKey = if (apiKey.startsWith("Bearer ", ignoreCase = true)) {
            apiKey.substring(7).trim()
        } else {
            apiKey.trim()
        }

        val builder = Request.Builder().url(url).get()
        if (cleanKey.isNotBlank()) {
            builder.header("Authorization", "Bearer $cleanKey")
            builder.header("x-api-key", cleanKey)
        }

        return try {
            httpClient.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    WatchLibraryResult.Success(parseEntriesJson(body, defaultType))
                } else {
                    WatchLibraryResult.Error("Watch Library API error (${response.code})")
                }
            }
        } catch (e: Exception) {
            WatchLibraryResult.Error(e.localizedMessage ?: "Network error")
        }
    }

    fun parseEntriesJson(
        jsonString: String,
        defaultType: DirectoryMediaType
    ): List<WatchLibraryMediaEntry> {
        if (jsonString.isBlank()) return emptyList()
        return try {
            val root = JsonParser.parseString(jsonString)
            val array: JsonArray = when {
                root.isJsonArray -> root.asJsonArray
                root.isJsonObject -> {
                    val obj = root.asJsonObject
                    obj.getAsJsonArray("items")
                        ?: obj.getAsJsonArray("movies")
                        ?: obj.getAsJsonArray("series")
                        ?: obj.getAsJsonArray("data")
                        ?: obj.getAsJsonArray("results")
                        ?: return emptyList()
                }
                else -> return emptyList()
            }

            val list = ArrayList<WatchLibraryMediaEntry>(array.size())
            for (el in array) {
                if (!el.isJsonObject) continue
                parseEntryObject(el.asJsonObject, defaultType)?.let { list.add(it) }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseEntryObject(
        obj: JsonObject,
        defaultType: DirectoryMediaType
    ): WatchLibraryMediaEntry? {
        val title = obj.str("title")
            ?: obj.str("name")
            ?: obj.str("originalTitle")
            ?: return null
        if (title.isBlank()) return null

        val imdbId = obj.str("imdbId") ?: obj.str("imdb_id") ?: ""
        val tmdbId = obj.str("tmdbId") ?: obj.str("tmdb_id") ?: ""
        val id = obj.str("id") ?: obj.str("_id") ?: imdbId.ifBlank { "$defaultType:$title" }

        val rawType = obj.str("type") ?: obj.str("mediaType") ?: ""
        val mediaType = when {
            rawType.equals("series", ignoreCase = true) || rawType.equals("tv", ignoreCase = true) -> DirectoryMediaType.SERIES
            rawType.equals("movie", ignoreCase = true) -> DirectoryMediaType.MOVIES
            else -> defaultType
        }

        val status = obj.str("status") ?: ""
        val rating = obj.dbl("rating") ?: obj.dbl("userRating") ?: obj.dbl("imdbRating")
        val year = obj.str("year")
            ?: obj.str("releaseYear")
            ?: obj.str("releaseDate")?.take(4)
            ?: obj.str("firstAirDate")?.take(4)
            ?: ""

        val posterUrl = obj.str("posterUrl")
            ?: obj.str("poster")
            ?: obj.str("poster_url")
            ?: obj.str("coverImage")
            ?: ""
        val backdropUrl = obj.str("backdropUrl")
            ?: obj.str("backdrop")
            ?: obj.str("backdrop_url")
            ?: ""

        val overview = obj.str("overview")
            ?: obj.str("plot")
            ?: obj.str("description")
            ?: obj.str("synopsis")
            ?: ""

        val genres = parseGenres(obj.get("genres") ?: obj.get("genre"))
        val runtime = obj.str("runtime") ?: ""

        val progressObj = obj.get("progress")?.takeIf { it.isJsonObject }?.asJsonObject
        val season = obj.int("season") ?: progressObj?.int("season")
        val episode = obj.int("episode") ?: progressObj?.int("episode")
        val totalSeasons = obj.int("totalSeasons") ?: obj.int("numberOfSeasons")
        val totalEpisodes = obj.int("totalEpisodes") ?: obj.int("numberOfEpisodes")

        val updatedAt = obj.str("updatedAt")
            ?: obj.str("updated_at")
            ?: obj.str("modifiedAt")
            ?: obj.str("lastWatchedAt")
            ?: ""
        val createdAt = obj.str("createdAt")
            ?: obj.str("created_at")
            ?: obj.str("addedAt")
            ?: ""

        return WatchLibraryMediaEntry(
            id = id,
            title = title,
            imdbId = imdbId,
            tmdbId = tmdbId,
            mediaType = mediaType,
            status = status,
            rating = rating,
            year = year,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            overview = overview,
            genres = genres,
            runtime = runtime,
            season = season,
            episode = episode,
            totalSeasons = totalSeasons,
            totalEpisodes = totalEpisodes,
            createdAt = createdAt,
            updatedAt = updatedAt,
            createdAtMs = parseIsoTimestamp(createdAt),
            updatedAtMs = parseIsoTimestamp(updatedAt)
        )
    }

    private fun parseGenres(el: JsonElement?): List<String> {
        if (el == null || el.isJsonNull) return emptyList()
        if (el.isJsonArray) {
            return el.asJsonArray.mapNotNull { item ->
                when {
                    item.isJsonPrimitive -> item.asString.trim().takeIf { it.isNotBlank() }
                    item.isJsonObject -> item.asJsonObject.str("name")?.trim()?.takeIf { it.isNotBlank() }
                    else -> null
                }
            }
        }
        if (el.isJsonPrimitive) {
            return el.asString.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }
        }
        return emptyList()
    }

    fun parseIsoTimestamp(raw: String): Long {
        if (raw.isBlank()) return 0L
        raw.toLongOrNull()?.let { num ->
            return if (num < 10_000_000_000L) num * 1000L else num
        }
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(raw.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun filterAndSort(
        entries: List<WatchLibraryMediaEntry>,
        filter: MediaHubFilter,
        selectedStatus: String?,
        selectedGenre: String?,
        query: String,
        sort: MediaHubSort
    ): List<WatchLibraryMediaEntry> {
        val trimmedQuery = query.trim().lowercase(Locale.US)
        val filtered = entries.filter { entry ->
            val matchesType = when (filter) {
                MediaHubFilter.ALL -> true
                MediaHubFilter.MOVIES -> entry.mediaType == DirectoryMediaType.MOVIES
                MediaHubFilter.SERIES -> entry.mediaType == DirectoryMediaType.SERIES
            }
            val matchesStatus = selectedStatus.isNullOrBlank() ||
                entry.formattedStatus.equals(selectedStatus, ignoreCase = true)
            val matchesGenre = selectedGenre.isNullOrBlank() ||
                entry.genres.any { it.equals(selectedGenre, ignoreCase = true) }
            val matchesQuery = trimmedQuery.isBlank() ||
                entry.title.lowercase(Locale.US).contains(trimmedQuery) ||
                entry.year.contains(trimmedQuery) ||
                entry.imdbId.lowercase(Locale.US).contains(trimmedQuery) ||
                entry.genres.any { it.lowercase(Locale.US).contains(trimmedQuery) }

            matchesType && matchesStatus && matchesGenre && matchesQuery
        }

        return when (sort) {
            MediaHubSort.MODIFIED -> filtered.sortedByDescending { it.effectiveSortMs }
            MediaHubSort.CREATED -> filtered.sortedByDescending { if (it.createdAtMs > 0L) it.createdAtMs else it.updatedAtMs }
            MediaHubSort.RATING -> filtered.sortedByDescending { it.rating ?: 0.0 }
            MediaHubSort.TITLE -> filtered.sortedBy { it.title.lowercase(Locale.US) }
        }
    }

    fun extractAvailableGenres(entries: List<WatchLibraryMediaEntry>): List<String> {
        return entries
            .flatMap { it.genres }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)
    }

    fun extractAvailableStatuses(entries: List<WatchLibraryMediaEntry>): List<String> {
        return entries
            .map { it.formattedStatus }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun JsonObject.str(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return el.asString.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }

    private fun JsonObject.int(key: String): Int? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return try { el.asInt } catch (_: Exception) { el.asString.toIntOrNull() }
    }

    private fun JsonObject.dbl(key: String): Double? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return try { el.asDouble } catch (_: Exception) { el.asString.toDoubleOrNull() }
    }
}
