package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryItem
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryResult
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WatchLibraryPrefState(
    val inCustomDir: Boolean,
    val isIgnored: Boolean,
    val identifier: String,
    val title: String
)

data class ScrobbleOutcome(
    val item: WatchLibraryItem? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

data class AutoScrobbleMilestoneState(
    var startSent: Boolean = false,
    var mid50Sent: Boolean = false,
    var completedSent: Boolean = false
) {
    fun reset() {
        startSent = false
        mid50Sent = false
        completedSent = false
    }
}

/**
 * Coordinates Watch Library status checks, ignore preferences, and scrobbling for the in-app VLC player.
 */
object PlayerWatchLibraryHelper {

    fun inspectPreferences(
        context: Context,
        file: FileItem,
        explicitImdbId: String? = null
    ): WatchLibraryPrefState {
        val dirManager = MediaDirectoryManager.getInstance(context)
        val dirType = dirManager.resolveDirectoryType(file.rawPath)
        val inCustomDir = dirType == DirectoryMediaType.MOVIES || dirType == DirectoryMediaType.SERIES

        val parsed = MediaTitleParser.parse(file.name)
        val omdb = OmdbMetadataCacheDb.getInstance(context).getForMedia(parsed, file.rawPath)
        val title = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
        val identifier = explicitImdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
            ?: omdb?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
            ?: parsed.cleanTitle

        val isIgnored = WatchLibraryManager.isNeverAddToWatchLibrary(context, identifier, title)
        return WatchLibraryPrefState(
            inCustomDir = inCustomDir,
            isIgnored = isIgnored,
            identifier = identifier,
            title = title
        )
    }

    suspend fun fetchStatus(context: Context, identifier: String): WatchLibraryMediaStatus =
        withContext(Dispatchers.IO) {
            when (val res = WatchLibraryManager.checkMediaExists(context, identifier)) {
                is WatchLibraryResult.Success -> {
                    if (res.data != null) WatchLibraryMediaStatus.InLibrary(res.data)
                    else WatchLibraryMediaStatus.NotInLibrary
                }
                is WatchLibraryResult.Error -> WatchLibraryMediaStatus.Error(res.message)
            }
        }

    fun shouldAutoScrobble(
        context: Context,
        file: FileItem,
        omdb: OmdbMediaItem?,
        isNeverAddToWatchLibrary: Boolean
    ): Boolean {
        val dirManager = MediaDirectoryManager.getInstance(context)
        val dirType = dirManager.resolveDirectoryType(file.rawPath)
        val isInCustomDir = dirType == DirectoryMediaType.MOVIES || dirType == DirectoryMediaType.SERIES
        if (!isInCustomDir) return false

        val parsed = MediaTitleParser.parse(file.name)
        val isIgnored = isNeverAddToWatchLibrary ||
            WatchLibraryManager.isNeverAddToWatchLibrary(context, omdb?.imdbId, omdb?.title ?: parsed.cleanTitle)
        if (isIgnored) return false

        return WatchLibraryManager.isAutoScrobbleEnabled(context) &&
            WatchLibraryManager.getApiKey(context).isNotBlank()
    }

    /**
     * Evaluates Watch Library auto-scrobble milestones:
     * - Movies: "watching" on start, "watching" at 50%, "completed" at 70% (or end).
     * - Series: "completed" at 50% (or end) if it is the last episode, otherwise "watching".
     */
    fun nextAutoScrobbleStatus(
        isSeries: Boolean,
        currentMs: Long,
        durationMs: Long,
        isEnded: Boolean,
        milestones: AutoScrobbleMilestoneState,
        isLastEpisode: Boolean = false
    ): String? {
        if (isSeries) {
            if (!milestones.mid50Sent && (isEnded || (durationMs > 10_000L && currentMs >= durationMs * 0.50f))) {
                milestones.startSent = true
                milestones.mid50Sent = true
                milestones.completedSent = true
                return if (isLastEpisode) "completed" else "watching"
            }
            return null
        }

        if (!milestones.completedSent && (isEnded || (durationMs > 10_000L && currentMs >= durationMs * 0.70f))) {
            milestones.startSent = true
            milestones.mid50Sent = true
            milestones.completedSent = true
            return "completed"
        }
        if (!milestones.mid50Sent && durationMs > 10_000L && currentMs >= durationMs * 0.50f) {
            milestones.startSent = true
            milestones.mid50Sent = true
            return "watching"
        }
        if (!milestones.startSent) {
            milestones.startSent = true
            return "watching"
        }
        return null
    }

    suspend fun scrobble(
        context: Context,
        file: FileItem,
        omdb: OmdbMediaItem?,
        status: String? = null
    ): ScrobbleOutcome {
        val parsed = MediaTitleParser.parse(file.name)
        val isSeries = parsed.isSeries || parsed.seasonNumber != null || parsed.episodeNumber != null
        val title = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
        var imdbId = omdb?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }

        if (imdbId == null) {
            val omdbFetched = withContext(Dispatchers.IO) {
                OmdbClient.fetchMetadata(context, parsed, file.rawPath)
            }
            imdbId = omdbFetched?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
        }

        val resolvedImdbId = imdbId ?: ("tt" + Math.abs((parsed.cleanTitle + (parsed.year ?: "")).hashCode()))
        val ratingDouble = omdb?.rating?.toDoubleOrNull()
        val season = parsed.seasonNumber ?: 1
        val episode = parsed.episodeNumber ?: 1
        val effectiveStatus = status ?: if (isSeries) "watching" else "completed"

        return when (
            val result = withContext(Dispatchers.IO) {
                WatchLibraryManager.scrobble(
                    context = context,
                    imdbId = resolvedImdbId,
                    type = if (isSeries) "series" else "movie",
                    title = title,
                    season = if (isSeries) season else null,
                    episode = if (isSeries) episode else null,
                    rating = ratingDouble,
                    status = effectiveStatus
                )
            }
        ) {
            is WatchLibraryResult.Success -> {
                val msg = if (isSeries) {
                    "Watch Library ($effectiveStatus): $title S%02dE%02d".format(season, episode)
                } else {
                    "Watch Library ($effectiveStatus): $title"
                }
                ScrobbleOutcome(item = result.data, successMessage = msg)
            }
            is WatchLibraryResult.Error -> {
                ScrobbleOutcome(errorMessage = "Scrobble failed: ${result.message}")
            }
        }
    }
}
