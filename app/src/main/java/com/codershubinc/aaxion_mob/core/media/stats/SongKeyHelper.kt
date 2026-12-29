package com.codershubinc.aaxion_mob.core.media.stats

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

/**
 * Canonical song normalization and hashing helper shared across mobile, desktop,
 * and server aggregation so identical tracks merge reliably regardless of file path or client.
 */
object SongKeyHelper {

    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val ARTIST_SPLIT_REGEX = Regex(
        "\\s*(?:&|,|;|/|×|\\bfeat\\b\\.?|\\bft\\b\\.?|\\bvs\\b\\.?)\\s*",
        RegexOption.IGNORE_CASE
    )

    fun normalizeTitle(rawTitle: String): String {
        val cleaned = rawTitle.trim().lowercase(Locale.ROOT).replace(MULTI_SPACE_REGEX, " ")
        return cleaned
    }

    fun splitArtists(rawArtist: String): List<String> {
        if (rawArtist.isBlank()) return emptyList()
        val parts = rawArtist.split(ARTIST_SPLIT_REGEX)
        val seenLower = HashSet<String>()
        val result = mutableListOf<String>()
        for (part in parts) {
            val collapsed = part.trim().replace(MULTI_SPACE_REGEX, " ")
            if (collapsed.isBlank()) continue
            if (collapsed.equals("Unknown Artist", ignoreCase = true)) continue
            val lower = collapsed.lowercase(Locale.ROOT)
            if (seenLower.add(lower)) {
                result += collapsed
            }
        }
        return result
    }

    fun normalizeArtists(artists: List<String>): List<String> {
        val expanded = mutableListOf<String>()
        artists.forEach { entry ->
            expanded += splitArtists(entry)
        }
        val normalized = expanded
            .map { it.trim().lowercase(Locale.ROOT).replace(MULTI_SPACE_REGEX, " ") }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        return normalized
    }

    /**
     * Produces a deterministic 32-hex-char SHA-256 prefix matching the Aaxion server contract:
     * `sha256("${normalizeTitle(title)}|${sortedNormalizedArtists.joinToString(",")}").take(32)`.
     */
    fun buildSongKey(title: String, artists: List<String>): String {
        val normTitle = normalizeTitle(title)
        val normArtists = normalizeArtists(artists).joinToString(",")
        return sha256Prefix32("$normTitle|$normArtists")
    }

    fun buildSongKey(title: String, rawArtist: String): String =
        buildSongKey(title, splitArtists(rawArtist))

    /**
     * Deterministic 32-hex SHA-256 prefix matching the Go server's `CanonicalArtistID(name)`.
     */
    fun canonicalArtistKey(artistName: String): String {
        val norm = normalizeTitle(artistName)
        if (norm.isBlank() || norm == "unknown artist") return ""
        return sha256Prefix32(norm)
    }

    private fun sha256Prefix32(canonical: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(canonical.toByteArray(StandardCharsets.UTF_8))
            buildString(32) {
                for (i in 0 until 16) {
                    append("%02x".format(Locale.ROOT, bytes[i].toInt() and 0xFF))
                }
            }
        } catch (_: Exception) {
            canonical.hashCode().toUInt().toString(16).padStart(8, '0')
        }
    }
}
