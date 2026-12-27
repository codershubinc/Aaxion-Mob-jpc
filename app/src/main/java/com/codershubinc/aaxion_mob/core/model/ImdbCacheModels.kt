package com.codershubinc.aaxion_mob.core.model

import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.google.gson.annotations.SerializedName

/**
 * Response envelope returned by GET /api/v1/imdb/cache and POST /api/v1/imdb/cache/custom.
 */
data class IMDbCacheResponseDto(
    @SerializedName("cached") val cached: Boolean = false,
    @SerializedName("data") val data: IMDbCacheEntryDto? = null
)

/**
 * Cached IMDb / OMDb entry stored on the Aaxion server keyed by exact filename.
 */
data class IMDbCacheEntryDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("filename") val filename: String = "",
    @SerializedName("searchTitle") val searchTitle: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("imdbId") val imdbId: String = "",
    @SerializedName("year") val year: String = "",
    @SerializedName("type") val type: String = "movie",
    @SerializedName("rated") val rated: String = "",
    @SerializedName("released") val released: String = "",
    @SerializedName("runtime") val runtime: String = "",
    @SerializedName("genre") val genre: String = "",
    @SerializedName("director") val director: String = "",
    @SerializedName("writer") val writer: String = "",
    @SerializedName("actors") val actors: String = "",
    @SerializedName("plot") val plot: String = "",
    @SerializedName("language") val language: String = "",
    @SerializedName("country") val country: String = "",
    @SerializedName("awards") val awards: String = "",
    @SerializedName("poster") val poster: String = "",
    @SerializedName("cachedPosterPath") val cachedPosterPath: String = "",
    @SerializedName("cachedPosterUrl") val cachedPosterUrl: String = "",
    @SerializedName("imdbRating") val imdbRating: String = "",
    @SerializedName("imdbVotes") val imdbVotes: String = "",
    @SerializedName("isCustom") val isCustom: Boolean = false,
    @SerializedName("createdAtMs") val createdAtMs: Long = 0L,
    @SerializedName("updatedAtMs") val updatedAtMs: Long = 0L
) {
    fun toOmdbMediaItem(
        queryKey: String,
        rawPath: String,
        serverBaseUrl: String = ""
    ): OmdbMediaItem {
        val resolvedUpdated = if (updatedAtMs > 0L) updatedAtMs else System.currentTimeMillis()
        val resolvedPoster = if (cachedPosterUrl.isNotBlank() && serverBaseUrl.isNotBlank()) {
            val base = serverBaseUrl.trimEnd('/')
            val rel = if (cachedPosterUrl.startsWith("/")) cachedPosterUrl else "/$cachedPosterUrl"
            "$base$rel"
        } else {
            poster
        }
        return OmdbMediaItem(
            queryKey = queryKey,
            rawPath = rawPath,
            imdbId = imdbId,
            title = title,
            year = year,
            type = type.ifBlank { "movie" },
            posterUrl = resolvedPoster,
            plot = plot,
            genre = genre,
            rating = imdbRating,
            runtime = runtime,
            director = director,
            actors = actors,
            rated = rated,
            released = released,
            imdbVotes = imdbVotes,
            isCustom = isCustom,
            lastUpdatedTs = resolvedUpdated
        )
    }
}

/**
 * Request body for POST /api/v1/imdb/cache/custom.
 * Supports either OMDb lookup by `imdbId` or direct manual metadata override (`manual = true`).
 */
data class IMDbCustomCacheRequestDto(
    @SerializedName("filename") val filename: String,
    @SerializedName("title") val title: String? = null,
    @SerializedName("imdbId") val imdbId: String? = null,
    @SerializedName("year") val year: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("poster") val poster: String? = null,
    @SerializedName("plot") val plot: String? = null,
    @SerializedName("genre") val genre: String? = null,
    @SerializedName("director") val director: String? = null,
    @SerializedName("actors") val actors: String? = null,
    @SerializedName("runtime") val runtime: String? = null,
    @SerializedName("imdbRating") val imdbRating: String? = null,
    @SerializedName("rated") val rated: String? = null,
    @SerializedName("manual") val manual: Boolean? = null
)
