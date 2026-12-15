package com.codershubinc.aaxion_mob.core.data

import android.content.Context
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
            val response = apiService.login(
                mapOf("password" to password, "username" to username)
            )

            if (response.isSuccessful) {
                val body = response.body()
                val masterToken = body?.masterToken
                val accessToken = body?.accessToken
                val deviceId = body?.deviceInfo?.id
                val deviceName = body?.deviceInfo?.name

                if (!masterToken.isNullOrBlank() && !accessToken.isNullOrBlank()) {
                    if (context != null) {
                        TokenManager.getInstance(context).saveTokens(
                            masterToken = masterToken,
                            accessToken = accessToken,
                            serverUri = serverUri,
                            deviceId = deviceId,
                            deviceName = deviceName,
                            username = username.trim()
                        )
                    }
                    AuthResult(
                        success = true,
                        masterToken = masterToken,
                        accessToken = accessToken,
                        deviceId = deviceId,
                        deviceName = deviceName
                    )
                } else if (!masterToken.isNullOrBlank()) {
                    // Fallback if accessToken wasn't provided directly
                    if (context != null) {
                        TokenManager.getInstance(context).saveTokens(
                            masterToken = masterToken,
                            accessToken = masterToken,
                            serverUri = serverUri,
                            deviceId = deviceId,
                            deviceName = deviceName,
                            username = username.trim()
                        )
                    }
                    AuthResult(
                        success = true,
                        masterToken = masterToken,
                        accessToken = masterToken,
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
                val errorBody = response.errorBody()?.string()
                AuthResult(
                    success = false,
                    errorMessage = errorBody ?: "HTTP ${response.code()}: Login failed"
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
