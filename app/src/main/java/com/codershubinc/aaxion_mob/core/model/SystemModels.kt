package com.codershubinc.aaxion_mob.core.model

import com.google.gson.annotations.SerializedName

data class PingResponse(
    @SerializedName("status")
    val status: String,
    @SerializedName("message")
    val message: String,
    @SerializedName("timestamp")
    val timestamp: Long
)

data class RootPathResponse(
    @SerializedName("root_path")
    val rootPath: String
)

data class StorageInfoResponse(
    @SerializedName("total")
    val total: Long,
    @SerializedName("used")
    val used: Long,
    @SerializedName("available")
    val available: Long,
    @SerializedName("usage_percentage")
    val usagePercentage: Double,
    @SerializedName("external_devices")
    val externalDevices: List<ExternalDeviceInfo>? = emptyList()
)

data class ExternalDeviceInfo(
    @SerializedName("device")
    val device: String,
    @SerializedName("mount_point")
    val mountPoint: String,
    @SerializedName("filesystem_type")
    val filesystemType: String,
    @SerializedName("total")
    val total: Long,
    @SerializedName("used")
    val used: Long,
    @SerializedName("available")
    val available: Long,
    @SerializedName("usage_percentage")
    val usagePercentage: Double
) {
    /**
     * Human-friendly drive name derived from the last directory segment of [mountPoint],
     * falling back to [device] if the mount point is root or blank.
     */
    val displayName: String
        get() {
            val fromMount = mountPoint.trim().trimEnd('/').substringAfterLast('/').trim()
            if (fromMount.isNotBlank()) return fromMount
            val fromDevice = device.trim().trimEnd('/').substringAfterLast('/').trim()
            return fromDevice.ifBlank { "External Drive" }
        }
}

/**
 * Response from public `GET /api/v1/system/info` endpoint.
 */
data class SystemInfoResponse(
    @SerializedName("version") val version: String = "",
    @SerializedName("codename") val codename: String = "",
    @SerializedName("channel") val channel: String = "",
    @SerializedName("build_number") val buildNumber: String = "",
    @SerializedName("os") val os: String = "",
    @SerializedName("arch") val arch: String = ""
)
