package com.codershubinc.aaxion_mob.core.model

import com.google.gson.annotations.SerializedName

/**
 * Represents a music track stored in the Aaxion database.
 */
data class MusicTrack(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("artist") val artist: String,
    @SerializedName("album") val album: String,
    @SerializedName("duration") val duration: Double,
    @SerializedName("releaseYear") val releaseYear: Int,
    @SerializedName("filePath") val filePath: String,
    @SerializedName("ytUri") val ytUri: String,
    @SerializedName("imagePath") val imagePath: String,
    @SerializedName("subsPath") val subsPath: String = "",
    @SerializedName("size") val size: Long,
    @SerializedName("createdAt") val createdAt: String
) {
    /**
     * Converts a server-indexed MusicTrack into a FileItem
     * for seamless compatibility with MediaPlayerManager and queue controls.
     */
    fun toFileItem(): FileItem {
        val ext = filePath.substringAfterLast('.', "mp3")
        val cleanName = if (title.isNotBlank()) {
            if (artist.isNotBlank()) "$artist - $title.$ext" else "$title.$ext"
        } else {
            filePath.substringAfterLast('/').ifEmpty { "track_$id.$ext" }
        }
        return FileItem(
            name = cleanName,
            isDir = false,
            size = size,
            path = filePath,
            rawPath = filePath
        )
    }

    val displayTitle: String
        get() = title.ifBlank { filePath.substringAfterLast('/').substringBeforeLast('.') }

    val cleanTitle: String
        get() = cleanMusicTitle(displayTitle)

    val displayArtist: String
        get() = artist.ifBlank { "Unknown Artist" }

    val codecLabel: String
        get() = filePath.substringAfterLast('.', "mp3").trim().uppercase().ifBlank { "AUDIO" }

    val isLosslessFlac: Boolean
        get() = codecLabel == "FLAC"

    val formattedDuration: String
        get() = formatMusicDuration(duration)
}

private val BRACKETED_TAG_REGEX = Regex("\\s*[\\[(][^\\])]*(?:official|video|audio|lyric|lyrics|hd|4k|hq|visualizer|mv|remaster|live|feat|ft\\.)[^\\])]*[\\])]", RegexOption.IGNORE_CASE)
private val YOUTUBE_ID_REGEX = Regex("\\s*[\\[(][A-Za-z0-9_-]{8,13}[\\])]")
private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

/**
 * Strips noisy download suffixes such as `[dQw4w9WgXcQ]`, `(Official Video)`,
 * or `(Lyrics)` from music titles while keeping core song text intact.
 */
fun cleanMusicTitle(rawTitle: String): String {
    val trimmed = rawTitle.trim()
    if (trimmed.isEmpty()) return ""
    var cleaned = trimmed
        .replace(YOUTUBE_ID_REGEX, "")
        .replace(BRACKETED_TAG_REGEX, "")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
        .trimEnd('-', '_', '|')
        .trim()
    if (cleaned.isBlank()) cleaned = trimmed
    return cleaned
}

/**
 * Formats a track duration in seconds into `MM:SS` or `H:MM:SS`.
 */
fun formatMusicDuration(durationSeconds: Double): String {
    val totalSeconds = durationSeconds.toLong().coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Editorial title components rendered by the Immersive Audio screen.
 */
data class ParsedEditorialTitle(
    val headline: String,
    val subtitle: String,
    val secondaryLine: String
)

private val DESCRIPTIVE_PARENS_REGEX = Regex("\\s*[\\[(]([^\\])]+)[\\])]")
private val EDITORIAL_SPLIT_SEPARATORS = listOf(" — ", " – ", " - ")
private val EDITORIAL_NOISE_TAG_REGEX = Regex(
    "^(?:(?=.*[0-9_-])[A-Za-z0-9_-]{8,13}|.*(?:official|video|audio|lyric|lyrics|hd|4k|hq|visualizer|mv)\\b.*)$",
    RegexOption.IGNORE_CASE
)

/**
 * Parses a raw music track title, artist, and album into an editorial headline,
 * `" • "`-joined tag/artist subtitle, and muted secondary metadata line.
 */
fun parseEditorialMusicTitle(
    rawTitle: String,
    artist: String? = null,
    album: String? = null,
    fallbackSecondary: String = "Aaxion Library"
): ParsedEditorialTitle {
    var working = rawTitle.trim()
    val preservedTags = mutableListOf<String>()

    working = DESCRIPTIVE_PARENS_REGEX.replace(working) { match ->
        val inner = match.groupValues[1].trim()
        if (inner.isNotBlank() && !EDITORIAL_NOISE_TAG_REGEX.matches(inner)) {
            preservedTags += inner
        }
        ""
    }.replace(MULTI_SPACE_REGEX, " ").trim()

    var resolvedArtist = artist?.trim().orEmpty()
    if (resolvedArtist.isBlank() || resolvedArtist.equals("Unknown Artist", ignoreCase = true)) {
        for (sep in EDITORIAL_SPLIT_SEPARATORS) {
            val splitIdx = working.indexOf(sep)
            if (splitIdx > 0) {
                val left = working.substring(0, splitIdx).trim()
                val right = working.substring(splitIdx + sep.length).trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    resolvedArtist = left
                    working = right
                }
                break
            }
        }
    }

    val cleanHeadline = cleanMusicTitle(working).ifBlank {
        cleanMusicTitle(rawTitle).ifBlank { "Untitled Track" }
    }

    val subtitleParts = buildList {
        if (resolvedArtist.isNotBlank()) add(resolvedArtist)
        preservedTags.distinctBy { it.lowercase() }.forEach { add(it) }
    }

    val cleanAlbum = album?.trim().orEmpty()
    val secondary = if (cleanAlbum.isNotBlank() && !cleanAlbum.equals(cleanHeadline, ignoreCase = true)) {
        cleanAlbum
    } else {
        fallbackSecondary
    }

    return ParsedEditorialTitle(
        headline = cleanHeadline,
        subtitle = subtitleParts.joinToString(" • ").ifBlank { "Aaxion Audio" },
        secondaryLine = secondary
    )
}

/**
 * Builds a compact monospace technical spec rail string (e.g. `FLAC 24-BIT / 48KHZ • STEREO`).
 */
fun formatAudioSpecLabel(
    codec: String,
    sampleRateHz: Int = 0,
    channelCount: Int = 2,
    bitrateKbps: Int = 0
): String {
    val upperCodec = codec.trim().uppercase().ifBlank { "AUDIO" }
    val channelLabel = when (channelCount) {
        1 -> "MONO"
        6 -> "5.1"
        8 -> "7.1"
        else -> "STEREO"
    }
    val rateLabel = when {
        sampleRateHz >= 1000 -> {
            val khz = sampleRateHz / 1000.0
            if (khz % 1.0 == 0.0) "${khz.toInt()}KHZ"
            else String.format(java.util.Locale.US, "%.1fKHZ", khz)
        }
        upperCodec == "FLAC" || upperCodec == "WAV" || upperCodec == "ALAC" -> "48KHZ"
        else -> "44.1KHZ"
    }
    val detail = when {
        upperCodec == "FLAC" -> "24-BIT / $rateLabel"
        bitrateKbps > 0 -> "$bitrateKbps KBPS / $rateLabel"
        else -> rateLabel
    }
    return "$upperCodec $detail • $channelLabel"
}

/**
 * Generates a deterministic normalized symmetric waveform amplitude profile for scrubber rendering.
 */
fun buildSymmetricWaveformProfile(seedKey: String, barCount: Int = 52): List<Float> {
    if (barCount <= 0) return emptyList()
    var state = seedKey.hashCode().toLong() and 0xFFFFFFFFL
    if (state == 0L) state = 0x5DEECE66DL
    return List(barCount) { idx ->
        state = (state * 1103515245L + 12345L) and 0x7FFFFFFFL
        val randomUnit = (state % 1000L) / 1000f
        val normPos = idx.toFloat() / (barCount - 1).coerceAtLeast(1)
        val envelope = 0.45f + 0.55f * kotlin.math.sin(normPos * kotlin.math.PI).toFloat()
        (0.20f + (0.28f + 0.52f * randomUnit) * envelope).coerceIn(0.18f, 1.0f)
    }
}

/**
 * Response payload returned when downloading/adding tracks from a URI.
 */
data class AddTrackResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("total") val total: Int,
    @SerializedName("downloaded") val downloaded: Int,
    @SerializedName("failed") val failed: Int,
    @SerializedName("tracks") val tracks: List<MusicTrack> = emptyList(),
    @SerializedName("errors") val errors: List<String>? = null
)

/**
 * Request payload for updating track metadata.
 */
data class UpdateTrackRequest(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String,
    @SerializedName("artist") val artist: String,
    @SerializedName("album") val album: String,
    @SerializedName("releaseYear") val releaseYear: Int
)

/**
 * Response payload returned by `POST /api/v1/music/subs` and `GET /api/v1/music/subs`.
 */
data class MusicSubsResponse(
    @SerializedName("trackId") val trackId: Long? = null,
    @SerializedName("videoId") val videoId: String? = null,
    @SerializedName("language") val language: String = "",
    @SerializedName("format") val format: String = "vtt",
    @SerializedName("subsPath") val subsPath: String = "",
    @SerializedName("streamUrl") val streamUrl: String = "",
    @SerializedName("downloadUrl") val downloadUrl: String = "",
    @SerializedName("cached") val cached: Boolean = false
)
