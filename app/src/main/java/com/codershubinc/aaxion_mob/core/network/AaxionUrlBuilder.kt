package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.media.stats.SongKeyHelper
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.ResolvedShareBaseUrls
import com.codershubinc.aaxion_mob.core.server.CheckedServerEndpoint
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Centralized URL builder for file streaming, downloads, thumbnails, and preview endpoints.
 * Handles trailing slash normalization, global [ServerHandler] fallback, and standard UTF-8 encoding.
 */
object AaxionUrlBuilder {
    fun cleanBaseUrl(baseUrl: String): String {
        val raw = baseUrl.ifBlank { ServerHandler.getServerUri() }
        return ServerEndpointNormalizer.normalizeServerUri(raw).ifBlank { raw.trimEnd('/') }
    }

    fun encodePath(rawPath: String): String =
        try {
            URLEncoder.encode(rawPath, StandardCharsets.UTF_8.toString())
        } catch (e: Exception) {
            rawPath
        }

    fun buildStreamUrl(baseUrl: String, rawPath: String, token: String): String {
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.FILES.STREAM)
        val encoded = encodePath(rawPath)
        return "$base?path=$encoded&tkn=$token"
    }

    fun buildDownloadUrl(baseUrl: String, rawPath: String, token: String): String {
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.FILES.DOWNLOAD)
        val encoded = encodePath(rawPath)
        return "$base?path=$encoded&tkn=$token"
    }

    fun buildThumbUrl(baseUrl: String, rawPath: String, token: String = ""): String {
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.IMAGES.THUMB)
        val encoded = encodePath(rawPath)
        return if (token.isNotEmpty()) {
            "$base?path=$encoded&tkn=$token"
        } else {
            "$base?path=$encoded"
        }
    }

    fun buildImageViewUrl(baseUrl: String, rawPath: String, token: String = ""): String {
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.IMAGES.VIEW)
        val encoded = encodePath(rawPath)
        return if (token.isNotEmpty()) {
            "$base?path=$encoded&tkn=$token"
        } else {
            "$base?path=$encoded"
        }
    }

    fun buildMusicStreamUrl(baseUrl: String, trackId: Long, token: String): String {
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.MUSIC.STREAM)
        return "$base?id=$trackId&tkn=$token"
    }

    fun buildMusicSubsStreamUrl(
        baseUrl: String,
        trackId: Long? = null,
        videoId: String? = null,
        token: String = ""
    ): String {
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.MUSIC.SUBS_STREAM)
        val idParam = when {
            trackId != null -> "id=$trackId"
            !videoId.isNullOrBlank() -> "videoId=${encodePath(videoId)}"
            else -> return ""
        }
        return if (token.isNotBlank()) "$base?$idParam&tkn=${encodePath(token)}" else "$base?$idParam"
    }

    fun buildMusicArtworkUrl(baseUrl: String, imagePath: String, token: String = ""): String {
        if (imagePath.isBlank()) return ""
        val base = ApiEndpoints.url(cleanBaseUrl(baseUrl), ApiEndpoints.IMAGES.VIEW)
        val encoded = encodePath(imagePath)
        return if (token.isNotEmpty()) {
            "$base?path=$encoded&tkn=$token"
        } else {
            "$base?path=$encoded"
        }
    }

    /**
     * Resolves the cached or fetched artist portrait URL from `/api/v1/music/stats/artist-image/{artistKey}`.
     */
    fun buildArtistImageUrl(
        baseUrl: String,
        artistName: String,
        artistKey: String = "",
        imageUrl: String = ""
    ): String {
        val cleanBase = cleanBaseUrl(baseUrl)
        val cleanImg = imageUrl.trim()
        if (cleanImg.startsWith("http://", ignoreCase = true) || cleanImg.startsWith("https://", ignoreCase = true)) {
            return cleanImg
        }
        if (cleanBase.isBlank()) return ""
        if (cleanImg.isNotBlank()) {
            val rel = if (cleanImg.startsWith("/")) cleanImg else "/$cleanImg"
            return "$cleanBase$rel"
        }
        val cleanArtist = artistName.trim()
        val resolvedKey = artistKey.trim().ifBlank { SongKeyHelper.canonicalArtistKey(cleanArtist) }
        if (resolvedKey.isBlank()) return ""
        val baseEndpoint = "${ApiEndpoints.url(cleanBase, ApiEndpoints.MUSIC_STATS.ARTIST_IMAGE)}/${encodePath(resolvedKey)}"
        return if (cleanArtist.isNotBlank()) "$baseEndpoint?name=${encodePath(cleanArtist)}" else baseEndpoint
    }

    /**
     * Builds a public one-time share download URL from a `/api/v1/share/temp/request` response.
     */
    fun buildTempShareUrl(baseUrl: String, shareToken: String, shareLink: String = ""): String {
        val cleanBase = ServerEndpointNormalizer.normalizeServerUri(baseUrl)
        if (cleanBase.isBlank()) return ""
        val cleanToken = shareToken.trim()
        if (cleanToken.isNotBlank()) {
            return ApiEndpoints.url(cleanBase, "${ApiEndpoints.FILES.SHARE_DOWNLOAD}/$cleanToken")
        }
        val cleanLink = shareLink.trim()
        if (cleanLink.isNotBlank()) {
            return ApiEndpoints.url(cleanBase, cleanLink)
        }
        return ""
    }

    /**
     * Resolves the best Local (LAN) and Tunnel (Remote) base URLs for sharing files.
     */
    fun resolveShareBaseUrls(
        activeServerUri: String,
        configuredTunnelUri: String,
        checkedEndpoints: List<CheckedServerEndpoint> = emptyList(),
        discoveredLanUris: List<String> = emptyList(),
        savedUri: String = ""
    ): ResolvedShareBaseUrls {
        val normalizedActive = ServerEndpointNormalizer.normalizeServerUri(activeServerUri)
        val normalizedTunnel = ServerEndpointNormalizer.normalizeServerUri(configuredTunnelUri)
        val normalizedSaved = ServerEndpointNormalizer.normalizeServerUri(savedUri)

        val localBase = when {
            normalizedActive.isNotBlank() && ServerEndpointNormalizer.isLocalServerUri(normalizedActive) ->
                normalizedActive
            else -> checkedEndpoints
                .firstOrNull { it.isReachable && ServerEndpointNormalizer.isLocalServerUri(it.uri) }
                ?.uri
                ?.let { ServerEndpointNormalizer.normalizeServerUri(it) }
                ?: discoveredLanUris
                    .firstOrNull { ServerEndpointNormalizer.isLocalServerUri(it) }
                    ?.let { ServerEndpointNormalizer.normalizeServerUri(it) }
                ?: normalizedSaved.takeIf { it.isNotBlank() && ServerEndpointNormalizer.isLocalServerUri(it) }
        }?.takeIf { it.isNotBlank() }

        val tunnelBase = when {
            normalizedTunnel.isNotBlank() -> normalizedTunnel
            normalizedActive.isNotBlank() && !ServerEndpointNormalizer.isLocalServerUri(normalizedActive) ->
                normalizedActive
            else -> normalizedSaved.takeIf { it.isNotBlank() && !ServerEndpointNormalizer.isLocalServerUri(it) }
        }?.takeIf { it.isNotBlank() }

        return ResolvedShareBaseUrls(
            localBaseUrl = localBase,
            tunnelBaseUrl = tunnelBase
        )
    }
}

fun FileItem.buildStreamUrl(baseUrl: String, token: String): String =
    AaxionUrlBuilder.buildStreamUrl(baseUrl, rawPath, token)

fun FileItem.buildDownloadUrl(baseUrl: String, token: String): String =
    AaxionUrlBuilder.buildDownloadUrl(baseUrl, rawPath, token)

fun FileItem.buildThumbUrl(baseUrl: String, token: String = ""): String =
    AaxionUrlBuilder.buildThumbUrl(baseUrl, rawPath, token)

fun FileItem.buildImageViewUrl(baseUrl: String, token: String = ""): String =
    AaxionUrlBuilder.buildImageViewUrl(baseUrl, rawPath, token)

fun com.codershubinc.aaxion_mob.core.model.MusicTrack.buildStreamUrl(baseUrl: String, token: String): String =
    AaxionUrlBuilder.buildMusicStreamUrl(baseUrl, id, token)

fun com.codershubinc.aaxion_mob.core.model.MusicTrack.buildArtworkUrl(baseUrl: String, token: String = ""): String =
    AaxionUrlBuilder.buildMusicArtworkUrl(baseUrl, imagePath, token)

