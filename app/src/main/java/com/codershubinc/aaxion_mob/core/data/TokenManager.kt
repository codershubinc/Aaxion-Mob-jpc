package com.codershubinc.aaxion_mob.core.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.staticCompositionLocalOf
import com.codershubinc.aaxion_mob.core.model.TokenGenerateResponse

import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import retrofit2.Response
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Immutable global authentication state snapshot exposed via [TokenManager.authState]
 * and [LocalAuthState].
 */
data class AuthSnapshot(
    val isInitialized: Boolean = false,
    val accessToken: String? = null,
    val masterToken: String? = null,
    val isRefreshing: Boolean = false,
    val lastRefreshTimestamp: Long = 0L,
    val sessionId: String? = null,
    val userId: Long = 0L,
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val bio: String = "",
    val role: String = "user",
    val scopes: Set<String> = emptySet(),
    val avatarUrl: String = "",
    val artworkUrl: String = "",
    val unreadNotifications: Int = 0
) {
    val isLoggedIn: Boolean
        get() = !accessToken.isNullOrBlank() && !masterToken.isNullOrBlank()

    val isAdmin: Boolean
        get() = role.equals("admin", ignoreCase = true) || "*" in scopes || "SYSTEM_ADMIN" in scopes

    fun hasScope(scope: String): Boolean {
        if (scopes.isEmpty()) return isLoggedIn && role.equals("admin", ignoreCase = true)
        return "*" in scopes || "SYSTEM_ADMIN" in scopes || scope in scopes
    }
}

val LocalAuthState = staticCompositionLocalOf { AuthSnapshot() }
val LocalTokenManager = staticCompositionLocalOf<TokenManager?> { null }

class TokenManager private constructor(private val context: Context) {

    private val dataStore = DataStoreManager(context)
    private val refreshMutex = Mutex()
    private var periodicJob: Job? = null

    private val _accessTokenState = MutableStateFlow<String?>(null)
    val accessTokenState: StateFlow<String?> = _accessTokenState.asStateFlow()

    private val _masterTokenState = MutableStateFlow<String?>(null)
    val masterTokenState: StateFlow<String?> = _masterTokenState.asStateFlow()

    private val _lastRefreshTimestamp = MutableStateFlow<Long>(0L)
    val lastRefreshTimestamp: StateFlow<Long> = _lastRefreshTimestamp.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private var sessionIdValue: String? = null
    private var userIdValue: Long = 0L
    private var usernameValue: String = ""
    private var displayNameValue: String = ""
    private var emailValue: String = ""
    private var bioValue: String = ""
    private var roleValue: String = "user"
    private var scopesValue: Set<String> = emptySet()
    private var avatarUrlValue: String = ""
    private var artworkUrlValue: String = ""
    private var unreadNotificationsValue: Int = 0

    private val _authState = MutableStateFlow(AuthSnapshot())
    val authState: StateFlow<AuthSnapshot> = _authState.asStateFlow()

    private fun publishAuthSnapshot() {
        _authState.value = AuthSnapshot(
            isInitialized = _isInitialized.value,
            accessToken = _accessTokenState.value,
            masterToken = _masterTokenState.value,
            isRefreshing = _isRefreshing.value,
            lastRefreshTimestamp = _lastRefreshTimestamp.value,
            sessionId = sessionIdValue,
            userId = userIdValue,
            username = usernameValue,
            displayName = displayNameValue,
            email = emailValue,
            bio = bioValue,
            role = roleValue,
            scopes = scopesValue,
            avatarUrl = avatarUrlValue,
            artworkUrl = artworkUrlValue,
            unreadNotifications = unreadNotificationsValue
        )
    }

    companion object {
        private const val TAG = "TokenManager"
        const val REFRESH_INTERVAL_MS = 4 * 60 * 60 * 1000L // 4 Hours

        @Volatile
        private var instance: TokenManager? = null

        fun getInstance(context: Context): TokenManager {
            return instance ?: synchronized(this) {
                instance ?: TokenManager(context.applicationContext).also { instance = it }
            }
        }
    }

    suspend fun loadInitialTokens() {
        val master = dataStore.masterToken.firstOrNull()
        val access = dataStore.accessToken.firstOrNull()
        val ts = dataStore.tokenTimestamp.firstOrNull() ?: 0L

        sessionIdValue = dataStore.sessionId.firstOrNull()
        userIdValue = dataStore.userId.firstOrNull() ?: 0L
        usernameValue = dataStore.username.firstOrNull().orEmpty()
        displayNameValue = dataStore.userDisplayName.firstOrNull().orEmpty()
        emailValue = dataStore.userEmail.firstOrNull().orEmpty()
        bioValue = dataStore.userBio.firstOrNull().orEmpty()
        roleValue = dataStore.userRole.firstOrNull().orEmpty().ifBlank { "user" }
        scopesValue = dataStore.userScopesCsv.firstOrNull()
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet()
            ?: emptySet()
        avatarUrlValue = dataStore.userAvatarUrl.firstOrNull().orEmpty()
        artworkUrlValue = dataStore.userArtworkUrl.firstOrNull().orEmpty()

        _masterTokenState.value = master
        _accessTokenState.value = access
        _lastRefreshTimestamp.value = ts
        _isInitialized.value = true
        publishAuthSnapshot()
    }

    suspend fun saveTokens(
        masterToken: String,
        accessToken: String,
        serverUri: String? = null,
        deviceId: String? = null,
        deviceName: String? = null,
        username: String? = null,
        sessionId: String? = null,
        userId: Long = 0L,
        displayName: String? = null,
        role: String? = null,
        scopes: List<String> = emptyList(),
        avatarUrl: String? = null,
        artworkUrl: String? = null
    ) {
        // Account Switch Guard: back up and clear local SQLite caches when switching accounts on a shared device
        val previousSyncedUserId = dataStore.lastSyncedUserId.firstOrNull() ?: 0L
        if (userId > 0L && previousSyncedUserId > 0L && userId != previousSyncedUserId) {
            Log.i(TAG, "Account switch detected ($previousSyncedUserId -> $userId). Backing up and resetting local caches.")
            runCatching {
                com.codershubinc.aaxion_mob.core.media.stats.MusicStatsBackupManager
                    .getInstance(context).ensureDailyBackup(forceOverwrite = true)
            }
            runCatching { MusicStatsDb.getInstance(context).clearAll() }
            runCatching { VideoMetadataCacheDb.getInstance(context).clear() }
            runCatching { com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context).clearAll() }
        }

        val now = System.currentTimeMillis()
        val normalizedScopes = scopes.map { it.trim() }.filter { it.isNotBlank() }
        val scopesCsv = normalizedScopes.joinToString(",")
        dataStore.saveLoginSession(
            masterToken = masterToken,
            accessToken = accessToken,
            serverUri = serverUri,
            deviceId = deviceId,
            deviceName = deviceName,
            username = username,
            timestamp = now,
            sessionId = sessionId,
            userId = userId,
            displayName = displayName,
            role = role,
            scopesCsv = scopesCsv.ifBlank { null },
            avatarUrl = avatarUrl,
            artworkUrl = artworkUrl
        )
        sessionIdValue = sessionId
        if (userId > 0L) userIdValue = userId
        if (!username.isNullOrBlank()) usernameValue = username
        if (!displayName.isNullOrBlank()) displayNameValue = displayName
        if (!role.isNullOrBlank()) roleValue = role
        if (normalizedScopes.isNotEmpty()) scopesValue = normalizedScopes.toSet()
        if (avatarUrl != null) avatarUrlValue = avatarUrl
        if (artworkUrl != null) artworkUrlValue = artworkUrl
        _masterTokenState.value = masterToken
        _accessTokenState.value = accessToken
        _lastRefreshTimestamp.value = now
        publishAuthSnapshot()
    }

    suspend fun refreshUserProfile(serverUri: String = ServerHandler.getServerUri(context)): Boolean {
        val effectiveUri = ServerHandler.resolveForRequest(serverUri).ifBlank { ServerHandler.getServerUri(context) }
        if (effectiveUri.isBlank()) return false
        return try {
            val res = withAuthRetry(effectiveUri) { token ->
                Fetcher.getInstance().getService(effectiveUri).getMe("Bearer $token")
            }
            val body = res.body()
            val user = body?.user
            if (res.isSuccessful && user != null) {
                val eff = (body.effectiveScopes.ifEmpty { user.scopes }).map { it.trim() }.filter { it.isNotBlank() }
                dataStore.saveUserProfileMeta(
                    userId = user.id,
                    username = user.username,
                    displayName = user.displayName,
                    role = user.role,
                    scopesCsv = eff.joinToString(","),
                    avatarUrl = user.avatarUrl,
                    artworkUrl = user.artworkUrl,
                    sessionId = body.session?.id,
                    email = user.email,
                    bio = user.bio
                )
                userIdValue = user.id
                usernameValue = user.username
                displayNameValue = user.displayName
                emailValue = user.email
                bioValue = user.bio
                roleValue = user.role
                scopesValue = eff.toSet()
                avatarUrlValue = user.avatarUrl
                artworkUrlValue = user.artworkUrl
                if (!body.session?.id.isNullOrBlank()) sessionIdValue = body.session?.id
                unreadNotificationsValue = body.unreadNotificationCount
                publishAuthSnapshot()
                true
            } else false
        } catch (e: Exception) {
            Log.w(TAG, "refreshUserProfile failed: ${e.message}")
            false
        }
    }

    suspend fun applyUserProfile(
        user: com.codershubinc.aaxion_mob.core.model.UserProfileDto,
        effectiveScopes: List<String> = emptyList()
    ) {
        val eff = (effectiveScopes.ifEmpty { user.scopes }).map { it.trim() }.filter { it.isNotBlank() }
        dataStore.saveUserProfileMeta(
            userId = user.id,
            username = user.username,
            displayName = user.displayName,
            role = user.role,
            scopesCsv = (eff.ifEmpty { scopesValue.toList() }).joinToString(","),
            avatarUrl = user.avatarUrl,
            artworkUrl = user.artworkUrl,
            sessionId = sessionIdValue,
            email = user.email,
            bio = user.bio
        )
        if (user.id > 0L) userIdValue = user.id
        if (user.username.isNotBlank()) usernameValue = user.username
        displayNameValue = user.displayName.ifBlank { user.username }
        emailValue = user.email
        bioValue = user.bio
        if (user.role.isNotBlank()) roleValue = user.role
        if (eff.isNotEmpty()) scopesValue = eff.toSet()
        avatarUrlValue = user.avatarUrl
        artworkUrlValue = user.artworkUrl
        publishAuthSnapshot()
    }

    suspend fun applyAvatarUrl(kind: String, url: String) {
        if (kind == "artwork") {
            artworkUrlValue = url
        } else {
            avatarUrlValue = url
        }
        dataStore.saveUserProfileMeta(
            userId = userIdValue,
            username = usernameValue,
            displayName = displayNameValue,
            role = roleValue,
            scopesCsv = scopesValue.joinToString(","),
            avatarUrl = avatarUrlValue,
            artworkUrl = artworkUrlValue,
            sessionId = sessionIdValue,
            email = emailValue,
            bio = bioValue
        )
        publishAuthSnapshot()
    }

    suspend fun applyPermissionsUpdated(role: String, scopes: List<String>) {
        val clean = scopes.map { it.trim() }.filter { it.isNotBlank() }
        if (role.isNotBlank()) roleValue = role
        if (clean.isNotEmpty()) scopesValue = clean.toSet()
        dataStore.updateUserScopes(roleValue, scopesValue.joinToString(","))
        publishAuthSnapshot()
    }

    fun onIncomingNotification(unreadCount: Int? = null) {
        unreadNotificationsValue = unreadCount ?: (unreadNotificationsValue + 1)
        publishAuthSnapshot()
    }

    suspend fun refreshAccessToken(serverUri: String = ServerHandler.getServerUri(context)): Boolean = refreshMutex.withLock {
        val master = _masterTokenState.value ?: dataStore.masterToken.firstOrNull()
        if (master.isNullOrBlank()) {
            Log.w(TAG, "Cannot refresh access token: Master token is missing.")
            return false
        }

        val resolvedServerUri = ServerHandler.resolveForRequest(serverUri)
            .ifBlank { ServerHandler.getServerUri(context) }
        if (resolvedServerUri.isBlank()) {
            Log.w(TAG, "Cannot refresh access token: Server URI is unavailable.")
            return false
        }

        _isRefreshing.value = true
        publishAuthSnapshot()
        return try {
            val apiService = Fetcher.getInstance().getService(resolvedServerUri)
            val response = apiService.generateAccessToken(masterBearerToken = "Bearer $master")

            if (response.isSuccessful && response.body() != null) {
                val newToken = response.body()?.token
                if (!newToken.isNullOrBlank()) {
                    val now = System.currentTimeMillis()
                    dataStore.updateAccessToken(newToken, now)
                    _accessTokenState.value = newToken
                    _lastRefreshTimestamp.value = now
                    publishAuthSnapshot()
                    Log.i(TAG, "Access token successfully refreshed!")
                    true
                } else {
                    Log.e(TAG, "Empty token received in response body.")
                    false
                }
            } else {
                Log.e(TAG, "Token refresh failed with HTTP ${response.code()}")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during token refresh", e)
            false
        } finally {
            _isRefreshing.value = false
            publishAuthSnapshot()
        }
    }

    fun startPeriodicRefresh(scope: CoroutineScope, serverUriProvider: () -> String) {
        periodicJob?.cancel()
        periodicJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val uri = serverUriProvider()
                val master = _masterTokenState.value ?: dataStore.masterToken.firstOrNull()
                val lastTs = _lastRefreshTimestamp.value

                if (!uri.isNullOrBlank() && !master.isNullOrBlank()) {
                    val elapsed = System.currentTimeMillis() - lastTs
                    if (lastTs > 0 && elapsed >= REFRESH_INTERVAL_MS) {
                        Log.i(TAG, "4 hours elapsed since last token generation. Refreshing access token now...")
                        refreshAccessToken(uri)
                    }
                }

                // Check every 10 minutes to verify if 4 hours have passed
                delay(10 * 60 * 1000L)
            }
        }
    }

    /**
     * Checks if the access token has expired or is nearing expiration (older than 3.5 hours)
     * or is completely missing, and regenerates a fresh one if necessary using master token.
     */
    suspend fun getValidAccessToken(serverUri: String): String? {
        val currentAccess = _accessTokenState.value ?: dataStore.accessToken.firstOrNull()
        val lastTs = _lastRefreshTimestamp.value
        val elapsed = System.currentTimeMillis() - lastTs

        // If access token is missing or older than 3.5 hours (refresh buffer before 4h expiry), refresh it
        val isExpiredOrNearing = currentAccess.isNullOrBlank() || lastTs <= 0L || elapsed >= (3.5 * 60 * 60 * 1000L)
        if (isExpiredOrNearing) {
            val success = refreshAccessToken(serverUri)
            if (success) {
                return _accessTokenState.value
            }
        }
        return currentAccess
    }

    /**
     * Forcefully re-validates the token when an HTTP 401 Unauthorized occurs,
     * re-generates an access token using the master token, and returns the newly generated token.
     */
    suspend fun handleUnauthorizedAndRegenerate(serverUri: String): String? {
        Log.w(TAG, "Received 401 Unauthorized. Access token is invalid or expired. Regenerating...")
        val success = refreshAccessToken(serverUri)
        return if (success) _accessTokenState.value else null
    }

    /**
     * Executes a network call with the currently valid access token.
     * If the server responds with HTTP 401 Unauthorized, automatically regenerates the token
     * and retries the call once.
     */
    suspend fun <T> withAuthRetry(
        serverUri: String,
        fallbackToken: String = "",
        call: suspend (token: String) -> Response<T>
    ): Response<T> {
        val effectiveUri = ServerHandler.resolveForRequest(serverUri)
            .ifBlank { ServerHandler.getServerUri(context) }
        val initialToken = getValidAccessToken(effectiveUri)?.ifBlank { null } ?: fallbackToken
        var response = call(initialToken)
        if (response.code() == 401) {
            val refreshed = handleUnauthorizedAndRegenerate(effectiveUri)
            if (!refreshed.isNullOrBlank()) {
                response = call(refreshed)
            }
        }
        return response
    }

    suspend fun clearSession(wipeLocalHistory: Boolean = false) {
        periodicJob?.cancel()
        dataStore.clearAll(wipeLocalHistory = wipeLocalHistory)
        if (wipeLocalHistory) {
            runCatching { MusicStatsDb.getInstance(context).clearAll() }
            runCatching { VideoMetadataCacheDb.getInstance(context).clear() }
            runCatching { com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context).clearAll() }
        }
        sessionIdValue = null
        userIdValue = 0L
        usernameValue = ""
        displayNameValue = ""
        emailValue = ""
        bioValue = ""
        roleValue = "user"
        scopesValue = emptySet()
        avatarUrlValue = ""
        artworkUrlValue = ""
        unreadNotificationsValue = 0
        _masterTokenState.value = null
        _accessTokenState.value = null
        _lastRefreshTimestamp.value = 0L
        publishAuthSnapshot()
    }
}
