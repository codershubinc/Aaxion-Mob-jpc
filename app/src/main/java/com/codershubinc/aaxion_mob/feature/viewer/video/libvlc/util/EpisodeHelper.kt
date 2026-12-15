package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Utility responsible for extracting parent directories, querying sibling files from the server,
 * identifying episodes via [MediaTitleParser], sorting them naturally, and fetching watched progress.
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
     * Queries the server API for all video files in the parent directory of [currentFile],
     * parses each file's season/episode metadata, orders them in chronological episode order,
     * and maps each item to an [EpisodeItem] populated with watched progress from [VideoMetadataCacheDb].
     */
    suspend fun fetchDirectoryEpisodes(
        currentFile: FileItem,
        serverUri: String = "",
        token: String?,
        cacheDb: VideoMetadataCacheDb
    ): List<EpisodeItem> = withContext(Dispatchers.IO) {
        val effectiveServerUri = ServerHandler.resolveForRequest(serverUri)
        if (effectiveServerUri.isBlank()) return@withContext emptyList()

        val parentDir = getParentDirectory(currentFile.rawPath)
        val authHeader = if (!token.isNullOrBlank()) "Bearer $token" else ""

        try {
            val api = Fetcher.getInstance().getService(effectiveServerUri)
            val response = api.listFiles(parentDir, authHeader)
            if (!response.isSuccessful) return@withContext emptyList()

            val rawFiles = response.body() ?: emptyList()
            val videoFiles = rawFiles.filter { it.isVideo }
            if (videoFiles.isEmpty()) return@withContext emptyList()

            // Parse each video file
            val parsedList = videoFiles.map { file ->
                file to MediaTitleParser.parse(file.name, isSeriesHint = true)
            }

            // Natural episode sorting comparator
            val comparator = Comparator<Pair<FileItem, ParsedMediaInfo>> { (f1, p1), (f2, p2) ->
                val s1 = p1.seasonNumber ?: 1
                val s2 = p2.seasonNumber ?: 1
                if (s1 != s2) {
                    return@Comparator s1.compareTo(s2)
                }
                val ep1 = p1.episodeNumber
                val ep2 = p2.episodeNumber
                if (ep1 != null && ep2 != null && ep1 != ep2) {
                    return@Comparator ep1.compareTo(ep2)
                }
                // Fallback to natural filename comparison (handles "1", "2", "10" correctly)
                naturalCompare(f1.name, f2.name)
            }

            val sorted = parsedList.sortedWith(comparator)

            // Map to EpisodeItem with persistent progress
            sorted.map { (file, parsed) ->
                val meta = cacheDb.get(file.rawPath)
                EpisodeItem(
                    file = file,
                    parsed = parsed,
                    isCurrent = file.rawPath == currentFile.rawPath,
                    progressMs = meta?.positionMs ?: 0L,
                    durationMs = meta?.durationMs ?: 0L
                )
            }
        } catch (e: Exception) {
            emptyList()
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
