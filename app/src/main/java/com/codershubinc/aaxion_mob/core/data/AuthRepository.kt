package com.codershubinc.aaxion_mob.core.data

import android.content.Context
import android.os.Build
import com.codershubinc.aaxion_mob.core.network.Fetcher

data class AuthResult(
    val success: Boolean,
    val masterToken: String? = null,
    val accessToken: String? = null,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val errorMessage: String? = null
)

class AuthRepository {
    suspend fun login(
        username: String,
        password: String,
        serverUri: String,
        context: Context? = null
    ): AuthResult {
        return try {
            val apiService = Fetcher.getInstance().getService(serverUri)
            val statsIdentity = context?.let { DataStoreManager.getOrCreateStatsIdentity(it) }
            val payload = buildMap<String, String> {
                put("username", username.trim())
                put("password", password)
                if (statsIdentity != null) {
                    put("deviceId", statsIdentity.deviceId)
                    put("deviceName", statsIdentity.deviceName)
                    put("deviceModel", Build.MODEL.orEmpty())
                    put("platform", "android")
                    put("clientType", "aaxion_mob")
                }
            }
            val response = apiService.login(payload)

            if (response.isSuccessful) {
                val body = response.body()
                val masterToken = body?.masterToken
                val accessToken = body?.accessToken ?: masterToken
                val deviceId = body?.deviceInfo?.id
                val deviceName = body?.deviceInfo?.name
                val user = body?.user

                if (!masterToken.isNullOrBlank() && !accessToken.isNullOrBlank()) {
                    if (context != null) {
                        TokenManager.getInstance(context).saveTokens(
                            masterToken = masterToken,
                            accessToken = accessToken,
                            serverUri = serverUri,
                            deviceId = deviceId,
                            deviceName = deviceName,
                            username = user?.username?.ifBlank { null } ?: username.trim(),
                            sessionId = body.sessionId,
                            userId = user?.id ?: 0L,
                            displayName = user?.displayName,
                            role = user?.role,
                            scopes = user?.scopes.orEmpty(),
                            avatarUrl = user?.avatarUrl,
                            artworkUrl = user?.artworkUrl
                        )
                    }
                    AuthResult(
                        success = true,
                        masterToken = masterToken,
                        accessToken = accessToken,
                        deviceId = deviceId,
                        deviceName = deviceName
                    )
                } else {
                    AuthResult(
                        success = false,
                        errorMessage = "Login response missing authentication tokens"
                    )
                }
            } else {
                AuthResult(
                    success = false,
                    errorMessage = com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatRetrofitError(
                        response = response,
                        fallbackAction = "login",
                        fallbackMessage = "Login failed. Please check your credentials."
                    )
                )
            }
        } catch (e: Exception) {
            AuthResult(
                success = false,
                errorMessage = e.localizedMessage ?: "Network connection error"
            )
        }
    }
}

typealias Auth = AuthRepository
