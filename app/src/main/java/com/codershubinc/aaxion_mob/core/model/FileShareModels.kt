package com.codershubinc.aaxion_mob.core.model

import com.google.gson.annotations.SerializedName

data class TempShareResponse(
    @SerializedName("share_link") val shareLink: String = "",
    @SerializedName("share_url") val shareUrl: String = "",
    @SerializedName("token") val token: String = "",
    @SerializedName("share_mode") val shareMode: String = "file",
    @SerializedName("items") val items: List<String>? = null,
    @SerializedName("label") val label: String = "",
    @SerializedName("has_pin") val hasPin: Boolean = false,
    @SerializedName("pin") val pin: String? = null,
    @SerializedName("max_downloads") val maxDownloads: Int = 1,
    @SerializedName("ttl_minutes") val ttlMinutes: Int = 60
)

data class CreateShareRequest(
    @SerializedName("path") val path: String,
    @SerializedName("shareMode") val shareMode: String = "file",
    @SerializedName("items") val items: List<String> = emptyList(),
    @SerializedName("label") val label: String = "",
    @SerializedName("maxDownloads") val maxDownloads: Int = 0,
    @SerializedName("ttlMinutes") val ttlMinutes: Int = 60,
    @SerializedName("usePin") val usePin: Boolean = false
)

data class ShareTokenSummary(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("token") val token: String = "",
    @SerializedName("tokenPrefix") val tokenPrefix: String = "",
    @SerializedName("filePath") val filePath: String = "",
    @SerializedName("shareMode") val shareMode: String = "file",
    @SerializedName("items") val items: List<String> = emptyList(),
    @SerializedName("label") val label: String = "",
    @SerializedName("hasPin") val hasPin: Boolean = false,
    @SerializedName("maxDownloads") val maxDownloads: Int = 1,
    @SerializedName("downloadCount") val downloadCount: Int = 0,
    @SerializedName("expiry") val expiry: String = "",
    @SerializedName("createdAt") val createdAt: String = ""
)

data class ShareTokensListResponse(
    @SerializedName("shares") val shares: List<ShareTokenSummary> = emptyList(),
    @SerializedName("count") val count: Int = 0
)

data class AnonymousUploadCreateRequest(
    @SerializedName("targetDir") val targetDir: String,
    @SerializedName("label") val label: String = "",
    @SerializedName("maxUploads") val maxUploads: Int = 5,
    @SerializedName("expiryHours") val expiryHours: Int = 24,
    @SerializedName("maxFileSize") val maxFileSize: Long = 1024L * 1024L * 1024L,
    @SerializedName("usePin") val usePin: Boolean = true,
    @SerializedName("allowedTypes") val allowedTypes: List<String> = emptyList(),
    @SerializedName("requireNote") val requireNote: Boolean = false
)

data class AnonymousUploadCreateResponse(
    @SerializedName("token") val token: String = "",
    @SerializedName("upload_url") val uploadUrl: String = "",
    @SerializedName("uploadPath") val uploadPath: String = "",
    @SerializedName("target_dir") val targetDir: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("max_uploads") val maxUploads: Int = 1,
    @SerializedName("expiry_hours") val expiryHours: Int = 24,
    @SerializedName("expires_at_ms") val expiresAtMs: Long = 0L,
    @SerializedName("max_file_size") val maxFileSize: Long = 0L,
    @SerializedName("has_pin") val hasPin: Boolean = false,
    @SerializedName("pin") val pin: String? = null,
    @SerializedName("allowed_types") val allowedTypes: List<String> = emptyList(),
    @SerializedName("require_note") val requireNote: Boolean = false
)

data class AnonymousUploadEventDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("filename") val filename: String = "",
    @SerializedName("sizeBytes") val sizeBytes: Long = 0L,
    @SerializedName("uploaderName") val uploaderName: String = "",
    @SerializedName("createdAtMs") val createdAtMs: Long = 0L
)

data class AnonymousUploadTokenDto(
    @SerializedName("token") val token: String = "",
    @SerializedName("upload_url") val uploadUrl: String = "",
    @SerializedName("uploadPath") val uploadPath: String = "",
    @SerializedName("target_dir") val targetDir: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("max_uploads") val maxUploads: Int = 1,
    @SerializedName("upload_count") val uploadCount: Int = 0,
    @SerializedName("in_flight") val inFlight: Int = 0,
    @SerializedName("uploads_remaining") val uploadsRemaining: Int = 0,
    @SerializedName("max_file_size") val maxFileSize: Long = 0L,
    @SerializedName("has_pin") val hasPin: Boolean = false,
    @SerializedName("allowed_types") val allowedTypes: List<String> = emptyList(),
    @SerializedName("require_note") val requireNote: Boolean = false,
    @SerializedName("expires_at") val expiresAt: String = "",
    @SerializedName("expires_at_ms") val expiresAtMs: Long = 0L,
    @SerializedName("recent_uploads") val recentUploads: List<AnonymousUploadEventDto> = emptyList()
)

data class AnonymousUploadListResponse(
    @SerializedName("tokens") val tokens: List<AnonymousUploadTokenDto> = emptyList(),
    @SerializedName("count") val count: Int = 0
)

enum class ShareRouteMode {
    LOCAL,
    TUNNEL
}

enum class ShareLinkType {
    ONE_TIME_PUBLIC,
    DIRECT_AUTHENTICATED
}

data class ResolvedShareBaseUrls(
    val localBaseUrl: String?,
    val tunnelBaseUrl: String?
)
