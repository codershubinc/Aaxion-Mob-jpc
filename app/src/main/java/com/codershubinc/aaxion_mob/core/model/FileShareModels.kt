package com.codershubinc.aaxion_mob.core.model

import com.google.gson.annotations.SerializedName

data class TempShareResponse(
    @SerializedName("share_link") val shareLink: String = "",
    @SerializedName("token") val token: String = ""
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
