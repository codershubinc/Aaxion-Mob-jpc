package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import coil.request.ImageRequest
import coil.size.Scale
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Canonical identifier and Coil [ImageRequest] helper for music artwork.
 *
 * Strips volatile transport parameters (server IP/host, port, and rotating `tkn` auth tokens)
 * so cached cover art stays matched and reusable across LAN/tunnel switches, token refreshes,
 * and offline playback inside `filesDir/music/artwork/`.
 */
object MusicArtworkCache {

    const val ARTWORK_SUBDIR = "artwork"
    const val DISK_KEY_PREFIX = "music_art_"

    /**
     * Canonical cover-artwork aspect ratio matching the Immersive Audio player stage (1:1 square).
     * Shared across track grid cards, skeletons, spotlight/quick-mix thumbnails, mini-player pills,
     * Continue Music cards, Immersive stage, and MediaSession notification bitmaps so wide/16:9 covers
     * (e.g. YouTube pillarboxed thumbnails) crop identically everywhere.
     */
    const val ARTWORK_CROP_ASPECT_RATIO: Float = 1.0f

    /**
     * Produces a stable canonical identifier independent of host/IP/port and auth tokens.
     *
     * Examples:
     * - `http://192.168.1.150:8080/api/v1/images/view?path=%2Fmusic%2Fa.png&tkn=123` -> `path:/music/a.png`
     * - `https://tunnel.aaxion.app/api/v1/images/view?path=%2Fmusic%2Fa.png&tkn=456` -> `path:/music/a.png`
     * - `/music/a.png` -> `path:/music/a.png`
     */
    fun canonicalIdentifier(artworkUrlOrPath: String): String {
        val raw = artworkUrlOrPath.trim()
        if (raw.isEmpty()) return ""

        if (raw.startsWith("file://", ignoreCase = true)) {
            val filePath = raw.substringAfter("://")
            val name = filePath.substringAfterLast('/')
            if (name.endsWith(".img") && name.removeSuffix(".img").length == 64) {
                return "hash:${name.removeSuffix(".img")}"
            }
            return "file:$filePath"
        }

        val hasScheme = raw.contains("://")
        if (!hasScheme && !raw.contains("?")) {
            return "path:$raw"
        }

        val parsedUri = runCatching { URI(raw) }.getOrNull()
        val rawQuery = parsedUri?.rawQuery ?: raw.substringAfter('?', "").substringBefore('#')
        val endpointPath = parsedUri?.path ?: raw.substringBefore('?')

        if (rawQuery.isNotBlank()) {
            val params = parseQueryParams(rawQuery)
            val targetPath = params.firstOrNull { it.first == "path" }?.second
            if (!targetPath.isNullOrBlank()) {
                return "path:$targetPath"
            }

            val musicId = params.firstOrNull { it.first == "id" }?.second
            if (!musicId.isNullOrBlank() && endpointPath.contains("/music/", ignoreCase = true)) {
                return "music_id:$musicId"
            }

            val filteredQuery = params
                .filterNot { (k, _) -> k.equals("tkn", ignoreCase = true) || k.equals("token", ignoreCase = true) }
                .sortedBy { it.first }
                .joinToString("&") { (k, v) -> "$k=$v" }

            val normalizedBase = if (endpointPath.startsWith("/api/", ignoreCase = true)) {
                endpointPath
            } else {
                raw.substringBefore('?')
            }
            return if (filteredQuery.isNotBlank()) {
                "url:$normalizedBase?$filteredQuery"
            } else {
                "url:$normalizedBase"
            }
        }

        return if (endpointPath.startsWith("/api/", ignoreCase = true)) {
            "url:$endpointPath"
        } else {
            "url:$raw"
        }
    }

    /**
     * Deterministic SHA-256 hex digest of [canonicalIdentifier], safe for filenames and cache keys.
     */
    fun hashIdentifier(artworkUrlOrPath: String): String {
        val canonical = canonicalIdentifier(artworkUrlOrPath)
        if (canonical.isEmpty()) return ""
        if (canonical.startsWith("hash:")) {
            return canonical.removePrefix("hash:")
        }
        return sha256Hex(canonical)
    }

    /**
     * Coil disk-cache identifier shared across all resolutions of the same cover artwork.
     */
    fun diskCacheKey(artworkUrlOrPath: String): String {
        val hash = hashIdentifier(artworkUrlOrPath)
        return if (hash.isEmpty()) "" else "$DISK_KEY_PREFIX$hash"
    }

    /**
     * Coil memory-cache identifier scoped optionally by target decode pixel bound [sizePx].
     */
    fun memoryCacheKey(artworkUrlOrPath: String, sizePx: Int? = null): String {
        val diskKey = diskCacheKey(artworkUrlOrPath)
        if (diskKey.isEmpty()) return ""
        return if (sizePx != null && sizePx > 0) "${diskKey}_$sizePx" else diskKey
    }

    /**
     * Local filename inside `filesDir/music/artwork/` storing the cached cover art bytes.
     */
    fun fileNameFor(artworkUrlOrPath: String): String {
        val hash = hashIdentifier(artworkUrlOrPath)
        return if (hash.isEmpty()) "" else "$hash.img"
    }

    /**
     * Builds a Coil [ImageRequest] that prefers the local file in `filesDir/music/artwork/`
     * when present and always keys both Coil memory & disk caches by the canonical identifier.
     */
    fun buildImageRequest(
        context: Context,
        artworkUrl: String,
        sizePx: Int? = null,
        allowHardware: Boolean = true,
        crossfade: Boolean = false
    ): ImageRequest {
        val cacheManager = MusicOfflineCacheManager.getInstance(context)
        val localFile = cacheManager.getCachedArtworkFile(artworkUrl)
        val diskKey = diskCacheKey(artworkUrl)
        val memKey = memoryCacheKey(artworkUrl, sizePx)

        val targetHeightPx = if (sizePx != null && sizePx > 0) {
            (sizePx / ARTWORK_CROP_ASPECT_RATIO).roundToInt().coerceAtLeast(1)
        } else null

        return ImageRequest.Builder(context)
            .data(localFile ?: artworkUrl)
            .apply {
                if (diskKey.isNotEmpty()) diskCacheKey(diskKey)
                if (memKey.isNotEmpty()) memoryCacheKey(memKey)
                if (sizePx != null && sizePx > 0 && targetHeightPx != null) {
                    size(sizePx, targetHeightPx)
                    scale(Scale.FILL)
                }
            }
            .allowHardware(allowHardware)
            .crossfade(crossfade)
            .build()
    }

    private fun parseQueryParams(rawQuery: String): List<Pair<String, String>> {
        if (rawQuery.isBlank()) return emptyList()
        return rawQuery.split('&')
            .mapNotNull { segment ->
                if (segment.isBlank()) return@mapNotNull null
                val eqIdx = segment.indexOf('=')
                val rawKey = if (eqIdx >= 0) segment.substring(0, eqIdx) else segment
                val rawVal = if (eqIdx >= 0) segment.substring(eqIdx + 1) else ""
                val decodedKey = decodeComponent(rawKey)
                val decodedVal = decodeComponent(rawVal)
                if (decodedKey.isBlank()) null else decodedKey to decodedVal
            }
    }

    private fun decodeComponent(value: String): String {
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }

    private fun sha256Hex(value: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(value.toByteArray(StandardCharsets.UTF_8))
            bytes.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            value.hashCode().toUInt().toString(16)
        }
    }
}
