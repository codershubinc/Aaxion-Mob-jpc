package com.codershubinc.aaxion_mob.core.external.watchlibrary

import android.content.Context
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/**
 * Controller for Watch Library integration: managing API key and server URL preferences,
 * verifying if titles exist, and dispatching automated or manual scrobbles to the backend.
 */
object WatchLibraryManager {

    private const val PREFS_NAME = "aaxion_watch_library_settings"
    private const val KEY_BASE_URL = "watch_library_base_url"
    private const val KEY_API_KEY = "watch_library_api_key"
    private const val KEY_AUTO_SCROBBLE = "watch_library_auto_scrobble"
    private const val KEY_IGNORED_TITLES = "watch_library_ignored_titles"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun getBaseUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_BASE_URL, null)?.trim()?.ifBlank { null }
            ?: ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL
    }

    fun setBaseUrl(context: Context, url: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_BASE_URL, url.trim().removeSuffix("/")).apply()
    }

    fun getApiKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_API_KEY, "")?.trim() ?: ""
    }

    /**
     * Returns true if the user has configured a Watch Library API key or custom server endpoint.
     */
    fun isConfigured(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasExplicitEndpoint = !prefs.getString(KEY_BASE_URL, null)?.trim().isNullOrBlank()
        val hasApiKey = getApiKey(context).isNotBlank()
        return hasApiKey || hasExplicitEndpoint
    }

    fun setApiKey(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API_KEY, key.trim()).apply()
    }

    fun isAutoScrobbleEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_SCROBBLE, true)
    }

    fun setAutoScrobbleEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_SCROBBLE, enabled).apply()
    }

    private fun normalizeKey(identifier: String): String =
        identifier.trim().lowercase()

    /**
     * Checks if a title or IMDb ID is marked as "Never add to Watch Library" in local preferences.
     */
    fun isNeverAddToWatchLibrary(context: Context, imdbId: String?, title: String?): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_IGNORED_TITLES, null) ?: return false
        if (set.isEmpty()) return false

        if (!imdbId.isNullOrBlank() && imdbId != "NOT_FOUND") {
            if (set.contains(normalizeKey(imdbId))) return true
        }
        if (!title.isNullOrBlank()) {
            if (set.contains(normalizeKey(title))) return true
        }
        return false
    }

    /**
     * Adds or removes a title and/or IMDb ID from the local "Never add to Watch Library" preference set.
     */
    fun setNeverAddToWatchLibrary(
        context: Context,
        imdbId: String?,
        title: String?,
        neverAdd: Boolean
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentSet = prefs.getStringSet(KEY_IGNORED_TITLES, null) ?: emptySet()
        val newSet = HashSet(currentSet)

        val keys = mutableListOf<String>()
        if (!imdbId.isNullOrBlank() && imdbId != "NOT_FOUND") {
            keys.add(normalizeKey(imdbId))
        }
        if (!title.isNullOrBlank()) {
            keys.add(normalizeKey(title))
        }

        if (keys.isEmpty()) return

        if (neverAdd) {
            newSet.addAll(keys)
        } else {
            newSet.removeAll(keys.toSet())
        }
        prefs.edit().putStringSet(KEY_IGNORED_TITLES, newSet).apply()
    }

    /**
     * Returns the number of titles/identifiers currently marked as "Never add to Watch Library".
     */
    fun getIgnoredCount(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_IGNORED_TITLES, null)?.size ?: 0
    }

    /**
     * Clears all local "Never add to Watch Library" preferences.
     */
    fun clearAllIgnored(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_IGNORED_TITLES).apply()
    }

    /**
     * Checks if media exists in the Watch Library by IMDb ID or Title.
     */
    suspend fun checkMediaExists(
        context: Context,
        identifier: String
    ): WatchLibraryResult<WatchLibraryItem?> = withContext(Dispatchers.IO) {
        val cleanIdentifier = identifier.trim()
        if (cleanIdentifier.isBlank()) return@withContext WatchLibraryResult.Success(null)

        val baseUrl = getBaseUrl(context)
        val apiKey = getApiKey(context)

        val encoded = URLEncoder.encode(cleanIdentifier, StandardCharsets.UTF_8.toString()).replace("+", "%20")
        val endpoint = "${ApiEndpoints.WATCH_LIBRARY.IMDB_CHECK}$encoded"
        val fullUrl = ApiEndpoints.url(baseUrl, endpoint)

        val cleanKey = if (apiKey.startsWith("Bearer ", ignoreCase = true)) apiKey.substring(7).trim() else apiKey

        val requestBuilder = Request.Builder()
            .url(fullUrl)
            .get()

        if (cleanKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $cleanKey")
            requestBuilder.header("x-api-key", cleanKey)
        }

        try {
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 404) {
                    return@withContext WatchLibraryResult.Success(null)
                }
                if (!response.isSuccessful) {
                    return@withContext WatchLibraryResult.Error("HTTP ${response.code}: ${response.message}")
                }
                val bodyStr = response.body?.string() ?: return@withContext WatchLibraryResult.Success(null)
                val json = JSONObject(bodyStr)
                if (json.optBoolean("success", false)) {
                    val itemObj = json.optJSONObject("item")
                    if (itemObj != null) {
                        val progressObj = itemObj.optJSONObject("progress")
                        val item = WatchLibraryItem(
                            id = itemObj.optString("id", ""),
                            title = itemObj.optString("title", ""),
                            imdbId = itemObj.optString("imdbId", "").takeIf { it.isNotBlank() },
                            tmdbId = itemObj.optString("tmdbId", "").takeIf { it.isNotBlank() },
                            type = itemObj.optString("type", "movie"),
                            status = itemObj.optString("status", "completed"),
                            season = progressObj?.optInt("season") ?: itemObj.optInt("season").takeIf { it > 0 },
                            episode = progressObj?.optInt("episode") ?: itemObj.optInt("episode").takeIf { it > 0 },
                            rating = if (itemObj.has("rating")) itemObj.optDouble("rating") else null,
                            totalSeasons = itemObj.optInt("totalSeasons").takeIf { it > 0 },
                            totalEpisodes = itemObj.optInt("totalEpisodes").takeIf { it > 0 }
                        )
                        return@withContext WatchLibraryResult.Success(item)
                    }
                }
                WatchLibraryResult.Success(null)
            }
        } catch (e: Exception) {
            WatchLibraryResult.Error(e.message ?: "Watch Library connection failed")
        }
    }

    /**
     * Executes a 1-step scrobble to the Watch Library webhook endpoint.
     */
    suspend fun scrobble(
        context: Context,
        imdbId: String,
        type: String, // "movie" or "series"
        title: String? = null,
        season: Int? = null,
        episode: Int? = null,
        tmdbId: String? = null,
        rating: Double? = null,
        status: String? = null
    ): WatchLibraryResult<WatchLibraryItem> = withContext(Dispatchers.IO) {
        val baseUrl = getBaseUrl(context)
        val apiKey = getApiKey(context)

        if (apiKey.isBlank()) {
            return@withContext WatchLibraryResult.Error("Watch Library API key is not configured in Settings")
        }

        val cleanKey = if (apiKey.startsWith("Bearer ", ignoreCase = true)) apiKey.substring(7).trim() else apiKey
        val isSeries = type.equals("series", ignoreCase = true)
        val effectiveStatus = status ?: if (isSeries) "watching" else "completed"

        val payload = JSONObject().apply {
            put("imdbId", imdbId)
            if (!tmdbId.isNullOrBlank()) {
                put("tmdbId", tmdbId)
            }
            if (!title.isNullOrBlank()) {
                put("title", title)
            }
            if (isSeries) {
                put("season", season ?: 1)
                put("episode", episode ?: 1)
                put("status", effectiveStatus)
            } else {
                put("status", effectiveStatus)
                if (rating != null && rating > 0.0) {
                    put("rating", rating)
                }
            }
        }

        val url = ApiEndpoints.url(baseUrl, ApiEndpoints.WATCH_LIBRARY.SCROBBLE)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $cleanKey")
            .header("x-api-key", cleanKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val json = if (bodyStr.isNotBlank()) JSONObject(bodyStr) else JSONObject()
                    val itemObj = json.optJSONObject("item")
                    val progressObj = itemObj?.optJSONObject("progress")
                    val item = WatchLibraryItem(
                        id = itemObj?.optString("id", "") ?: "",
                        title = itemObj?.optString("title", title ?: "") ?: (title ?: ""),
                        imdbId = itemObj?.optString("imdbId", imdbId) ?: imdbId,
                        tmdbId = itemObj?.optString("tmdbId", tmdbId ?: "")?.takeIf { it.isNotBlank() } ?: tmdbId,
                        type = itemObj?.optString("type", if (isSeries) "series" else "movie") ?: if (isSeries) "series" else "movie",
                        status = itemObj?.optString("status", if (isSeries) "watching" else "completed") ?: if (isSeries) "watching" else "completed",
                        season = progressObj?.optInt("season") ?: season,
                        episode = progressObj?.optInt("episode") ?: episode,
                        rating = rating
                    )
                    WatchLibraryResult.Success(item)
                } else {
                    val errMsg = try {
                        val json = JSONObject(bodyStr)
                        json.optString("message", json.optString("error", "HTTP ${response.code}"))
                    } catch (_: Exception) {
                        "HTTP ${response.code}: ${response.message}"
                    }
                    WatchLibraryResult.Error(errMsg)
                }
            }
        } catch (e: Exception) {
            WatchLibraryResult.Error(e.message ?: "Scrobble connection failed")
        }
    }
}
