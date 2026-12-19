package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.LoginResponse
import com.codershubinc.aaxion_mob.core.model.RootPathResponse
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.model.SystemInfoResponse
import com.codershubinc.aaxion_mob.core.model.TokenGenerateResponse
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    @GET(ApiEndpoints.PING)
    suspend fun ping(): Response<com.codershubinc.aaxion_mob.core.model.PingResponse>

    @GET(ApiEndpoints.SYSTEM.INFO)
    suspend fun getSystemInfo(): Response<SystemInfoResponse>

    @POST(ApiEndpoints.AUTH.LOGIN)
    suspend fun login(@Body body: Map<String, String>): Response<LoginResponse>

    @POST(ApiEndpoints.AUTH.TOKEN_GENERATE)
    suspend fun generateAccessToken(
        @Header("Authorization") masterBearerToken: String
    ): Response<TokenGenerateResponse>

    @POST(ApiEndpoints.AUTH.LOGOUT)
    suspend fun logout(
        @Header("Authorization") bearerToken: String
    ): Response<Void>

    @GET(ApiEndpoints.FILES.VIEW)
    suspend fun listFiles(
        @Query("dir") path: String,
        @Header("Authorization") token: String
    ): Response<List<FileItem>>

    @POST(ApiEndpoints.FILES.CREATE_DIR)
    suspend fun createDirectory(
        @Query("path") path: String,
        @Header("Authorization") token: String
    ): Response<okhttp3.ResponseBody>

    @Multipart
    @POST(ApiEndpoints.FILES.UPLOAD)
    suspend fun uploadFile(
        @Query("dir") dir: String,
        @Header("Authorization") token: String,
        @Part file: okhttp3.MultipartBody.Part
    ): Response<okhttp3.ResponseBody>

    @GET(ApiEndpoints.SYSTEM.GET_ROOT_PATH)
    suspend fun getRootPath(
        @Header("Authorization") token: String
    ): Response<RootPathResponse>

    @GET(ApiEndpoints.SYSTEM.STORAGE)
    suspend fun getStorageInfo(
        @Header("Authorization") token: String
    ): Response<StorageInfoResponse>

    // ==========================================
    // Music Endpoints
    // ==========================================
    @GET(ApiEndpoints.MUSIC.LIST)
    suspend fun getMusicTracks(
        @Header("Authorization") token: String
    ): Response<List<com.codershubinc.aaxion_mob.core.model.MusicTrack>>

    @GET(ApiEndpoints.MUSIC.GET)
    suspend fun getMusicTrackById(
        @Query("id") id: Long,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.model.MusicTrack>

    @GET(ApiEndpoints.MUSIC.SEARCH)
    suspend fun searchMusicTracks(
        @Query("title") title: String,
        @Header("Authorization") token: String
    ): Response<List<com.codershubinc.aaxion_mob.core.model.MusicTrack>>

    @POST(ApiEndpoints.MUSIC.ADD)
    suspend fun addMusicTrack(
        @Query("uri") uri: String,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.model.AddTrackResponse>

    @PUT(ApiEndpoints.MUSIC.UPDATE)
    suspend fun updateMusicTrack(
        @Body track: com.codershubinc.aaxion_mob.core.model.UpdateTrackRequest,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.model.MusicTrack>

    @POST(ApiEndpoints.MUSIC.SUBS)
    suspend fun fetchMusicSubtitles(
        @Query("id") id: String? = null,
        @Query("trackId") trackId: Long? = null,
        @Query("videoId") videoId: String? = null,
        @Query("uri") uri: String? = null,
        @Query("lang") lang: String? = null,
        @Query("format") format: String = "vtt",
        @Query("auto") auto: Boolean = false,
        @Query("force") force: Boolean = false,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.model.MusicSubsResponse>

    @GET(ApiEndpoints.MUSIC.SUBS_STREAM)
    suspend fun streamMusicSubtitlesById(
        @Query("id") id: Long,
        @Header("Authorization") token: String
    ): Response<okhttp3.ResponseBody>

    @GET(ApiEndpoints.MUSIC.SUBS_STREAM)
    suspend fun streamMusicSubtitlesByVideoId(
        @Query("videoId") videoId: String,
        @Header("Authorization") token: String
    ): Response<okhttp3.ResponseBody>

    @GET
    suspend fun streamMusicSubtitlesUrl(
        @retrofit2.http.Url url: String,
        @Header("Authorization") token: String
    ): Response<okhttp3.ResponseBody>

    // ==========================================
    // Music Stats & Telemetry Sync Endpoints
    // ==========================================
    @POST(ApiEndpoints.MUSIC_STATS.SYNC)
    suspend fun syncMusicStats(
        @Body body: com.codershubinc.aaxion_mob.core.media.stats.MusicStatsSyncRequest,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.media.stats.MusicStatsSyncResponse>

    @GET(ApiEndpoints.MUSIC_STATS.PULL)
    suspend fun pullMusicStats(
        @Query("sinceMs") sinceMs: Long,
        @Query("limit") limit: Int = 500,
        @Query("scope") scope: String = "user",
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.media.stats.MusicStatsPullResponse>

    @GET(ApiEndpoints.MUSIC_STATS.SUMMARY)
    suspend fun getMusicStatsSummary(
        @Query("date") date: String? = null,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.media.stats.MusicStatsSummaryResponse>

    @POST
    suspend fun uploadMusicStatsArtwork(
        @Url url: String,
        @Body body: okhttp3.RequestBody,
        @Header("Authorization") token: String
    ): Response<okhttp3.ResponseBody>

    // ==========================================
    // Cross-Device Playback & Resume Restore
    // ==========================================
    @POST(ApiEndpoints.PLAYBACK.SYNC)
    suspend fun syncPlaybackState(
        @Body body: com.codershubinc.aaxion_mob.core.media.stats.PlaybackSyncRequest,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.media.stats.PlaybackStateResponse>

    @GET(ApiEndpoints.PLAYBACK.STATE)
    suspend fun getPlaybackState(
        @Query("sinceMs") sinceMs: Long = 0L,
        @Query("limit") limit: Int = 50,
        @Header("Authorization") token: String
    ): Response<com.codershubinc.aaxion_mob.core.media.stats.PlaybackStateResponse>

    @DELETE(ApiEndpoints.PLAYBACK.DELETE_STATE)
    suspend fun deletePlaybackState(
        @Query("rawPath") rawPath: String,
        @Header("Authorization") token: String
    ): Response<Void>
}
