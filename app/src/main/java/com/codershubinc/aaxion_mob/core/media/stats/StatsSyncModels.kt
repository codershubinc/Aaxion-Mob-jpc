package com.codershubinc.aaxion_mob.core.media.stats

import com.google.gson.annotations.SerializedName

data class StatsSyncEventDto(
    @SerializedName("eventId") val eventId: String,
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("songKey") val songKey: String,
    @SerializedName("trackId") val trackId: Long = 0L,
    @SerializedName("rawPath") val rawPath: String = "",
    @SerializedName("title") val title: String,
    @SerializedName("artists") val artists: List<String> = emptyList(),
    @SerializedName("album") val album: String = "",
    @SerializedName("sourceApp") val sourceApp: String = LocalPlaySession.DEFAULT_SOURCE_APP,
    @SerializedName("playedAtMs") val playedAtMs: Long,
    @SerializedName("dateLocal") val dateLocal: String,
    @SerializedName("tzOffsetMin") val tzOffsetMin: Int,
    @SerializedName("listenedMs") val listenedMs: Long,
    @SerializedName("durationMs") val durationMs: Long,
    @SerializedName("countedPlay") val countedPlay: Boolean,
    @SerializedName("playCountWeight") val playCountWeight: Int = 1,
    @SerializedName("completed") val completed: Boolean,
    @SerializedName("hasArtwork") val hasArtwork: Boolean = false,
    @SerializedName("updatedAtMs") val updatedAtMs: Long = 0L
)

data class MusicStatsSyncRequest(
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("deviceName") val deviceName: String,
    @SerializedName("platform") val platform: String = "android",
    @SerializedName("clientTimeMs") val clientTimeMs: Long = System.currentTimeMillis(),
    @SerializedName("events") val events: List<StatsSyncEventDto>
)

data class StatsTodaySummaryDto(
    @SerializedName("dateLocal") val dateLocal: String = "",
    @SerializedName("playCount") val playCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L
)

data class MusicStatsSyncResponse(
    @SerializedName("ackedIds") val ackedIds: List<String> = emptyList(),
    @SerializedName("missingArtworkSongIds") val missingArtworkSongIds: List<String> = emptyList(),
    @SerializedName("serverTimeMs") val serverTimeMs: Long = 0L,
    @SerializedName("todaySummary") val todaySummary: StatsTodaySummaryDto? = null
)

data class MusicStatsPullResponse(
    @SerializedName("events") val events: List<StatsSyncEventDto> = emptyList(),
    @SerializedName("hasMore") val hasMore: Boolean = false,
    @SerializedName("nextSinceMs") val nextSinceMs: Long = 0L,
    @SerializedName("nextAfterEventId") val nextAfterEventId: String = "",
    @SerializedName("serverTimeMs") val serverTimeMs: Long = 0L
)

data class ServerSongStatDto(
    @SerializedName("songKey") val songKey: String = "",
    @SerializedName("trackId") val trackId: Long = 0L,
    @SerializedName("title") val title: String = "",
    @SerializedName("artists") val artists: List<String> = emptyList(),
    @SerializedName("album") val album: String = "",
    @SerializedName("playCount") val playCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L,
    @SerializedName("lastPlayedMs") val lastPlayedMs: Long = 0L,
    @SerializedName("rawPath") val rawPath: String = "",
    @SerializedName("imagePath") val imagePath: String = ""
)

data class ServerArtistStatDto(
    @SerializedName("artist") val artist: String = "",
    @SerializedName("artistKey") val artistKey: String = "",
    @SerializedName("imageUrl") val imageUrl: String = "",
    @SerializedName("playCount") val playCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L,
    @SerializedName("trackCount") val trackCount: Int = 0
)

data class ServerDeviceStatDto(
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("platform") val platform: String = "",
    @SerializedName("sourceApp") val sourceApp: String = "",
    @SerializedName("playCount") val playCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L
)

data class ServerDailyStatDto(
    @SerializedName("dateLocal") val dateLocal: String = "",
    @SerializedName("playCount") val playCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L
)

data class MusicStatsSummaryResponse(
    @SerializedName("totalPlayCount") val totalPlayCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L,
    @SerializedName("uniqueSongsCount") val uniqueSongsCount: Int = 0,
    @SerializedName("uniqueArtistsCount") val uniqueArtistsCount: Int = 0,
    @SerializedName("deviceCount") val deviceCount: Int = 0,
    @SerializedName("activeDaysCount") val activeDaysCount: Int = 0,
    @SerializedName("currentStreakDays") val currentStreakDays: Int = 0,
    @SerializedName("longestStreakDays") val longestStreakDays: Int = 0,
    @SerializedName("trackedFromDate") val trackedFromDate: String = "",
    @SerializedName("today") val today: StatsTodaySummaryDto? = null,
    @SerializedName("perDevice") val perDevice: List<ServerDeviceStatDto> = emptyList(),
    @SerializedName("topSongs") val topSongs: List<ServerSongStatDto> = emptyList(),
    @SerializedName("topArtists") val topArtists: List<ServerArtistStatDto> = emptyList(),
    @SerializedName("recentDaily") val recentDaily: List<ServerDailyStatDto> = emptyList()
)

data class NowPlayingStateDto(
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("platform") val platform: String = "",
    @SerializedName("sessionId") val sessionId: String = "",
    @SerializedName("songKey") val songKey: String = "",
    @SerializedName("trackId") val trackId: Long = 0L,
    @SerializedName("title") val title: String = "",
    @SerializedName("artists") val artists: List<String> = emptyList(),
    @SerializedName("album") val album: String = "",
    @SerializedName("playbackStatus") val playbackStatus: String = "Stopped",
    @SerializedName("positionMs") val positionMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("listenedMs") val listenedMs: Long = 0L,
    @SerializedName("sourceApp") val sourceApp: String = "",
    @SerializedName("artworkHash") val artworkHash: String = "",
    @SerializedName("updatedAtMs") val updatedAtMs: Long = 0L
)

data class MusicStatsLiveResponse(
    @SerializedName("activeNowPlaying") val activeNowPlaying: NowPlayingStateDto? = null,
    @SerializedName("deviceStates") val deviceStates: List<NowPlayingStateDto> = emptyList(),
    @SerializedName("serverTimeMs") val serverTimeMs: Long = 0L
)

data class ImportReportDto(
    @SerializedName("format") val format: String = "",
    @SerializedName("dryRun") val dryRun: Boolean = false,
    @SerializedName("backupPath") val backupPath: String = "",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("tracksImported") val tracksImported: Int = 0,
    @SerializedName("playsImported") val playsImported: Int = 0,
    @SerializedName("playsSkippedDupes") val playsSkippedDupes: Int = 0,
    @SerializedName("dailyStatsImported") val dailyStatsImported: Int = 0,
    @SerializedName("artworksSaved") val artworksSaved: Int = 0,
    @SerializedName("linkedAaxionTracks") val linkedAaxionTracks: Int = 0,
    @SerializedName("warnings") val warnings: List<String> = emptyList()
)

data class PlaybackSyncItemDto(
    @SerializedName("rawPath") val rawPath: String,
    @SerializedName("mediaType") val mediaType: String = "video",
    @SerializedName("title") val title: String = "",
    @SerializedName("subtitle") val subtitle: String = "",
    @SerializedName("artworkHint") val artworkHint: String = "",
    @SerializedName("musicTrackId") val musicTrackId: Long = 0L,
    @SerializedName("positionMs") val positionMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("isWatched") val isWatched: Boolean = false,
    @SerializedName("audioDelayUs") val audioDelayUs: Long = 0L,
    @SerializedName("subtitleDelayUs") val subtitleDelayUs: Long = 0L,
    @SerializedName("fileSize") val fileSize: Long = 0L,
    @SerializedName("updatedAtMs") val updatedAtMs: Long = System.currentTimeMillis()
)

data class PlaybackPrefsDto(
    @SerializedName("preferredAudioLang") val preferredAudioLang: String = "",
    @SerializedName("preferredSubtitleLang") val preferredSubtitleLang: String = "",
    @SerializedName("subtitlesEnabled") val subtitlesEnabled: Boolean = false,
    @SerializedName("updatedAtMs") val updatedAtMs: Long = System.currentTimeMillis()
)

data class PlaybackSyncRequest(
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("items") val items: List<PlaybackSyncItemDto>,
    @SerializedName("prefs") val prefs: PlaybackPrefsDto? = null
)

data class PlaybackStateResponse(
    @SerializedName("items") val items: List<PlaybackSyncItemDto> = emptyList(),
    @SerializedName("prefs") val prefs: PlaybackPrefsDto? = null,
    @SerializedName("serverTimeMs") val serverTimeMs: Long = 0L
)

data class SyncedQueueTrackDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("title") val title: String = "",
    @SerializedName("artist") val artist: String = "",
    @SerializedName("album") val album: String = "",
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("imagePath") val imagePath: String = "",
    @SerializedName("rawPath") val rawPath: String = "",
    @SerializedName("size") val size: Long = 0L,
    @SerializedName("isLibraryTrack") val isLibraryTrack: Boolean = true
)

data class SyncedQueueMetaDto(
    @SerializedName("revision") val revision: Long = 0L,
    @SerializedName("queueLabel") val queueLabel: String = "Music Queue",
    @SerializedName("currentIndex") val currentIndex: Int = 0,
    @SerializedName("positionMs") val positionMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("isShuffled") val isShuffled: Boolean = false,
    @SerializedName("itemCount") val itemCount: Int = 0,
    @SerializedName("lastDeviceId") val lastDeviceId: String = "",
    @SerializedName("lastDeviceName") val lastDeviceName: String = "",
    @SerializedName("updatedAtMs") val updatedAtMs: Long = 0L
)

data class SyncedAudioQueueDto(
    @SerializedName("revision") val revision: Long = 0L,
    @SerializedName("queueLabel") val queueLabel: String = "Music Queue",
    @SerializedName("currentIndex") val currentIndex: Int = 0,
    @SerializedName("positionMs") val positionMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("isShuffled") val isShuffled: Boolean = false,
    @SerializedName("items") val items: List<SyncedQueueTrackDto> = emptyList(),
    @SerializedName("updatedAtMs") val updatedAtMs: Long = System.currentTimeMillis()
)

data class PlaybackQueueReplaceRequest(
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("queue") val queue: SyncedAudioQueueDto
)

data class PlaybackQueueResponse(
    @SerializedName("unchanged") val unchanged: Boolean = false,
    @SerializedName("meta") val meta: SyncedQueueMetaDto? = null,
    @SerializedName("queue") val queue: SyncedAudioQueueDto? = null
)
