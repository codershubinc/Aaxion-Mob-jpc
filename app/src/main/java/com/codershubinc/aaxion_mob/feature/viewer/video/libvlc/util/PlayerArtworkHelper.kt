package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.CuratedMediaMetadata
import com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves OMDB posters, local disk poster cache, server thumbnails, and curated video metadata.
 */
object PlayerArtworkHelper {

    fun resolveArtworkCandidate(
        context: Context,
        file: FileItem,
        serverUri: String,
        token: String,
        cachedArtworkUrl: String?
    ): String? {
        if (!cachedArtworkUrl.isNullOrBlank()) return cachedArtworkUrl

        val omdbDb = OmdbMetadataCacheDb.getInstance(context)
        val parsed = MediaTitleParser.parse(file.name, isSeriesHint = true)
        val omdb = omdbDb.getForMedia(parsed, file.rawPath) ?: omdbDb.get(file.rawPath)

        val poster = omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }
        if (!poster.isNullOrBlank()) {
            val cached = PosterCacheManager.getInstance(context).getCachedFile(poster)
            return if (cached != null && cached.exists()) cached.absolutePath else poster
        }

        if (file.isVideo && serverUri.isNotBlank()) {
            return AaxionUrlBuilder.buildThumbUrl(serverUri, file.rawPath, token)
        }
        return null
    }

    suspend fun loadCuratedMetadata(
        context: Context,
        file: FileItem,
        serverUri: String,
        token: String,
        existingArtworkUrl: String?
    ): Pair<String?, CuratedMediaMetadata> = withContext(Dispatchers.IO) {
        val dirManager = MediaDirectoryManager.getInstance(context)
        val dirType = dirManager.resolveDirectoryType(file.rawPath)
        val isSeries = dirType == DirectoryMediaType.SERIES || dirType != DirectoryMediaType.MOVIES

        val omdbDb = OmdbMetadataCacheDb.getInstance(context)
        val parsed = MediaTitleParser.parse(file.name, isSeriesHint = isSeries)
        var omdb = omdbDb.getForMedia(parsed, file.rawPath) ?: omdbDb.get(file.rawPath)

        if (omdb == null) {
            omdb = OmdbClient.fetchMetadata(context, parsed, file.rawPath)
        }

        val poster = omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }
        val resolved = if (!poster.isNullOrBlank()) {
            val cached = PosterCacheManager.getInstance(context).getCachedFile(poster)
            if (cached != null && cached.exists()) cached.absolutePath else poster
        } else if (file.isVideo && serverUri.isNotBlank()) {
            AaxionUrlBuilder.buildThumbUrl(serverUri, file.rawPath, token)
        } else null

        val effectiveUrl = resolved?.takeIf { it.isNotBlank() } ?: existingArtworkUrl
        val curated = VideoCuratedMetadataResolver.resolve(
            context = context,
            file = file,
            fallbackArtworkUrl = effectiveUrl
        )
        effectiveUrl to curated
    }
}
