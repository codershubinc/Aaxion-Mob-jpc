package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Result of scanning a parent directory for sibling episodes (series) or movie cards (movies).
 */
data class DirectoryPlaylistResult(
    val items: List<EpisodeItem>,
    val isSeriesContext: Boolean
)

/**
 * Utility responsible for extracting parent directories, querying sibling files from the server,
 * classifying series vs movie folders, sorting naturally, and enriching card metadata.
 */
object EpisodeHelper {

    /**
     * Resolves the parent directory path from a raw path.
     * Example: "/Anime/Solo Leveling/S01E01.mkv" -> "/Anime/Solo Leveling"
     * Example: "movie.mp4" -> "/"
     */
    fun getParentDirectory(rawPath: String): String {
        val dir = rawPath.substringBeforeLast('/', "")
        return if (dir.isBlank()) "/" else dir
    }

    /**
     * Extracts a user-friendly display name for the directory.
     * Example: "/Anime/Solo Leveling Season 1" -> "Solo Leveling Season 1"
     */
    fun getDirectoryDisplayName(dirPath: String): String {
        return dirPath.substringAfterLast('/').ifBlank { "Videos" }
    }

    /**
     * Determines whether the active video directory should behave as a sequential Series episode
     * list or as a standalone Movie showcase grid.
     */
    fun classifyDirectoryAsSeries(
        dirType: DirectoryMediaType,
        currentFileName: String,
        siblingFileNames: List<String>
    ): Boolean {
        return when (dirType) {
            DirectoryMediaType.MOVIES -> false
            DirectoryMediaType.SERIES -> true
            DirectoryMediaType.NONE -> {
                val currentParsed = MediaTitleParser.parse(currentFileName, isSeriesHint = false)
                if (currentParsed.isSeries || currentParsed.seasonNumber != null || currentParsed.episodeNumber != null) {
                    return true
                }
                val seriesSiblings = siblingFileNames.count { name ->
                    val p = MediaTitleParser.parse(name, isSeriesHint = false)
                    p.isSeries || p.seasonNumber != null || p.episodeNumber != null
                }
                seriesSiblings >= 2
            }
        }
    }

    /**
     * Queries the server API for all video files in the parent directory of [currentFile],
     * detects series vs movie context, orders appropriately, and enriches each [EpisodeItem]
     * with cached resume progress and local OMDb / poster / thumbnail metadata.
     */
    suspend fun fetchDirectoryEpisodes(
        currentFile: FileItem,
        serverUri: String = "",
        token: String?,
        cacheDb: VideoMetadataCacheDb,
        context: Context? = null
    ): DirectoryPlaylistResult = withContext(Dispatchers.IO) {
        val dirType = context?.let {
            MediaDirectoryManager.getInstance(it).resolveDirectoryType(currentFile.rawPath)
        } ?: DirectoryMediaType.NONE
        val initialIsSeries = classifyDirectoryAsSeries(dirType, currentFile.name, emptyList())

        val effectiveServerUri = ServerHandler.resolveForRequest(serverUri)
        if (effectiveServerUri.isBlank()) {
            return@withContext DirectoryPlaylistResult(emptyList(), initialIsSeries)
        }

        val parentDir = getParentDirectory(currentFile.rawPath)
        val authHeader = if (!token.isNullOrBlank()) "Bearer $token" else ""

        try {
            val api = Fetcher.getInstance().getService(effectiveServerUri)
            val response = api.listFiles(parentDir, authHeader)
            if (!response.isSuccessful) {
                return@withContext DirectoryPlaylistResult(emptyList(), initialIsSeries)
            }

            val rawFiles = response.body() ?: emptyList()
            val videoFiles = rawFiles.filter { it.isVideo }
            if (videoFiles.isEmpty()) {
                return@withContext DirectoryPlaylistResult(emptyList(), initialIsSeries)
            }

            val isSeriesContext = classifyDirectoryAsSeries(
                dirType = dirType,
                currentFileName = currentFile.name,
                siblingFileNames = videoFiles.map { it.name }
            )

            val parsedList = videoFiles.map { file ->
                file to MediaTitleParser.parse(file.name, isSeriesHint = isSeriesContext)
            }

            val comparator = if (isSeriesContext) {
                Comparator<Pair<FileItem, ParsedMediaInfo>> { (f1, p1), (f2, p2) ->
                    val s1 = p1.seasonNumber ?: 1
                    val s2 = p2.seasonNumber ?: 1
                    if (s1 != s2) return@Comparator s1.compareTo(s2)
                    val ep1 = p1.episodeNumber
                    val ep2 = p2.episodeNumber
                    if (ep1 != null && ep2 != null && ep1 != ep2) return@Comparator ep1.compareTo(ep2)
                    naturalCompare(f1.name, f2.name)
                }
            } else {
                Comparator<Pair<FileItem, ParsedMediaInfo>> { (f1, p1), (f2, p2) ->
                    val t1 = p1.getFormattedTitle(null).ifBlank { f1.nameWithoutExtension }
                    val t2 = p2.getFormattedTitle(null).ifBlank { f2.nameWithoutExtension }
                    naturalCompare(t1, t2)
                }
            }

            val sorted = parsedList.sortedWith(comparator)
            val omdbDb = context?.let { OmdbMetadataCacheDb.getInstance(it) }
            val posterCache = context?.let { PosterCacheManager.getInstance(it) }

            val items = sorted.map { (file, parsed) ->
                val meta = cacheDb.get(file.rawPath)
                val omdb = omdbDb?.let { db -> db.getForMedia(parsed, file.rawPath) ?: db.get(file.rawPath) }
                val rawPoster = omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }
                val resolvedPoster = when {
                    !rawPoster.isNullOrBlank() -> {
                        val cached = posterCache?.getCachedFile(rawPoster)
                        if (cached != null && cached.exists()) cached.absolutePath else rawPoster
                    }
                    !isSeriesContext && effectiveServerUri.isNotBlank() ->
                        AaxionUrlBuilder.buildThumbUrl(effectiveServerUri, file.rawPath, token.orEmpty())
                    else -> null
                }
                val cleanTitle = omdb?.title?.takeIf { it.isNotBlank() && it != "N/A" }
                    ?: parsed.getFormattedTitle(null).ifBlank { file.nameWithoutExtension }

                EpisodeItem(
                    file = file,
                    parsed = parsed,
                    isCurrent = file.rawPath == currentFile.rawPath,
                    progressMs = meta?.positionMs ?: 0L,
                    durationMs = meta?.durationMs ?: 0L,
                    displayTitle = cleanTitle,
                    posterUrl = resolvedPoster,
                    year = omdb?.year?.takeIf { it.isNotBlank() && it != "N/A" } ?: parsed.year,
                    rating = omdb?.formattedRating?.takeIf { it.isNotBlank() },
                    genre = omdb?.genre?.takeIf { it.isNotBlank() && it != "N/A" }
                )
            }
            DirectoryPlaylistResult(items = items, isSeriesContext = isSeriesContext)
        } catch (e: Exception) {
            DirectoryPlaylistResult(emptyList(), initialIsSeries)
        }
    }

    /**
     * Natural alphanumeric comparison for strings containing numbers.
     * Ensures "Ep 2.mp4" sorts before "Ep 10.mp4".
     */
    fun naturalCompare(s1: String, s2: String): Int {
        val splitRegex = Regex("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)")
        val parts1 = s1.split(splitRegex)
        val parts2 = s2.split(splitRegex)
        val minLen = minOf(parts1.size, parts2.size)

        for (i in 0 until minLen) {
            val p1 = parts1[i]
            val p2 = parts2[i]
            val n1 = p1.toLongOrNull()
            val n2 = p2.toLongOrNull()
            if (n1 != null && n2 != null) {
                val cmp = n1.compareTo(n2)
                if (cmp != 0) return cmp
            } else {
                val cmp = p1.compareTo(p2, ignoreCase = true)
                if (cmp != 0) return cmp
            }
        }
        return parts1.size.compareTo(parts2.size)
    }
}
