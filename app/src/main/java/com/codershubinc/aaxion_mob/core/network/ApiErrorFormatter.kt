package com.codershubinc.aaxion_mob.core.network

import com.google.gson.JsonParser
import okhttp3.Response as OkHttpResponse
import retrofit2.Response as RetrofitResponse

/**
 * Translates server HTTP/JSON errors (especially structured `missing_scope` 403 responses)
 * into plain, permission-aware messages instead of exposing raw HTTP status codes.
 */
object ApiErrorFormatter {

    fun formatScopeError(requiredScope: String?, fallbackAction: String? = null): String {
        val scope = requiredScope.orEmpty().trim().uppercase()
        val action = fallbackAction.orEmpty().trim().lowercase()
        return when (scope) {
            "WRITE_FILES" -> when (action) {
                "upload" -> "You can't upload files with your current permissions."
                "create_dir" -> "You can't create folders with your current permissions."
                "unzip" -> "You can't extract archives with your current permissions."
                else -> "You can't upload files or modify folders with your current permissions."
            }
            "READ_FILES" -> when (action) {
                "download" -> "You can't download files with your current permissions."
                "list_files" -> "You can't browse files with your current permissions."
                else -> "You can't view or access files with your current permissions."
            }
            "READ_HIDDEN" -> "You can't view hidden files with your current permissions."
            "WRITE_MEDIA" -> when (action) {
                "add_music" -> "You can't add or download new music with your current permissions."
                "edit_imdb" -> "You can't edit media metadata with your current permissions."
                "update_music" -> "You can't edit music tracks with your current permissions."
                else -> "You can't modify music or media with your current permissions."
            }
            "READ_MEDIA" -> when (action) {
                "load_music" -> "You can't access the music library with your current permissions."
                else -> "You can't access media with your current permissions."
            }
            "READ_SHARE" -> "You can't create share links with your current permissions."
            "WRITE_SHARE" -> "You can't create guest upload links with your current permissions."
            "READ_STATS" -> "You can't view listening stats with your current permissions."
            "WRITE_STATS" -> "You can't sync playback or stats with your current permissions."
            "SYSTEM_ADMIN" -> "Admin access is required for this action."
            else -> fallbackForForbiddenAction(action)
        }
    }

    private fun fallbackForForbiddenAction(action: String): String = when (action) {
        "upload" -> "You can't upload files with your current permissions."
        "create_dir" -> "You can't create folders with your current permissions."
        "download" -> "You can't download files with your current permissions."
        "list_files" -> "You can't view this folder with your current permissions."
        "share" -> "You can't create share links with your current permissions."
        "add_music" -> "You can't add or download new music with your current permissions."
        "load_music" -> "You can't access the music library with your current permissions."
        "edit_imdb" -> "You can't edit media metadata with your current permissions."
        "admin" -> "Admin access is required for this action."
        else -> "You don't have permission to perform this action."
    }

    fun formatHttpError(
        code: Int,
        rawBody: String?,
        fallbackAction: String? = null,
        fallbackMessage: String = "Request failed. Please try again."
    ): String {
        val raw = rawBody.orEmpty().trim()
        var errorKey = ""
        var requiredScope = ""
        var serverMessage = ""

        if (raw.startsWith("{")) {
            runCatching {
                val obj = JsonParser.parseString(raw).asJsonObject
                errorKey = obj.get("error")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                requiredScope = obj.get("requiredScope")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                serverMessage = obj.get("message")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
            }
        }

        when (errorKey) {
            "missing_scope", "forbidden_scope" -> return formatScopeError(requiredScope, fallbackAction)
            "directory_forbidden" -> return "You don't have access to this directory."
            "account_pending_approval" -> return "Your account is awaiting admin approval."
            "account_disabled" -> return "Your account has been disabled or suspended."
            "max_devices_reached" -> return "Maximum registered devices limit reached. Revoke an old device first."
            "device_revoked" -> return "This device has been revoked."
            "target_offline" -> return "Target device is currently offline."
        }

        if (code == 403) {
            if (requiredScope.isNotBlank()) return formatScopeError(requiredScope, fallbackAction)
            val inferredScope = Regex("scope\\s+'([A-Z_*]+)'", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)
            if (!inferredScope.isNullOrBlank()) return formatScopeError(inferredScope, fallbackAction)
            if (serverMessage.isNotBlank() && !serverMessage.startsWith("HTTP ", ignoreCase = true)) {
                return serverMessage
            }
            if (raw.contains("hidden", ignoreCase = true)) {
                return formatScopeError("READ_HIDDEN", fallbackAction)
            }
            if (raw.contains("admin", ignoreCase = true)) {
                return formatScopeError("SYSTEM_ADMIN", fallbackAction)
            }
            return fallbackForForbiddenAction(fallbackAction.orEmpty().trim().lowercase())
        }

        if (code == 401 && fallbackAction != "login") {
            return "Your session expired. Please sign in again."
        }

        if (serverMessage.isNotBlank()) return serverMessage
        if (errorKey.isNotBlank() && !errorKey.startsWith("HTTP ", ignoreCase = true)) return errorKey
        if (raw.isNotBlank() && !raw.startsWith("{") && !raw.startsWith("<")) {
            return raw.take(180)
        }
        return if (code >= 500) "Server error occurred. Please try again later." else fallbackMessage
    }

    fun formatRetrofitError(
        response: RetrofitResponse<*>,
        fallbackAction: String? = null,
        fallbackMessage: String = "Request failed. Please try again."
    ): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        return formatHttpError(response.code(), raw, fallbackAction, fallbackMessage)
    }

    fun formatOkHttpError(
        response: OkHttpResponse,
        fallbackAction: String? = null,
        fallbackMessage: String = "Request failed. Please try again."
    ): String {
        val raw = runCatching { response.body?.string() }.getOrNull()
        return formatHttpError(response.code, raw, fallbackAction, fallbackMessage)
    }
}
