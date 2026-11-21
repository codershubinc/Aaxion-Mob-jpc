package com.codershubinc.aaxion_mob.core.media

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.model.FileItem
import java.util.Locale

/**
 * Curated metadata structure tailored for system MediaSession notifications and lockscreen controls.
 */
data class CuratedMediaMetadata(
    val title: String,
    val subtitle: String,
    val album: String,
    val posterUrl: String?,
    val isMarkedSeries: Boolean,
    val isMarkedMovie: Boolean,
    val omdbItem: OmdbMediaItem? = null,
    val playerSubtitle: String = subtitle
)

/**
 * Resolves curated media metadata (IMDb title, Season/Episode, rating, year, genre)
 * based on whether the enclosing directory is marked as Movies or Series.
 */
object VideoCuratedMetadataResolver {

    fun resolve(
        context: Context,
        file: FileItem,
        customTitle: String? = null,
        fallbackArtworkUrl: String? = null
    ): CuratedMediaMetadata {
        val dirManager = MediaDirectoryManager.getInstance(context)
        val dirType = dirManager.resolveDirectoryType(file.rawPath)

        val isMarkedSeries = dirType == DirectoryMediaType.SERIES
        val isMarkedMovie = dirType == DirectoryMediaType.MOVIES

        val omdbDb = OmdbMetadataCacheDb.getInstance(context)
        val parsed = MediaTitleParser.parse(
            rawName = file.name,
            isSeriesHint = isMarkedSeries || (!isMarkedMovie && dirType == DirectoryMediaType.NONE)
        )
        val omdb = omdbDb.getForMedia(parsed, file.rawPath) ?: omdbDb.get(file.rawPath)

        return formatCuratedMetadata(
            file = file,
            dirType = dirType,
            parsed = parsed,
            omdb = omdb,
            customTitle = customTitle,
            fallbackArtworkUrl = fallbackArtworkUrl
        )
    }

    fun formatCuratedMetadata(
        file: FileItem,
        dirType: DirectoryMediaType,
        parsed: ParsedMediaInfo,
        omdb: OmdbMediaItem? = null,
        customTitle: String? = null,
        fallbackArtworkUrl: String? = null
    ): CuratedMediaMetadata {
        val isMarkedSeries = dirType == DirectoryMediaType.SERIES
        val isMarkedMovie = dirType == DirectoryMediaType.MOVIES

        val resolvedPoster = (omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" })
            ?: fallbackArtworkUrl

        return when {
            isMarkedSeries -> {
                // SERIES: Title from IMDb/DB cache (Title + Season + Ep)
                val baseTitle = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
                val seasonEp = parsed.seasonEpisodeBadge

                val displayTitle = when {
                    !parsed.episodeTitle.isNullOrBlank() && seasonEp != null ->
                        "$baseTitle $seasonEp • ${parsed.episodeTitle}"
                    seasonEp != null ->
                        "$baseTitle $seasonEp"
                    parsed.episodeNumber != null ->
                        String.format(Locale.US, "%s EP %02d", baseTitle, parsed.episodeNumber)
                    parsed.seasonNumber != null ->
                        String.format(Locale.US, "%s Season %d", baseTitle, parsed.seasonNumber)
                    else -> parsed.getFormattedTitle(baseTitle)
                }

                // Curated Subtitle for MediaSession: Season Name + Year + Rating
                val fullSubtitleParts = mutableListOf<String>()
                val playerSubtitleParts = mutableListOf<String>()

                val seasonPart = if (parsed.episodeTitle.isNullOrBlank() && parsed.seasonBadgeLong != null) {
                    parsed.seasonBadgeLong
                } else if (!parsed.episodeTitle.isNullOrBlank() && seasonEp == null) {
                    parsed.episodeTitle
                } else if (parsed.seasonNumber != null) {
                    "Season ${parsed.seasonNumber}"
                } else {
                    null
                }

                if (seasonPart != null) {
                    fullSubtitleParts.add(seasonPart)
                    playerSubtitleParts.add(seasonPart)
                }
                if (!omdb?.year.isNullOrBlank()) {
                    fullSubtitleParts.add(omdb!!.year)
                    playerSubtitleParts.add(omdb!!.year)
                }
                if (!omdb?.formattedRating.isNullOrBlank()) {
                    fullSubtitleParts.add(omdb!!.formattedRating)
                }

                val subtitle = if (fullSubtitleParts.isNotEmpty()) {
                    fullSubtitleParts.joinToString(" • ")
                } else {
                    parsed.seasonBadgeLong ?: "TV Series"
                }

                val playerSubtitle = if (playerSubtitleParts.isNotEmpty()) {
                    playerSubtitleParts.joinToString(" • ")
                } else {
                    subtitle
                }

                val album = omdb?.genre?.takeIf { it.isNotBlank() } ?: "TV Series"

                CuratedMediaMetadata(
                    title = displayTitle,
                    subtitle = subtitle,
                    album = album,
                    posterUrl = resolvedPoster,
                    isMarkedSeries = true,
                    isMarkedMovie = false,
                    omdbItem = omdb,
                    playerSubtitle = playerSubtitle
                )
            }

            isMarkedMovie -> {
                // MOVIES: Title from IMDb/DB cache
                val baseTitle = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
                val displayTitle = if (!omdb?.year.isNullOrBlank() && !baseTitle.contains(omdb.year)) {
                    "$baseTitle (${omdb.year})"
                } else if (parsed.year != null && !baseTitle.contains(parsed.year)) {
                    "$baseTitle (${parsed.year})"
                } else {
                    baseTitle
                }

                // Curated Subtitle: Year + Rating + Runtime
                val fullSubtitleParts = mutableListOf<String>()
                val playerSubtitleParts = mutableListOf<String>()

                if (!omdb?.year.isNullOrBlank()) {
                    fullSubtitleParts.add(omdb!!.year)
                    playerSubtitleParts.add(omdb!!.year)
                }
                if (!omdb?.formattedRating.isNullOrBlank()) {
                    fullSubtitleParts.add(omdb!!.formattedRating)
                }
                if (!omdb?.runtime.isNullOrBlank() && omdb!!.runtime != "N/A") {
                    fullSubtitleParts.add(omdb!!.runtime)
                    playerSubtitleParts.add(omdb!!.runtime)
                }

                val subtitle = if (fullSubtitleParts.isNotEmpty()) {
                    fullSubtitleParts.joinToString(" • ")
                } else {
                    "Movie"
                }

                val playerSubtitle = if (playerSubtitleParts.isNotEmpty()) {
                    playerSubtitleParts.joinToString(" • ")
                } else {
                    subtitle
                }

                val album = omdb?.genre?.takeIf { it.isNotBlank() } ?: "Movie"

                CuratedMediaMetadata(
                    title = displayTitle,
                    subtitle = subtitle,
                    album = album,
                    posterUrl = resolvedPoster,
                    isMarkedSeries = false,
                    isMarkedMovie = true,
                    omdbItem = omdb,
                    playerSubtitle = playerSubtitle
                )
            }

            else -> {
                // Unmarked directory: keep existing behavior
                val displayTitle = customTitle ?: parsed.getFormattedTitle(omdb?.title)
                val subtitle = parsed.seasonBadgeLong ?: omdb?.year ?: "In-App VLC Player"
                val album = omdb?.genre?.takeIf { it.isNotBlank() } ?: "Aaxion Video"

                CuratedMediaMetadata(
                    title = displayTitle,
                    subtitle = subtitle,
                    album = album,
                    posterUrl = resolvedPoster,
                    isMarkedSeries = false,
                    isMarkedMovie = false,
                    omdbItem = omdb,
                    playerSubtitle = subtitle
                )
            }
        }
    }
}
