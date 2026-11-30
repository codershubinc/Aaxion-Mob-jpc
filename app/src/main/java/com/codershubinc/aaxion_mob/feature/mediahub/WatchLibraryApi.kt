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
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Watch Library REST API client for the Movies & Series Hub.
 * Queries the paginated `/api/library` endpoint with Bearer token authentication
 * for extended rate limits and pre-caches poster artwork locally.
 */
object WatchLibraryApi {

    const val DEFAULT_PAGE_SIZE = 20

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLibraryPage(
        context: Context,
        page: Int = 1,
        limit: Int = DEFAULT_PAGE_SIZE,
        sort: MediaHubSort = MediaHubSort.MODIFIED
    ): WatchLibraryResult<WatchLibraryPage> = withContext(Dispatchers.IO) {
        val baseUrl = WatchLibraryManager.getBaseUrl(context)
        val apiKey = WatchLibraryManager.getApiKey(context)

        if (baseUrl.isBlank()) {
            return@withContext WatchLibraryResult.Error("Watch Library server URL is not configured in Settings")
        }

        val rawUrl = ApiEndpoints.url(baseUrl, ApiEndpoints.WATCH_LIBRARY.LIBRARY)
        val httpUrl = rawUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("page", page.coerceAtLeast(1).toString())
            ?.addQueryParameter("limit", limit.coerceIn(1, 100).toString())
            ?.addQueryParameter("sort", sort.apiSort)
            ?.addQueryParameter("order", sort.apiOrder)
            ?.build()
            ?: return@withContext WatchLibraryResult.Error("Invalid Watch Library URL")

        val cleanKey = if (apiKey.startsWith("Bearer ", ignoreCase = true)) {
            apiKey.substring(7).trim()
        } else {
            apiKey.trim()
        }

        val builder = Request.Builder().url(httpUrl).get()
        if (cleanKey.isNotBlank()) {
            builder.header("Authorization", "Bearer $cleanKey")
            builder.header("x-api-key", cleanKey)
        }

        try {
            httpClient.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val parsedPage = parseLibraryPageJson(body, page, limit)
                    val posterCache = PosterCacheManager.getInstance(context)
                    parsedPage.items.forEach { entry ->
                        if (entry.hasPoster) {
                            posterCache.cachePosterAsync(entry.posterUrl, this)
                        }
                    }
                    WatchLibraryResult.Success(parsedPage)
                } else {
                    WatchLibraryResult.Error("Watch Library API error (${response.code})")
                }
            }
        } catch (e: Exception) {
            WatchLibraryResult.Error(e.localizedMessage ?: "Failed to load Watch Library")
        }
    }

    fun parseLibraryPageJson(
        jsonString: String,
        page: Int = 1,
        limit: Int = DEFAULT_PAGE_SIZE
    ): WatchLibraryPage {
        if (jsonString.isBlank()) return WatchLibraryPage(emptyList(), 0, page, limit)
        return try {
            val root = JsonParser.parseString(jsonString)
            val array: JsonArray
            val total: Int
            when {
                root.isJsonArray -> {
                    array = root.asJsonArray
                    total = array.size()
                }
                root.isJsonObject -> {
                    val obj = root.asJsonObject
                    array = obj.getAsJsonArray("items")
                        ?: obj.getAsJsonArray("movies")
                        ?: obj.getAsJsonArray("series")
                        ?: obj.getAsJsonArray("data")
                        ?: obj.getAsJsonArray("results")
                        ?: JsonArray()
                    total = obj.int("total") ?: array.size()
                }
                else -> return WatchLibraryPage(emptyList(), 0, page, limit)
            }

            val list = ArrayList<WatchLibraryMediaEntry>(array.size())
            for (el in array) {
                if (!el.isJsonObject) continue
                parseEntryObject(el.asJsonObject)?.let { list.add(it) }
            }
            WatchLibraryPage(
                items = list,
                total = total.coerceAtLeast(list.size),
                page = page,
                limit = limit
            )
        } catch (_: Exception) {
            WatchLibraryPage(emptyList(), 0, page, limit)
        }
    }

    private fun parseEntryObject(obj: JsonObject): WatchLibraryMediaEntry? {
        val title = obj.str("title")
            ?: obj.str("name")
            ?: obj.str("originalTitle")
            ?: return null
        if (title.isBlank()) return null

        val imdbId = obj.str("imdbId") ?: obj.str("imdb_id") ?: ""
        val tmdbId = obj.str("tmdbId") ?: obj.str("tmdb_id") ?: ""
        val id = obj.str("id") ?: obj.str("_id") ?: imdbId.ifBlank { title }

        val rawType = obj.str("type") ?: obj.str("mediaType") ?: "movie"
        val mediaType = if (rawType.equals("series", ignoreCase = true) || rawType.equals("tv", ignoreCase = true)) {
            DirectoryMediaType.SERIES
        } else {
            DirectoryMediaType.MOVIES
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
        val durationMin = obj.int("durationMinutes")
        val runtime = obj.str("runtime") ?: if (durationMin != null && durationMin > 0) "${durationMin} min" else ""
        val director = obj.str("director") ?: ""
        val network = obj.str("network") ?: ""

        val progressObj = obj.get("progress")?.takeIf { it.isJsonObject }?.asJsonObject
        val season = obj.int("season") ?: progressObj?.int("season")
        val episode = obj.int("episode") ?: progressObj?.int("episode")
        val totalSeasons = obj.int("totalSeasons") ?: obj.int("numberOfSeasons")
        val totalEpisodes = obj.int("totalEpisodes") ?: obj.int("numberOfEpisodes")

        val lastSeen = obj.str("lastSeen") ?: obj.str("lastWatchedAt") ?: ""
        val updatedAt = obj.str("updatedAt")
            ?: obj.str("updated_at")
            ?: obj.str("modifiedAt")
            ?: lastSeen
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
            director = director,
            network = network,
            season = season,
            episode = episode,
            totalSeasons = totalSeasons,
            totalEpisodes = totalEpisodes,
            lastSeen = lastSeen,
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
                entry.director.lowercase(Locale.US).contains(trimmedQuery) ||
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
