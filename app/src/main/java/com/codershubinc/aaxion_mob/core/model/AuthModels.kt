package com.codershubinc.aaxion_mob.core.model

import com.google.gson.annotations.SerializedName

data class DeviceInfo(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null
)

data class UserProfileDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("username") val username: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("bio") val bio: String = "",
    @SerializedName("role") val role: String = "user",
    @SerializedName("status") val status: String = "active",
    @SerializedName("isActive") val isActive: Boolean = true,
    @SerializedName("scopes") val scopes: List<String> = emptyList(),
    @SerializedName("avatarUrl") val avatarUrl: String = "",
    @SerializedName("artworkUrl") val artworkUrl: String = "",
    @SerializedName("accentTheme") val accentTheme: String = "",
    @SerializedName("rootPath") val rootPath: String = "",
    @SerializedName("allowedPaths") val allowedPaths: List<String> = emptyList(),
    @SerializedName("maxDevices") val maxDevices: Int = 10,
    @SerializedName("storageQuotaBytes") val storageQuotaBytes: Long = 0L,
    @SerializedName("lastLoginAtMs") val lastLoginAtMs: Long = 0L,
    @SerializedName("createdAt") val createdAt: String = "",
    @SerializedName("updatedAtMs") val updatedAtMs: Long = 0L
)

data class UpdateMeRequest(
    @SerializedName("displayName") val displayName: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("accentTheme") val accentTheme: String? = null,
    @SerializedName("currentPassword") val currentPassword: String? = null,
    @SerializedName("newPassword") val newPassword: String? = null
)

data class UpdateMeResponse(
    @SerializedName("user") val user: UserProfileDto? = null,
    @SerializedName("effectiveScopes") val effectiveScopes: List<String> = emptyList()
)

data class UserMediaUploadResponse(
    @SerializedName("status") val status: String = "",
    @SerializedName("kind") val kind: String = "",
    @SerializedName("url") val url: String = ""
)

data class LoginResponse(
    @SerializedName("session_id") val sessionId: String? = null,
    @SerializedName("token") val masterToken: String? = null,
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("user") val user: UserProfileDto? = null,
    @SerializedName("device_info") val deviceInfo: DeviceInfo? = null
)

data class TokenGenerateResponse(
    @SerializedName("token") val token: String? = null
)

data class UserSessionDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("userId") val userId: Long = 0L,
    @SerializedName("username") val username: String = "",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("platform") val platform: String = "",
    @SerializedName("clientType") val clientType: String = "",
    @SerializedName("appVersion") val appVersion: String = "",
    @SerializedName("ipAddress") val ipAddress: String = "",
    @SerializedName("isActive") val isActive: Boolean = false,
    @SerializedName("isCurrent") val isCurrent: Boolean = false,
    @SerializedName("revokedReason") val revokedReason: String = "",
    @SerializedName("lastSeenMs") val lastSeenMs: Long = 0L,
    @SerializedName("createdAtMs") val createdAtMs: Long = 0L
)

data class UserDeviceDto(
    @SerializedName("userId") val userId: Long = 0L,
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("deviceModel") val deviceModel: String = "",
    @SerializedName("platform") val platform: String = "",
    @SerializedName("appVersion") val appVersion: String = "",
    @SerializedName("clientType") val clientType: String = "",
    @SerializedName("lastIp") val lastIp: String = "",
    @SerializedName("isTrusted") val isTrusted: Boolean = true,
    @SerializedName("isRevoked") val isRevoked: Boolean = false,
    @SerializedName("activeSessions") val activeSessions: Int = 0,
    @SerializedName("registeredAtMs") val registeredAtMs: Long = 0L,
    @SerializedName("lastSeenMs") val lastSeenMs: Long = 0L
)

data class UserDevicesListResponse(
    @SerializedName("devices") val devices: List<UserDeviceDto> = emptyList(),
    @SerializedName("count") val count: Int = 0
)

data class RenameDeviceRequest(
    @SerializedName("deviceName") val deviceName: String
)

data class DeviceMutationResponse(
    @SerializedName("device") val device: UserDeviceDto? = null
)

data class AuthMeResponse(
    @SerializedName("user") val user: UserProfileDto? = null,
    @SerializedName("tokenScope") val tokenScope: String = "",
    @SerializedName("effectiveScopes") val effectiveScopes: List<String> = emptyList(),
    @SerializedName("session") val session: UserSessionDto? = null,
    @SerializedName("unreadNotificationCount") val unreadNotificationCount: Int = 0
)

data class SessionsListResponse(
    @SerializedName("sessions") val sessions: List<UserSessionDto> = emptyList(),
    @SerializedName("count") val count: Int = 0
)

data class ScopeInfoDto(
    @SerializedName("scope") val scope: String = "",
    @SerializedName("category") val category: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("adminOnly") val adminOnly: Boolean = false
)

data class PermissionsCatalogResponse(
    @SerializedName("scopes") val scopes: List<ScopeInfoDto> = emptyList()
)

data class PermissionRequestBody(
    @SerializedName("scopes") val scopes: List<String>,
    @SerializedName("reason") val reason: String = ""
)

data class PermissionRequestDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("userId") val userId: Long = 0L,
    @SerializedName("username") val username: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("requestType") val requestType: String = "",
    @SerializedName("requestedScopes") val requestedScopes: List<String> = emptyList(),
    @SerializedName("approvedScopes") val approvedScopes: List<String> = emptyList(),
    @SerializedName("reason") val reason: String = "",
    @SerializedName("status") val status: String = "pending",
    @SerializedName("reviewNote") val reviewNote: String = "",
    @SerializedName("createdAtMs") val createdAtMs: Long = 0L,
    @SerializedName("reviewedAtMs") val reviewedAtMs: Long = 0L
)

data class PermissionRequestsListResponse(
    @SerializedName("requests") val requests: List<PermissionRequestDto> = emptyList(),
    @SerializedName("count") val count: Int = 0
)

data class NotificationDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("type") val type: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("message") val message: String = "",
    @SerializedName("isRead") val isRead: Boolean = false,
    @SerializedName("createdAtMs") val createdAtMs: Long = 0L
)

data class NotificationsResponse(
    @SerializedName("notifications") val notifications: List<NotificationDto> = emptyList(),
    @SerializedName("unreadCount") val unreadCount: Int = 0
)

data class AdminUserSummaryDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("username") val username: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("bio") val bio: String = "",
    @SerializedName("role") val role: String = "user",
    @SerializedName("status") val status: String = "active",
    @SerializedName("isActive") val isActive: Boolean = true,
    @SerializedName("scopes") val scopes: List<String> = emptyList(),
    @SerializedName("avatarUrl") val avatarUrl: String = "",
    @SerializedName("artworkUrl") val artworkUrl: String = "",
    @SerializedName("rootPath") val rootPath: String = "",
    @SerializedName("allowedPaths") val allowedPaths: List<String> = emptyList(),
    @SerializedName("maxDevices") val maxDevices: Int = 10,
    @SerializedName("storageQuotaBytes") val storageQuotaBytes: Long = 0L,
    @SerializedName("lastLoginAtMs") val lastLoginAtMs: Long = 0L,
    @SerializedName("deviceCount") val deviceCount: Int = 0,
    @SerializedName("activeSessions") val activeSessions: Int = 0,
    @SerializedName("playCount") val playCount: Long = 0L,
    @SerializedName("totalListenMs") val totalListenMs: Long = 0L,
    @SerializedName("pendingRequestCount") val pendingRequestCount: Int = 0
)

data class AdminUsersListResponse(
    @SerializedName("users") val users: List<AdminUserSummaryDto> = emptyList(),
    @SerializedName("count") val count: Int = 0
)

data class AdminCreateUserRequest(
    @SerializedName("username") val username: String,
    @SerializedName("password") val password: String,
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("bio") val bio: String = "",
    @SerializedName("role") val role: String = "user",
    @SerializedName("status") val status: String = "active",
    @SerializedName("scopes") val scopes: List<String> = emptyList(),
    @SerializedName("rootPath") val rootPath: String = "",
    @SerializedName("allowedPaths") val allowedPaths: List<String> = emptyList(),
    @SerializedName("maxDevices") val maxDevices: Int = 10
)

data class AdminUpdateUserRequest(
    @SerializedName("displayName") val displayName: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("role") val role: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("isActive") val isActive: Boolean? = null,
    @SerializedName("scopes") val scopes: List<String>? = null,
    @SerializedName("rootPath") val rootPath: String? = null,
    @SerializedName("allowedPaths") val allowedPaths: List<String>? = null,
    @SerializedName("maxDevices") val maxDevices: Int? = null,
    @SerializedName("newPassword") val newPassword: String? = null
)

data class AdminUserDetailResponse(
    @SerializedName("user") val user: UserProfileDto? = null,
    @SerializedName("devices") val devices: List<UserDeviceDto> = emptyList(),
    @SerializedName("sessions") val sessions: List<UserSessionDto> = emptyList()
)

data class AdminReviewRequestBody(
    @SerializedName("approvedScopes") val approvedScopes: List<String> = emptyList(),
    @SerializedName("reviewNote") val reviewNote: String = ""
)
