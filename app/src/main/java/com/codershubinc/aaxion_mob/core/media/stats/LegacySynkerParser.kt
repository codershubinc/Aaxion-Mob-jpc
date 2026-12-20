package com.codershubinc.aaxion_mob.core.media.stats

import com.codershubinc.aaxion_mob.core.data.LegacyDailyWatermarkInput
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.zip.GZIPInputStream

data class ParsedLegacySynkerBackup(
    val formatLabel: String, // "klient" or "synkerd"
    val deviceId: String,
    val deviceName: String,
    val platform: String,
    val timestampedPlays: List<LocalPlaySession>,
    val residualSeeds: List<LocalPlaySession>,
    val dailyWatermarks: List<LegacyDailyWatermarkInput>,
    val artworkJpegsBySongKey: Map<String, ByteArray>,
    val totalDiscardedPlayDurations: Int
)

sealed class DetectedBackupPayload {
    data class AaxionV1(val envelope: StatsBackupEnvelope) : DetectedBackupPayload()
    data class LegacySynker(
        val parsed: ParsedLegacySynkerBackup,
        val rawJsonBytes: ByteArray
    ) : DetectedBackupPayload()
}

/**
 * Pure format-sniffing importer supporting Aaxion v1 `.json.gz`/`.json` backups,
 * legacy Android `synker/klient` JSON backups (`quazaar_data_backup_*.json`),
 * and legacy `synkerd` desktop daemon JSON snapshots (`music_history.json`).
 */
object LegacySynkerParser {

    fun decompressIfGzip(bytes: ByteArray): ByteArray {
        if (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) {
            return GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        }
        return bytes
    }

    fun parseAuto(rawBytes: ByteArray, zoneId: ZoneId = ZoneId.systemDefault()): DetectedBackupPayload? {
        val plainBytes = runCatching { decompressIfGzip(rawBytes) }.getOrNull() ?: return null
        val text = plainBytes.toString(StandardCharsets.UTF_8).trim()
        if (text.isEmpty() || !text.startsWith("{")) return null

        val root = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull() ?: return null

        // Format A: Aaxion v1 Backup (`musicSessions` present OR numeric `version` without legacy `tracks`)
        val versionElem = root.get("version")
        val hasNumericVersion = versionElem != null && versionElem.isJsonPrimitive && versionElem.asJsonPrimitive.isNumber
        if (root.has("musicSessions") || root.has("playbackProgress") || (hasNumericVersion && !root.has("tracks"))) {
            val env = StatsBackupCodec.decodeJson(text) ?: return null
            return DetectedBackupPayload.AaxionV1(env)
        }

        // Format B: Legacy `synker/klient` JSON (`tracks` is JSON Array `[...]`)
        val tracksElem = root.get("tracks")
        if (tracksElem != null && tracksElem.isJsonArray) {
            val parsed = parseKlientBackup(root, zoneId)
            return DetectedBackupPayload.LegacySynker(parsed = parsed, rawJsonBytes = plainBytes)
        }

        // Format C: Legacy `synkerd` daemon JSON (`tracks` is JSON Object `{song_id: ...}` or `recent_plays`)
        if ((tracksElem != null && tracksElem.isJsonObject) || root.has("recent_plays")) {
            val parsed = parseSynkerdBackup(root, zoneId)
            return DetectedBackupPayload.LegacySynker(parsed = parsed, rawJsonBytes = plainBytes)
        }

        return null
    }

    private fun parseKlientBackup(root: JsonObject, zoneId: ZoneId): ParsedLegacySynkerBackup {
        val deviceId = root.optStr("device_id").ifBlank { "synker_klient" }
        val deviceName = root.optStr("device_name").ifBlank { "Android Device" }
        val sourceApp = "com.quazaar.synker.klient"

        val tracksArr = root.getAsJsonArray("tracks") ?: JsonArray()
        val trackMetaByOldId = LinkedHashMap<String, KlientTrackEntry>()
        val artMap = LinkedHashMap<String, ByteArray>()

        for (el in tracksArr) {
            val obj = el.asObjOrNull() ?: continue
            val oldId = obj.optStr("song_id")
            val title = obj.optStr("title").ifBlank { continue }
            val artists = obj.optStringList("artists").let { list ->
                if (list.isEmpty()) SongKeyHelper.splitArtists(obj.optStr("artist")) else list
            }
            val album = obj.optStr("album")
            val playCount = obj.optLong("play_count").coerceAtLeast(0L).toInt()
            val totalSeconds = obj.optLong("total_seconds").coerceAtLeast(0L)
            val firstPlayed = parseFlexibleEpochMs(obj.get("first_played"))
            val lastPlayed = parseFlexibleEpochMs(obj.get("last_played"))
            val songKey = SongKeyHelper.buildSongKey(title, artists)

            val artworkBase64 = obj.optStr("artwork_data")
            if (artworkBase64.isNotBlank() && !artMap.containsKey(songKey)) {
                decodeBase64Image(artworkBase64)?.let { bytes -> artMap[songKey] = bytes }
            }

            val entry = KlientTrackEntry(
                oldSongId = oldId.ifBlank { songKey },
                songKey = songKey,
                title = title,
                artists = artists,
                album = album,
                playCount = playCount,
                totalSeconds = totalSeconds,
                firstPlayedMs = firstPlayed,
                lastPlayedMs = lastPlayed
            )
            trackMetaByOldId[entry.oldSongId] = entry
        }

        // Parse plays[] while DISCARDING bogus hardcoded duration_ms = 180000
        val playsArr = root.getAsJsonArray("plays") ?: JsonArray()
        val playCountPerOldSong = HashMap<String, Int>()
        val playsOut = ArrayList<LocalPlaySession>(playsArr.size())
        var discardedDurations = 0

        for (el in playsArr) {
            val obj = el.asObjOrNull() ?: continue
            val tsMs = parseFlexibleEpochMs(obj.get("timestamp"))
            if (tsMs <= 0L) continue
            if (obj.has("duration_ms")) discardedDurations++

            val oldIdRaw = obj.optStr("song_id")
            val linkedTrack = trackMetaByOldId[oldIdRaw]
            val title = obj.optStr("title").ifBlank { linkedTrack?.title.orEmpty() }
            if (title.isBlank()) continue
            val artists = obj.optStringList("artists").let { list ->
                if (list.isNotEmpty()) list else linkedTrack?.artists ?: emptyList()
            }
            val album = obj.optStr("album").ifBlank { linkedTrack?.album.orEmpty() }
            val songKey = linkedTrack?.songKey ?: SongKeyHelper.buildSongKey(title, artists)
            val effectiveOldId = oldIdRaw.ifBlank { songKey }

            playCountPerOldSong[effectiveOldId] = (playCountPerOldSong[effectiveOldId] ?: 0) + 1
            val dateLocal = ActivePlaySessionStopwatch.formatDateLocal(tsMs, zoneId)
            val tzMin = ActivePlaySessionStopwatch.tzOffsetMinutes(tsMs, zoneId)

            playsOut += LocalPlaySession(
                sessionId = "${MusicStatsDb.PREFIX_KLIENT_PLAY}$deviceId:$effectiveOldId:$tsMs",
                songKey = songKey,
                title = title,
                artists = artists,
                album = album,
                sourceApp = sourceApp,
                startedAtMs = tsMs,
                dateLocal = dateLocal,
                tzOffsetMin = tzMin,
                listenedMs = 0L, // Discards klient hardcoded 180000; true duration sits in residual seed
                durationMs = 0L,
                countedPlay = true,
                playCountWeight = 1,
                completed = true,
                dirty = true,
                updatedAtMs = tsMs
            )
        }

        // Compute lossless residual seeds carrying exact tracks[].total_seconds * 1000 + unexported play counts
        val seedsOut = ArrayList<LocalPlaySession>(trackMetaByOldId.size)
        val nowFallback = System.currentTimeMillis()
        trackMetaByOldId.values.forEach { tr ->
            val exportedPlaysForTrack = playCountPerOldSong[tr.oldSongId] ?: 0
            val residualPlays = (tr.playCount - exportedPlaysForTrack).coerceAtLeast(0)
            val totalListenMs = tr.totalSeconds * 1000L
            if (residualPlays > 0 || totalListenMs > 0L) {
                val anchorTs = tr.lastPlayedMs.takeIf { it > 0L }
                    ?: tr.firstPlayedMs.takeIf { it > 0L }
                    ?: nowFallback
                seedsOut += LocalPlaySession(
                    sessionId = "${MusicStatsDb.PREFIX_KLIENT_SEED}$deviceId:${tr.oldSongId}",
                    songKey = tr.songKey,
                    title = tr.title,
                    artists = tr.artists,
                    album = tr.album,
                    sourceApp = sourceApp,
                    startedAtMs = anchorTs,
                    dateLocal = ActivePlaySessionStopwatch.formatDateLocal(anchorTs, zoneId),
                    tzOffsetMin = ActivePlaySessionStopwatch.tzOffsetMinutes(anchorTs, zoneId),
                    listenedMs = totalListenMs,
                    durationMs = 0L,
                    countedPlay = residualPlays > 0,
                    playCountWeight = residualPlays,
                    completed = true,
                    dirty = true,
                    updatedAtMs = anchorTs
                )
            }
        }

        val dailyArr = root.getAsJsonArray("daily_stats") ?: JsonArray()
        val dailyOut = ArrayList<LegacyDailyWatermarkInput>(dailyArr.size())
        for (el in dailyArr) {
            val obj = el.asObjOrNull() ?: continue
            val dateStr = obj.optStr("date")
            if (dateStr.isBlank()) continue
            val dayPlays = obj.optLong("play_count").coerceAtLeast(0L)
            val dayMs = obj.optLong("total_seconds").coerceAtLeast(0L) * 1000L
            dailyOut += LegacyDailyWatermarkInput(
                watermarkKey = "klient|$deviceId|$dateStr",
                dateLocal = dateStr,
                importedPlays = dayPlays,
                importedMs = dayMs
            )
        }

        return ParsedLegacySynkerBackup(
            formatLabel = "klient",
            deviceId = deviceId,
            deviceName = deviceName,
            platform = "android",
            timestampedPlays = playsOut,
            residualSeeds = seedsOut,
            dailyWatermarks = dailyOut,
            artworkJpegsBySongKey = artMap,
            totalDiscardedPlayDurations = discardedDurations
        )
    }

    private fun parseSynkerdBackup(root: JsonObject, zoneId: ZoneId): ParsedLegacySynkerBackup {
        val defaultDeviceId = root.optStr("last_device")
            .ifBlank { root.optStr("device_id") }
            .ifBlank {
                root.getAsJsonArray("devices")?.firstOrNull()?.asObjOrNull()?.optStr("device_id").orEmpty()
            }
            .ifBlank { "synkerd_desktop" }
        val defaultDeviceName = root.getAsJsonArray("devices")
            ?.firstOrNull()?.asObjOrNull()?.optStr("device_name")
            ?.takeIf { it.isNotBlank() } ?: "Desktop (synkerd)"

        val tracksObj = root.getAsJsonObject("tracks") ?: JsonObject()
        val trackMetaByOldId = LinkedHashMap<String, KlientTrackEntry>()
        for ((mapKey, el) in tracksObj.entrySet()) {
            val obj = el.asObjOrNull() ?: continue
            val oldId = obj.optStr("song_id").ifBlank { mapKey }
            val title = obj.optStr("title").ifBlank { continue }
            val artists = obj.optStringList("artists").let { list ->
                if (list.isEmpty()) SongKeyHelper.splitArtists(obj.optStr("artist")) else list
            }
            val album = obj.optStr("album")
            val playCount = obj.optLong("play_count").coerceAtLeast(0L).toInt()
            val totalSeconds = obj.optLong("total_seconds").coerceAtLeast(0L)
            val firstPlayed = parseFlexibleEpochMs(obj.get("first_played"))
            val lastPlayed = parseFlexibleEpochMs(obj.get("last_played"))
            val songKey = SongKeyHelper.buildSongKey(title, artists)

            trackMetaByOldId[oldId] = KlientTrackEntry(
                oldSongId = oldId,
                songKey = songKey,
                title = title,
                artists = artists,
                album = album,
                playCount = playCount,
                totalSeconds = totalSeconds,
                firstPlayedMs = firstPlayed,
                lastPlayedMs = lastPlayed
            )
        }

        val recentArr = root.getAsJsonArray("recent_plays") ?: root.getAsJsonArray("plays") ?: JsonArray()
        val playCountPerOldSong = HashMap<String, Int>()
        val playsOut = ArrayList<LocalPlaySession>(recentArr.size())
        var discardedDurations = 0

        for (el in recentArr) {
            val obj = el.asObjOrNull() ?: continue
            val tsMs = parseFlexibleEpochMs(obj.get("unix_timestamp") ?: obj.get("timestamp"))
            if (tsMs <= 0L) continue
            if (obj.has("duration_ms")) discardedDurations++

            val oldIdRaw = obj.optStr("song_id")
            val linkedTrack = trackMetaByOldId[oldIdRaw]
            val title = obj.optStr("title").ifBlank { linkedTrack?.title.orEmpty() }
            if (title.isBlank()) continue
            val artists = obj.optStringList("artists").let { list ->
                if (list.isNotEmpty()) list else linkedTrack?.artists ?: emptyList()
            }
            val album = obj.optStr("album").ifBlank { linkedTrack?.album.orEmpty() }
            val songKey = linkedTrack?.songKey ?: SongKeyHelper.buildSongKey(title, artists)
            val effectiveOldId = oldIdRaw.ifBlank { songKey }
            val playDevice = obj.optStr("device_id").ifBlank { defaultDeviceId }
            val explicitEventId = obj.optStr("event_id").ifBlank {
                "${MusicStatsDb.PREFIX_SYNKERD_PLAY}$playDevice:$effectiveOldId:$tsMs"
            }

            playCountPerOldSong[effectiveOldId] = (playCountPerOldSong[effectiveOldId] ?: 0) + 1
            playsOut += LocalPlaySession(
                sessionId = explicitEventId,
                songKey = songKey,
                title = title,
                artists = artists,
                album = album,
                sourceApp = "synkerd",
                startedAtMs = tsMs,
                dateLocal = ActivePlaySessionStopwatch.formatDateLocal(tsMs, zoneId),
                tzOffsetMin = ActivePlaySessionStopwatch.tzOffsetMinutes(tsMs, zoneId),
                listenedMs = 0L,
                durationMs = 0L,
                countedPlay = true,
                playCountWeight = 1,
                completed = true,
                dirty = true,
                updatedAtMs = tsMs
            )
        }

        val seedsOut = ArrayList<LocalPlaySession>(trackMetaByOldId.size)
        val nowFallback = System.currentTimeMillis()
        trackMetaByOldId.values.forEach { tr ->
            val exportedPlaysForTrack = playCountPerOldSong[tr.oldSongId] ?: 0
            val residualPlays = (tr.playCount - exportedPlaysForTrack).coerceAtLeast(0)
            val totalListenMs = tr.totalSeconds * 1000L
            if (residualPlays > 0 || totalListenMs > 0L) {
                val anchorTs = tr.lastPlayedMs.takeIf { it > 0L }
                    ?: tr.firstPlayedMs.takeIf { it > 0L }
                    ?: nowFallback
                seedsOut += LocalPlaySession(
                    sessionId = "${MusicStatsDb.PREFIX_SYNKERD_SEED}$defaultDeviceId:${tr.oldSongId}",
                    songKey = tr.songKey,
                    title = tr.title,
                    artists = tr.artists,
                    album = tr.album,
                    sourceApp = "synkerd",
                    startedAtMs = anchorTs,
                    dateLocal = ActivePlaySessionStopwatch.formatDateLocal(anchorTs, zoneId),
                    tzOffsetMin = ActivePlaySessionStopwatch.tzOffsetMinutes(anchorTs, zoneId),
                    listenedMs = totalListenMs,
                    durationMs = 0L,
                    countedPlay = residualPlays > 0,
                    playCountWeight = residualPlays,
                    completed = true,
                    dirty = true,
                    updatedAtMs = anchorTs
                )
            }
        }

        val dailyArr = root.getAsJsonArray("daily_stats") ?: JsonArray()
        val dailyOut = ArrayList<LegacyDailyWatermarkInput>(dailyArr.size())
        for (el in dailyArr) {
            val obj = el.asObjOrNull() ?: continue
            val dateStr = obj.optStr("date")
            if (dateStr.isBlank()) continue
            dailyOut += LegacyDailyWatermarkInput(
                watermarkKey = "synkerd|$defaultDeviceId|$dateStr",
                dateLocal = dateStr,
                importedPlays = obj.optLong("play_count").coerceAtLeast(0L),
                importedMs = obj.optLong("total_seconds").coerceAtLeast(0L) * 1000L
            )
        }

        return ParsedLegacySynkerBackup(
            formatLabel = "synkerd",
            deviceId = defaultDeviceId,
            deviceName = defaultDeviceName,
            platform = "desktop",
            timestampedPlays = playsOut,
            residualSeeds = seedsOut,
            dailyWatermarks = dailyOut,
            artworkJpegsBySongKey = emptyMap(),
            totalDiscardedPlayDurations = discardedDurations
        )
    }

    /**
     * Parses numeric epoch timestamps (auto-normalizing seconds vs milliseconds)
     * as well as RFC3339 (`2026-12-15T10:20:30Z` / offset) and SQLite `yyyy-MM-dd HH:mm:ss` strings.
     */
    fun parseFlexibleEpochMs(el: JsonElement?): Long {
        if (el == null || el.isJsonNull || !el.isJsonPrimitive) return 0L
        val prim = el.asJsonPrimitive
        if (prim.isNumber) {
            val num = prim.asLong
            if (num <= 0L) return 0L
            return if (num < 10_000_000_000L) num * 1000L else num
        }
        val raw = prim.asString.trim()
        if (raw.isEmpty()) return 0L
        raw.toLongOrNull()?.let { n ->
            if (n <= 0L) return 0L
            return if (n < 10_000_000_000L) n * 1000L else n
        }
        runCatching { return OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        runCatching { return Instant.parse(raw).toEpochMilli() }
        runCatching {
            val ldt = LocalDateTime.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            return ldt.toInstant(ZoneOffset.UTC).toEpochMilli()
        }
        return 0L
    }

    fun decodeBase64Image(raw: String): ByteArray? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val payload = trimmed.substringAfter("base64,", missingDelimiterValue = trimmed)
            .replace("\n", "")
            .replace("\r", "")
        return runCatching {
            Base64.getDecoder().decode(payload).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private data class KlientTrackEntry(
        val oldSongId: String,
        val songKey: String,
        val title: String,
        val artists: List<String>,
        val album: String,
        val playCount: Int,
        val totalSeconds: Long,
        val firstPlayedMs: Long,
        val lastPlayedMs: Long
    )

    private fun JsonElement.asObjOrNull(): JsonObject? = if (isJsonObject) asJsonObject else null
    private fun JsonObject.optStr(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()

    private fun JsonObject.optLong(key: String): Long =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { p ->
            runCatching { if (p.asJsonPrimitive.isNumber) p.asLong else p.asString.toLong() }.getOrNull()
        } ?: 0L

    private fun JsonObject.optStringList(key: String): List<String> {
        val arr = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            el.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
        }
    }
}
