package com.codershubinc.aaxion_mob.feature.drive.util

import com.codershubinc.aaxion_mob.core.media.RecentMediaItem

object SeriesContinueHelper {
    /**
     * Finds the most recently played video episode within [currentDirPath] from [recentItems].
     * Matches episodes directly inside [currentDirPath] or any of its subdirectories (e.g., Season folders).
     */
    fun findLastPlayedEpisode(
        currentDirPath: String,
        recentItems: List<RecentMediaItem>
    ): RecentMediaItem? {
        val normalizedDir = DrivePathHelper.normalizePath(currentDirPath)
        val dirPrefix = if (normalizedDir == "/") "/" else "$normalizedDir/"
        return recentItems
            .asSequence()
            .filter { it.isVideo && it.rawPath.isNotBlank() }
            .filter { item ->
                val normItemPath = DrivePathHelper.normalizePath(item.rawPath)
                if (dirPrefix == "/") true else normItemPath.startsWith(dirPrefix)
            }
            .maxByOrNull { it.lastPlayedTs }
    }
}
