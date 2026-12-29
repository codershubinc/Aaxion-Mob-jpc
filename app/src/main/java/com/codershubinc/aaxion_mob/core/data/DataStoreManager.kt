package com.codershubinc.aaxion_mob.core.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Stable client device identity persisted outside ephemeral auth token wipes.
 */
data class StatsDeviceIdentity(
    val deviceId: String,
    val deviceName: String,
    val platform: String = "android"
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aaxion_settings")

class DataStoreManager(private val context: Context) {

    companion object {
        val MASTER_TOKEN_KEY = stringPreferencesKey("master_token")
        val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")
        val TOKEN_TIMESTAMP_KEY = longPreferencesKey("token_timestamp")
        val SERVER_IP_KEY = stringPreferencesKey("server_ip")
        val SERVER_PORT_KEY = stringPreferencesKey("server_port")
        val SERVER_URI_KEY = stringPreferencesKey("server_uri")
        val DEVICE_ID_KEY = stringPreferencesKey("device_id")
        val DEVICE_NAME_KEY = stringPreferencesKey("device_name")
        val USERNAME_KEY = stringPreferencesKey("username")
        val SESSION_ID_KEY = stringPreferencesKey("session_id")
        val USER_ID_KEY = longPreferencesKey("user_id")
        val LAST_SYNCED_USER_ID_KEY = longPreferencesKey("last_synced_user_id")
        val USER_DISPLAY_NAME_KEY = stringPreferencesKey("user_display_name")
        val USER_EMAIL_KEY = stringPreferencesKey("user_email")
        val USER_BIO_KEY = stringPreferencesKey("user_bio")
        val USER_ROLE_KEY = stringPreferencesKey("user_role")
        val USER_SCOPES_KEY = stringPreferencesKey("user_scopes")
        val USER_AVATAR_URL_KEY = stringPreferencesKey("user_avatar_url")
        val USER_ARTWORK_URL_KEY = stringPreferencesKey("user_artwork_url")
        val ACCENT_THEME_KEY = stringPreferencesKey("accent_theme")
        val ICON_PACK_KEY = stringPreferencesKey("icon_pack_theme")
        val PRIORITIZED_SERVER_URIS_KEY = stringPreferencesKey("prioritized_server_uris")
        val TUNNEL_SERVER_URI_KEY = stringPreferencesKey("tunnel_server_uri")
        val HIDE_STATUS_BAR_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("hide_status_bar")
        val HIDE_NAVIGATION_BAR_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("hide_navigation_bar")
        val STATS_DEVICE_ID_KEY = stringPreferencesKey("stats_device_id")

        private const val STATS_IDENTITY_PREFS = "aaxion_stats_identity"
        private const val KEY_SYNC_STATS_DEVICE_ID = "stats_device_id"
        private const val KEY_SYNC_STATS_DEVICE_NAME = "stats_device_name"

        /**
         * Returns the stable [StatsDeviceIdentity] synchronously, generating a persistent UUID v4
         * once on first call so telemetry DB, backups, and WebSocket sync share one stable ID across logouts.
         */
        fun getOrCreateStatsIdentity(context: Context): StatsDeviceIdentity {
            val prefs = context.applicationContext.getSharedPreferences(STATS_IDENTITY_PREFS, Context.MODE_PRIVATE)
            var id = prefs.getString(KEY_SYNC_STATS_DEVICE_ID, null).orEmpty().trim()
            if (id.isBlank()) {
                id = UUID.randomUUID().toString()
                prefs.edit().putString(KEY_SYNC_STATS_DEVICE_ID, id).apply()
            }
            val defaultName = buildString {
                val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
                val model = Build.MODEL?.trim().orEmpty()
                if (model.startsWith(manufacturer, ignoreCase = true) || manufacturer.isBlank()) {
                    append(model.ifBlank { "Android Device" })
                } else {
                    append("$manufacturer $model")
                }
            }
            var deviceName = prefs.getString(KEY_SYNC_STATS_DEVICE_NAME, null).orEmpty().trim()
            if (deviceName.isBlank()) {
                deviceName = defaultName
                prefs.edit().putString(KEY_SYNC_STATS_DEVICE_NAME, deviceName).apply()
            }
            return StatsDeviceIdentity(
                deviceId = id,
                deviceName = deviceName,
                platform = "android"
            )
        }
    }

    suspend fun setPrioritizedServerUris(uris: List<String>) {
        context.dataStore.edit { preferences ->
            if (uris.isEmpty()) {
                preferences.remove(PRIORITIZED_SERVER_URIS_KEY)
            } else {
                val csv = uris.joinToString(",")
                preferences[PRIORITIZED_SERVER_URIS_KEY] = csv
                preferences[SERVER_URI_KEY] = uris.first()
            }
        }
    }

    val prioritizedServerUris: Flow<List<String>> = context.dataStore.data
        .map { preferences -> 
            preferences[PRIORITIZED_SERVER_URIS_KEY]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
        }

    suspend fun setAccentTheme(themeId: String) {
        context.dataStore.edit { preferences ->
            preferences[ACCENT_THEME_KEY] = themeId
        }
    }

    suspend fun setIconPack(packId: String) {
        context.dataStore.edit { preferences ->
            preferences[ICON_PACK_KEY] = packId
        }
    }

    val accentTheme: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[ACCENT_THEME_KEY] }

    val iconPackTheme: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[ICON_PACK_KEY] }

    suspend fun saveLoginSession(
        masterToken: String,
        accessToken: String,
        serverUri: String? = null,
        deviceId: String? = null,
        deviceName: String? = null,
        username: String? = null,
        timestamp: Long = System.currentTimeMillis(),
        sessionId: String? = null,
        userId: Long = 0L,
        displayName: String? = null,
        role: String? = null,
        scopesCsv: String? = null,
        avatarUrl: String? = null,
        artworkUrl: String? = null
    ) {
        context.dataStore.edit { preferences ->
            preferences[MASTER_TOKEN_KEY] = masterToken
            preferences[ACCESS_TOKEN_KEY] = accessToken
            preferences[TOKEN_TIMESTAMP_KEY] = timestamp
            if (!serverUri.isNullOrBlank()) {
                preferences[SERVER_URI_KEY] = serverUri
            }
            if (!deviceId.isNullOrBlank()) {
                preferences[DEVICE_ID_KEY] = deviceId
            }
            if (!deviceName.isNullOrBlank()) {
                preferences[DEVICE_NAME_KEY] = deviceName
            }
            if (!username.isNullOrBlank()) {
                preferences[USERNAME_KEY] = username
            }
            if (!sessionId.isNullOrBlank()) {
                preferences[SESSION_ID_KEY] = sessionId
            }
            if (userId > 0L) {
                preferences[USER_ID_KEY] = userId
                preferences[LAST_SYNCED_USER_ID_KEY] = userId
            }
            if (!displayName.isNullOrBlank()) {
                preferences[USER_DISPLAY_NAME_KEY] = displayName
            }
            if (!role.isNullOrBlank()) {
                preferences[USER_ROLE_KEY] = role
            }
            if (scopesCsv != null) {
                preferences[USER_SCOPES_KEY] = scopesCsv
            }
            if (avatarUrl != null) {
                preferences[USER_AVATAR_URL_KEY] = avatarUrl
            }
            if (artworkUrl != null) {
                preferences[USER_ARTWORK_URL_KEY] = artworkUrl
            }
        }
    }

    suspend fun saveUserProfileMeta(
        userId: Long,
        username: String,
        displayName: String,
        role: String,
        scopesCsv: String,
        avatarUrl: String,
        artworkUrl: String,
        sessionId: String? = null,
        email: String? = null,
        bio: String? = null
    ) {
        context.dataStore.edit { preferences ->
            if (userId > 0L) {
                preferences[USER_ID_KEY] = userId
                preferences[LAST_SYNCED_USER_ID_KEY] = userId
            }
            if (username.isNotBlank()) preferences[USERNAME_KEY] = username
            if (displayName.isNotBlank()) preferences[USER_DISPLAY_NAME_KEY] = displayName
            if (email != null) preferences[USER_EMAIL_KEY] = email
            if (bio != null) preferences[USER_BIO_KEY] = bio
            if (role.isNotBlank()) preferences[USER_ROLE_KEY] = role
            preferences[USER_SCOPES_KEY] = scopesCsv
            preferences[USER_AVATAR_URL_KEY] = avatarUrl
            preferences[USER_ARTWORK_URL_KEY] = artworkUrl
            if (!sessionId.isNullOrBlank()) preferences[SESSION_ID_KEY] = sessionId
        }
    }

    suspend fun updateUserScopes(role: String, scopesCsv: String) {
        context.dataStore.edit { preferences ->
            if (role.isNotBlank()) preferences[USER_ROLE_KEY] = role
            preferences[USER_SCOPES_KEY] = scopesCsv
        }
    }

    val sessionId: Flow<String?> = context.dataStore.data.map { it[SESSION_ID_KEY] }
    val userId: Flow<Long> = context.dataStore.data.map { it[USER_ID_KEY] ?: 0L }
    val lastSyncedUserId: Flow<Long> = context.dataStore.data.map { it[LAST_SYNCED_USER_ID_KEY] ?: 0L }
    val userDisplayName: Flow<String?> = context.dataStore.data.map { it[USER_DISPLAY_NAME_KEY] }
    val userEmail: Flow<String?> = context.dataStore.data.map { it[USER_EMAIL_KEY] }
    val userBio: Flow<String?> = context.dataStore.data.map { it[USER_BIO_KEY] }
    val userRole: Flow<String?> = context.dataStore.data.map { it[USER_ROLE_KEY] }
    val userScopesCsv: Flow<String?> = context.dataStore.data.map { it[USER_SCOPES_KEY] }
    val userAvatarUrl: Flow<String?> = context.dataStore.data.map { it[USER_AVATAR_URL_KEY] }
    val userArtworkUrl: Flow<String?> = context.dataStore.data.map { it[USER_ARTWORK_URL_KEY] }

    suspend fun updateAccessToken(
        accessToken: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        context.dataStore.edit { preferences ->
            preferences[ACCESS_TOKEN_KEY] = accessToken
            preferences[TOKEN_TIMESTAMP_KEY] = timestamp
        }
    }

    val masterToken: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[MASTER_TOKEN_KEY] }

    val accessToken: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[ACCESS_TOKEN_KEY] }

    val tokenTimestamp: Flow<Long?> = context.dataStore.data
        .map { preferences -> preferences[TOKEN_TIMESTAMP_KEY] }

    val serverUri: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[SERVER_URI_KEY] }

    val deviceId: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[DEVICE_ID_KEY] }

    val deviceName: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[DEVICE_NAME_KEY] }

    val username: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[USERNAME_KEY] }

    suspend fun saveServerInfo(ip: String, port: Int) {
        context.dataStore.edit { preferences ->
            preferences[SERVER_IP_KEY] = ip
            preferences[SERVER_PORT_KEY] = port.toString()
            preferences[SERVER_URI_KEY] = "http://$ip:$port"
        }
    }

    suspend fun saveLoginServerFallback(uri: String) {
        val clean = uri.trim().trimEnd('/')
        if (clean.isBlank()) return
        context.dataStore.edit { preferences ->
            if (preferences[SERVER_URI_KEY].isNullOrBlank()) {
                preferences[SERVER_URI_KEY] = clean
            }
        }
    }

    /**
     * Persists [uri] unconditionally as the active saved server URI in DataStore.
     */
    suspend fun saveActiveServerUri(uri: String) {
        val clean = uri.trim().trimEnd('/')
        if (clean.isBlank()) return
        context.dataStore.edit { preferences ->
            preferences[SERVER_URI_KEY] = clean
        }
    }


    suspend fun setTunnelServerUri(uri: String?) {
        context.dataStore.edit { preferences ->
            if (uri.isNullOrBlank()) {
                preferences.remove(TUNNEL_SERVER_URI_KEY)
            } else {
                preferences[TUNNEL_SERVER_URI_KEY] = uri
            }
        }
    }

    suspend fun setHideStatusBar(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HIDE_STATUS_BAR_KEY] = hide
        }
    }

    val hideStatusBar: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[HIDE_STATUS_BAR_KEY] ?: false }

    suspend fun setHideNavigationBar(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HIDE_NAVIGATION_BAR_KEY] = hide
        }
    }

    val hideNavigationBar: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[HIDE_NAVIGATION_BAR_KEY] ?: false }

    val tunnelServerUri: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[TUNNEL_SERVER_URI_KEY] }

    suspend fun getOrCreateStatsDeviceId(): String {
        val identity = getOrCreateStatsIdentity(context)
        val existing = context.dataStore.data.map { it[STATS_DEVICE_ID_KEY] }.firstOrNull()
        if (existing != identity.deviceId) {
            context.dataStore.edit { preferences ->
                preferences[STATS_DEVICE_ID_KEY] = identity.deviceId
            }
        }
        return identity.deviceId
    }

    /**
     * Clears the user's authentication session.
     * By default (`wipeLocalHistory = false`), preserves `stats_device_id` and local playback/stats history
     * so accidental logout recovers cleanly upon signing back in.
     */
    suspend fun clearAll(wipeLocalHistory: Boolean = false) {
        val stableId = getOrCreateStatsIdentity(context).deviceId
        val prevSyncedUid = context.dataStore.data.map { it[LAST_SYNCED_USER_ID_KEY] ?: 0L }.firstOrNull() ?: 0L
        context.dataStore.edit { preferences ->
            if (wipeLocalHistory) {
                preferences.clear()
                preferences[STATS_DEVICE_ID_KEY] = stableId
            } else {
                preferences.remove(MASTER_TOKEN_KEY)
                preferences.remove(ACCESS_TOKEN_KEY)
                preferences.remove(TOKEN_TIMESTAMP_KEY)
                preferences.remove(USERNAME_KEY)
                preferences.remove(SESSION_ID_KEY)
                preferences.remove(USER_ID_KEY)
                preferences.remove(USER_DISPLAY_NAME_KEY)
                preferences.remove(USER_EMAIL_KEY)
                preferences.remove(USER_BIO_KEY)
                preferences.remove(USER_ROLE_KEY)
                preferences.remove(USER_SCOPES_KEY)
                preferences.remove(USER_AVATAR_URL_KEY)
                preferences.remove(USER_ARTWORK_URL_KEY)
                preferences[STATS_DEVICE_ID_KEY] = stableId
                if (prevSyncedUid > 0L) preferences[LAST_SYNCED_USER_ID_KEY] = prevSyncedUid
            }
        }
    }
}
