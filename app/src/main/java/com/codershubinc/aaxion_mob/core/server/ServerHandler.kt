package com.codershubinc.aaxion_mob.core.server

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.network.ApiService
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.network.RequestManager
import com.codershubinc.aaxion_mob.core.network.networkmanager.EndpointProbeResult
import com.codershubinc.aaxion_mob.core.network.networkmanager.ServerDiscovery
import com.codershubinc.aaxion_mob.core.network.networkmanager.ServerPingHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Global Single Source of Truth for Aaxion Server URI resolution, continuous mDNS discovery,
 * DataStore priority/tunnel synchronization, and automatic LAN <-> Tunnel failover.
 *
 * Any request, repository, player, worker, or ViewModel can obtain the live server URI via
 * [getServerUri] or [resolveForRequest] without manually threading state across screens.
 */
class ServerHandler private constructor(private val appContext: Context) {

    private val dataStoreManager = DataStoreManager(appContext)
    private val internalScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val routeMutex = Mutex()
    private val discoveryLock = Any()

    private var serverDiscovery: ServerDiscovery? = null
    private var periodicJob: Job? = null
    private var dataStoreSyncJob: Job? = null
    private var debouncedRefreshJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var hasHydratedFromStore: Boolean = false

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var lastObservedNetworkHandle: Long? = null

    @Volatile
    private var lastObservedTransportMask: Int = 0

    @Volatile
    private var lastRouteRefreshCompletedMs: Long = 0L

    private val connectivityManager: ConnectivityManager? by lazy {
        try {
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        } catch (_: Throwable) {
            null
        }
    }

    private val _state = MutableStateFlow(ServerState())
    val state: StateFlow<ServerState> = _state.asStateFlow()

    companion object {
        private const val TAG = "ServerHandler"
        const val DEFAULT_PING_INTERVAL_MS = 30_000L
        private const val ROUTE_DEBOUNCE_MS = 350L

        @Volatile
        private var instance: ServerHandler? = null

        @Volatile
        private var globalContext: Context? = null

        /**
         * Initializes the global [ServerHandler] and network HTTP stack early at app/service startup.
         */
        fun initialize(context: Context): ServerHandler {
            val appCtx = context.applicationContext ?: context
            globalContext = appCtx
            HttpClientFactory.initialize(appCtx)
            return getInstance(appCtx)
        }

        fun getInstance(context: Context): ServerHandler {
            val appCtx = context.applicationContext ?: context
            globalContext = appCtx
            return instance ?: synchronized(this) {
                instance ?: ServerHandler(appCtx).also {
                    instance = it
                    HttpClientFactory.initialize(appCtx)
                }
            }
        }

        /**
         * Globally returns the active or best-available normalized server URI.
         * Safe to call from any layer; uses initialized singleton if available or [fallback].
         */
        fun getServerUri(fallback: String = ""): String {
            val handler = instance ?: globalContext?.let { getInstance(it) }
            if (handler != null) {
                handler.ensureHydratedOnce()
                val live = handler.currentBestUri()
                if (live.isNotBlank()) return live
            }
            return ServerEndpointNormalizer.normalizeServerUri(fallback)
        }

        /**
         * Ensures initialization with [context] (for background workers/receivers) and returns
         * the active or best-available normalized server URI.
         */
        fun getServerUri(context: Context, fallback: String = ""): String {
            val handler = getInstance(context)
            handler.ensureHydratedOnce()
            val live = handler.currentBestUri()
            return live.ifBlank { ServerEndpointNormalizer.normalizeServerUri(fallback) }
        }

        /**
         * Nullable convenience variant of [getServerUri].
         */
        fun getServerUriOrNull(fallback: String? = null): String? {
            return getServerUri(fallback.orEmpty()).ifBlank { null }
        }

        /**
         * Resolves the best endpoint for a runtime API or media request:
         * - If [ServerHandler] currently has an online verified route (`ONLINE_LOCAL` or `ONLINE_TUNNEL`),
         *   always prefer that live route so background tasks and recomposed views recover immediately
         *   from Wi-Fi <-> Tunnel handoffs.
         * - Otherwise falls back cleanly to normalized [passedUri] or the best persisted/discovered candidate.
         */
        fun resolveForRequest(passedUri: String? = null): String {
            val handler = instance ?: globalContext?.let { getInstance(it) }
            if (handler != null) {
                handler.ensureHydratedOnce()
                val snap = handler._state.value
                if (snap.activeServerUri.isNotBlank() &&
                    (snap.status == ServerConnectionStatus.ONLINE_LOCAL ||
                        snap.status == ServerConnectionStatus.ONLINE_TUNNEL)
                ) {
                    return snap.activeServerUri
                }
                val normalizedPassed = ServerEndpointNormalizer.normalizeServerUri(passedUri.orEmpty())
                if (normalizedPassed.isNotBlank()) return normalizedPassed
                val best = handler.currentBestUri()
                if (best.isNotBlank()) return best
            }
            return ServerEndpointNormalizer.normalizeServerUri(passedUri.orEmpty())
        }

        /**
         * Rewrites any Aaxion `/api/...` stream, download, or artwork URL to match the live active
         * server origin while leaving `file://`, `content://`, and external URLs untouched.
         */
        fun rewriteUrlToActive(url: String, fallbackBaseUrl: String = ""): String {
            val target = resolveForRequest(fallbackBaseUrl)
            return if (target.isBlank()) url else ServerEndpointNormalizer.rewriteServerUrl(url, target)
        }

        /**
         * Returns the cached Retrofit [ApiService] bound to [explicitBaseUrl] when non-blank,
         * or automatically bound to the active global server URI otherwise.
         */
        fun getApiService(explicitBaseUrl: String? = null): ApiService {
            val target = if (!explicitBaseUrl.isNullOrBlank()) {
                ServerEndpointNormalizer.normalizeServerUri(explicitBaseUrl)
            } else {
                resolveForRequest()
            }
            return RequestManager.getApiService(target)
        }

        fun isLocalConnection(uri: String = getServerUri()): Boolean =
            ServerEndpointNormalizer.isLocalServerUri(uri)

        /**
         * Returns true only when an `onCapabilitiesChanged` event indicates an actual network/transport
         * change or recovery from offline, ignoring noisy RSSI/link-bandwidth fluctuations on active routes.
         */
        internal fun shouldTriggerRefreshOnCapabilitiesChange(
            previousNetworkHandle: Long?,
            previousTransportMask: Int,
            currentNetworkHandle: Long,
            currentTransportMask: Int,
            hasInternet: Boolean,
            currentStatus: ServerConnectionStatus
        ): Boolean {
            if (!hasInternet) return false
            if (currentStatus == ServerConnectionStatus.OFFLINE) return true
            return previousNetworkHandle != currentNetworkHandle || previousTransportMask != currentTransportMask
        }

        private fun computeTransportMask(capabilities: NetworkCapabilities): Int {
            var mask = 0
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) mask = mask or 1
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) mask = mask or 2
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) mask = mask or 4
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) mask = mask or 8
            return mask
        }
    }

    /**
     * Starts continuous synchronization: DataStore route flows, mDNS [ServerDiscovery],
     * system [ConnectivityManager.NetworkCallback], and the periodic health ping loop.
     */
    fun start(
        externalScope: CoroutineScope? = null,
        intervalMs: Long = DEFAULT_PING_INTERVAL_MS
    ) {
        val runScope = externalScope ?: internalScope
        startDiscovery()
        startDataStoreSync()
        registerNetworkCallback()
        startPeriodicHealthMonitor(runScope, intervalMs)
    }

    fun stop() {
        periodicJob?.cancel()
        periodicJob = null
        debouncedRefreshJob?.cancel()
        debouncedRefreshJob = null
        dataStoreSyncJob?.cancel()
        dataStoreSyncJob = null
        networkCallback?.let { cb ->
            try {
                connectivityManager?.unregisterNetworkCallback(cb)
            } catch (_: Throwable) {}
            networkCallback = null
        }
        stopDiscovery()
    }

    fun startDiscovery() {
        synchronized(discoveryLock) {
            if (serverDiscovery == null) {
                try {
                    serverDiscovery = ServerDiscovery(
                        context = appContext,
                        onServerFound = { host, port ->
                            val raw = "http://${formatHostWithOptionalBrackets(host)}:$port"
                            addDiscoveredUri(raw)
                        },
                        onServerLost = { host, port ->
                            val raw = "http://${formatHostWithOptionalBrackets(host)}:$port"
                            removeDiscoveredUri(raw)
                        },
                        onRoutesResolved = { candidates, _, _ ->
                            onDiscoveredRoutesResolved(candidates)
                        },
                        onTxtMetadataResolved = { txt ->
                            _state.update { it.copy(serverTxtMetadata = txt) }
                        }
                    ).also { it.startDiscovery() }
                    Log.d(TAG, "Started global mDNS ServerDiscovery")
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to start ServerDiscovery", e)
                }
            }
        }
    }

    fun stopDiscovery() {
        synchronized(discoveryLock) {
            try {
                serverDiscovery?.stopDiscovery()
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to stop ServerDiscovery", e)
            } finally {
                serverDiscovery = null
            }
        }
    }

    /**
     * Restarts mDNS service discovery and forces an immediate connection route evaluation.
     */
    fun refreshDiscoveryAndRoutes() {
        stopDiscovery()
        _state.update {
            it.copy(
                discoveredLanUris = emptyList(),
                discoveredRoutes = emptyMap()
            )
        }
        startDiscovery()
        scheduleImmediateRouteRefresh(debounceMs = 50L)
    }

    fun triggerImmediateRouteRefresh() {
        scheduleImmediateRouteRefresh(debounceMs = 0L)
    }

    internal fun onDiscoveredRoutesResolved(candidates: List<ResolvedDiscoveryCandidate>) {
        if (candidates.isEmpty()) return
        var shouldRefresh = false
        _state.update { cur ->
            val updatedRoutes = cur.discoveredRoutes.toMutableMap()
            candidates.forEach { candidate ->
                updatedRoutes[candidate.uri] = candidate
            }
            val mergedUris = (candidates.map { it.uri } + cur.discoveredLanUris)
                .distinct()
                .sortedWith(
                    compareBy<String>(
                        { uri ->
                            updatedRoutes[uri]?.priority
                                ?: DiscoveryRouteParser.fallbackHostPriority(ServerEndpointNormalizer.extractHost(uri))
                        },
                        { uri -> cur.discoveredLanUris.indexOf(uri).let { if (it >= 0) it else Int.MAX_VALUE } },
                        { it }
                    )
                )

            val bestNewPriority = candidates.minOfOrNull { it.priority } ?: DiscoveryPriority.FALLBACK_UNRANKED
            val activePriority = cur.activeServerUri.takeIf { it.isNotBlank() }?.let { active ->
                updatedRoutes[active]?.priority
                    ?: DiscoveryRouteParser.fallbackHostPriority(ServerEndpointNormalizer.extractHost(active))
            } ?: Int.MAX_VALUE
            val activePinned = cur.activeServerUri in cur.prioritizedUris
            val routeListChanged = mergedUris != cur.discoveredLanUris || updatedRoutes != cur.discoveredRoutes
            shouldRefresh = cur.status == ServerConnectionStatus.OFFLINE ||
                cur.status == ServerConnectionStatus.ONLINE_TUNNEL ||
                cur.activeServerUri.isBlank() ||
                (!activePinned && bestNewPriority < activePriority) ||
                routeListChanged && cur.activeServerUri !in mergedUris

            cur.copy(
                discoveredLanUris = mergedUris,
                discoveredRoutes = updatedRoutes,
                activeServerUri = cur.activeServerUri.ifBlank { mergedUris.firstOrNull().orEmpty() }
            )
        }
        if (shouldRefresh) {
            scheduleImmediateRouteRefresh(debounceMs = 150L)
        }
    }

    fun addDiscoveredUri(rawUri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(rawUri)
        if (normalized.isBlank()) return
        var addedNew = false
        _state.update { cur ->
            if (normalized in cur.discoveredLanUris) {
                cur
            } else {
                addedNew = true
                val nextDiscovered = (cur.discoveredLanUris + normalized).sortedBy { uri ->
                    cur.discoveredRoutes[uri]?.priority
                        ?: DiscoveryRouteParser.fallbackHostPriority(ServerEndpointNormalizer.extractHost(uri))
                }
                val nextActive = cur.activeServerUri.ifBlank { normalized }
                cur.copy(
                    discoveredLanUris = nextDiscovered,
                    activeServerUri = nextActive
                )
            }
        }
        if (addedNew) {
            Log.d(TAG, "Discovered LAN server: $normalized")
            val snap = _state.value
            val addedPriority = snap.discoveredRoutes[normalized]?.priority
                ?: DiscoveryRouteParser.fallbackHostPriority(ServerEndpointNormalizer.extractHost(normalized))
            val activePriority = snap.activeInterfacePriority
                ?: if (snap.activeServerUri.isBlank()) Int.MAX_VALUE
                else DiscoveryRouteParser.fallbackHostPriority(ServerEndpointNormalizer.extractHost(snap.activeServerUri))
            val activePinned = snap.activeServerUri in snap.prioritizedUris
            // Snap back immediately from Tunnel, Offline, or a slower Wi-Fi interface when a faster LAN route appears
            if (snap.status == ServerConnectionStatus.OFFLINE ||
                snap.status == ServerConnectionStatus.ONLINE_TUNNEL ||
                snap.activeServerUri.isBlank() ||
                (!activePinned && addedPriority < activePriority)
            ) {
                scheduleImmediateRouteRefresh(debounceMs = 150L)
            }
        }
    }

    private fun removeDiscoveredUri(rawUri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(rawUri)
        if (normalized.isBlank()) return
        var activeLost = false
        _state.update { cur ->
            if (normalized !in cur.discoveredLanUris && normalized !in cur.discoveredRoutes) {
                cur
            } else {
                activeLost = cur.activeServerUri == normalized &&
                    normalized !in cur.prioritizedUris &&
                    normalized != cur.savedUri
                cur.copy(
                    discoveredLanUris = cur.discoveredLanUris - normalized,
                    discoveredRoutes = cur.discoveredRoutes - normalized
                )
            }
        }
        if (activeLost) {
            scheduleImmediateRouteRefresh(debounceMs = 100L)
        }
    }

    fun setActiveServerUri(uri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(uri)
        if (normalized.isBlank()) return
        _state.update { it.copy(activeServerUri = normalized) }
    }

    /**
     * Synchronizes active state right after a successful login.
     */
    suspend fun onLoginSucceeded(rawServerUri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(rawServerUri)
        if (normalized.isBlank()) return
        runCatching { dataStoreManager.saveActiveServerUri(normalized) }
        _state.update {
            it.copy(
                activeServerUri = normalized,
                savedUri = normalized,
                status = if (ServerEndpointNormalizer.isLocalServerUri(normalized)) {
                    ServerConnectionStatus.ONLINE_LOCAL
                } else {
                    ServerConnectionStatus.ONLINE_TUNNEL
                }
            )
        }
        refreshConnectionRoute()
    }

    suspend fun setTunnelUri(rawUri: String?) {
        val normalized = rawUri?.takeIf { it.isNotBlank() }?.let {
            ServerEndpointNormalizer.normalizeServerUri(it, preferHttpsForRemote = true)
        }
        _state.update { it.copy(tunnelUri = normalized.orEmpty()) }
        dataStoreManager.setTunnelServerUri(normalized)
        scheduleImmediateRouteRefresh(debounceMs = 50L)
    }

    suspend fun setPrioritizedUris(uris: List<String>) {
        val normalized = uris.mapNotNull {
            ServerEndpointNormalizer.normalizeServerUri(it).ifBlank { null }
        }.distinct()
        dataStoreManager.setPrioritizedServerUris(normalized)
        _state.update { it.copy(prioritizedUris = normalized) }
        scheduleImmediateRouteRefresh(debounceMs = 50L)
    }

    suspend fun addManualPrioritizedServer(ipOrUrl: String, port: Int = 8080): Boolean {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(ipOrUrl, defaultPort = port)
        if (normalized.isBlank()) return false
        val current = _state.value.prioritizedUris.toMutableList()
        if (!current.contains(normalized)) {
            current.add(normalized)
            setPrioritizedUris(current)
        }
        return true
    }

    suspend fun pinUri(uri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(uri)
        if (normalized.isBlank()) return
        val current = _state.value.prioritizedUris.toMutableList()
        if (!current.contains(normalized)) {
            current.add(normalized)
            setPrioritizedUris(current)
        }
    }

    suspend fun unpinUri(uri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(uri)
        val current = _state.value.prioritizedUris.filterNot { it == normalized }
        setPrioritizedUris(current)
    }

    suspend fun movePriorityUp(uri: String) {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(uri)
        val current = _state.value.prioritizedUris.toMutableList()
        val idx = current.indexOf(normalized)
        if (idx > 0) {
            val prev = current[idx - 1]
            current[idx - 1] = normalized
            current[idx] = prev
            setPrioritizedUris(current)
        }
    }

    /**
     * Evaluates ordered server candidates (`Prioritized LAN -> mDNS Discovered LAN -> Saved LAN ->
     * Tunnel URI -> Other Remote`) strictly from in-memory [ServerState] (hydrated from DataStore
     * once on load) and switches [ServerState.activeServerUri] to the highest-priority reachable endpoint.
     */
    suspend fun refreshConnectionRoute(): String? = routeMutex.withLock {
        try {
            return@withLock refreshConnectionRouteLocked()
        } finally {
            lastRouteRefreshCompletedMs = System.currentTimeMillis()
        }
    }

    private suspend fun refreshConnectionRouteLocked(): String? {
        if (!hasHydratedFromStore) {
            ensureHydratedOnce()
        }
        val snapshot = _state.value
        val prioritized = snapshot.prioritizedUris
        val saved = snapshot.savedUri.ifBlank { null }
        val tunnel = snapshot.tunnelUri.ifBlank { null }
        val discovered = snapshot.discoveredLanUris.sortedBy { uri ->
            snapshot.discoveredRoutes[uri]?.priority
                ?: DiscoveryRouteParser.fallbackHostPriority(ServerEndpointNormalizer.extractHost(uri))
        }
        val candidateSet = ServerEndpointNormalizer.buildOrderedCandidates(
            prioritized = prioritized,
            discovered = discovered,
            saved = saved,
            tunnel = tunnel
        )

        _state.update {
            it.copy(status = ServerConnectionStatus.CHECKING)
        }

        // Probe local LAN endpoints concurrently so an offline primary IP does not stall failover
        if (candidateSet.localCandidates.isNotEmpty()) {
            val probeOutcomes = coroutineScope {
                candidateSet.localCandidates.map { candidate ->
                    async(Dispatchers.IO) {
                        LocalProbeOutcome(
                            uri = candidate,
                            latencyMs = ServerPingHelper.pingServer(uri = candidate)
                        )
                    }
                }.awaitAll()
            }
            val bestLocal = DiscoveryRouteParser.selectBestReachableLocal(
                probes = probeOutcomes,
                pinnedUris = prioritized,
                discoveredRoutes = _state.value.discoveredRoutes
            )
            if (bestLocal != null) {
                val winnerUri = bestLocal.uri
                val latency = bestLocal.latencyMs
                _state.update {
                    it.copy(
                        activeServerUri = winnerUri,
                        latencyMs = latency,
                        lastPingError = null,
                        status = ServerConnectionStatus.ONLINE_LOCAL
                    )
                }
                if (saved != winnerUri && !winnerUri.isBlank()) {
                    runCatching { dataStoreManager.saveLoginServerFallback(winnerUri) }
                }
                val ifaceDesc = _state.value.discoveredRoutes[winnerUri]?.let { r ->
                    " [${r.interfaceType.ifBlank { r.interfaceName }} prio=${r.priority}]"
                }.orEmpty()
                Log.i(TAG, "Active route ONLINE_LOCAL -> $winnerUri$ifaceDesc (${latency}ms)")
                refreshServerInfoIfNeeded(winnerUri)
                return winnerUri
            }
        }

        // Fall back to explicit Tunnel endpoint
        val tunnelUri = candidateSet.tunnelCandidate
        if (!tunnelUri.isNullOrBlank()) {
            val probe = ServerPingHelper.probeEndpoint(uri = tunnelUri)
            if (probe.isReachable) {
                _state.update {
                    it.copy(
                        activeServerUri = tunnelUri,
                        latencyMs = probe.latencyMs,
                        lastPingError = null,
                        status = ServerConnectionStatus.ONLINE_TUNNEL
                    )
                }
                Log.i(TAG, "Active route ONLINE_TUNNEL -> $tunnelUri (${probe.latencyMs}ms)")
                refreshServerInfoIfNeeded(tunnelUri)
                return tunnelUri
            }
        }

        // Fall back to any remaining non-local candidate URIs
        for (remoteUri in candidateSet.remoteCandidates) {
            val probe = ServerPingHelper.probeEndpoint(uri = remoteUri)
            if (probe.isReachable) {
                _state.update {
                    it.copy(
                        activeServerUri = remoteUri,
                        latencyMs = probe.latencyMs,
                        lastPingError = null,
                        status = ServerConnectionStatus.ONLINE_TUNNEL
                    )
                }
                Log.i(TAG, "Active route ONLINE_REMOTE -> $remoteUri (${probe.latencyMs}ms)")
                refreshServerInfoIfNeeded(remoteUri)
                return remoteUri
            }
        }

        // All offline: preserve best fallback URI so offline views/parsers degrade gracefully
        val fallbackUri = candidateSet.allOrdered.firstOrNull() ?: _state.value.activeServerUri
        val fallbackError = if (fallbackUri.isNotBlank()) {
            ServerPingHelper.probeEndpoint(uri = fallbackUri).errorMessage
        } else {
            "No server URI configured"
        }
        _state.update {
            it.copy(
                activeServerUri = fallbackUri,
                latencyMs = null,
                lastPingError = fallbackError,
                status = ServerConnectionStatus.OFFLINE
            )
        }
        Log.w(TAG, "All candidate server endpoints unreachable (fallback=$fallbackUri)")
        return null
    }

    /**
     * Pings the currently active server endpoint immediately, updating latency, error banner, and `/api/v1/system/info`.
     */
    suspend fun pingActiveServer(): EndpointProbeResult {
        val target = currentBestUri()
        _state.update { it.copy(isPinging = true, status = ServerConnectionStatus.CHECKING) }
        return try {
            val token = currentInMemoryAccessToken()
            val probe = ServerPingHelper.probeEndpoint(uri = target, accessToken = token)
            val nextStatus = when {
                !probe.isReachable -> ServerConnectionStatus.OFFLINE
                ServerEndpointNormalizer.isLocalServerUri(probe.uri) -> ServerConnectionStatus.ONLINE_LOCAL
                else -> ServerConnectionStatus.ONLINE_TUNNEL
            }
            _state.update {
                it.copy(
                    activeServerUri = probe.uri.ifBlank { it.activeServerUri },
                    latencyMs = probe.latencyMs,
                    lastPingError = if (probe.isReachable && probe.authVerified) null else probe.errorMessage,
                    status = nextStatus
                )
            }
            if (probe.isReachable) {
                refreshServerInfoIfNeeded(probe.uri, force = true)
            }
            probe
        } finally {
            _state.update { it.copy(isPinging = false) }
        }
    }

    /**
     * Probes every known LAN & tunnel endpoint concurrently with auth verification and stores the ranked list.
     */
    suspend fun checkAllEndpoints(): List<CheckedServerEndpoint> {
        _state.update { it.copy(isCheckingEndpoints = true) }
        return try {
            val snap = _state.value
            val token = currentInMemoryAccessToken()
            val orderedUris = (ServerEndpointNormalizer.buildOrderedCandidates(
                prioritized = snap.prioritizedUris,
                discovered = snap.discoveredLanUris,
                saved = snap.savedUri.ifBlank { null },
                tunnel = snap.tunnelUri.ifBlank { null }
            ).allOrdered + listOfNotNull(snap.activeServerUri.takeIf { it.isNotBlank() })).distinct()

            val probed = coroutineScope {
                orderedUris.map { uri ->
                    async(Dispatchers.IO) {
                        val probe = ServerPingHelper.probeEndpoint(uri = uri, accessToken = token)
                        val route = snap.discoveredRoutes[uri]
                        val parsedHost = ServerEndpointNormalizer.extractHost(uri)
                        val parsedPort = runCatching { java.net.URI(uri).port.takeIf { p -> p > 0 } }.getOrNull() ?: 8080
                        val fallbackDeviceName = snap.serverTxtMetadata["device_name"]
                            ?: snap.storedDeviceName
                            ?: parsedHost
                        val txtDeviceId = snap.serverTxtMetadata["device_id"].orEmpty()
                        CheckedServerEndpoint(
                            uri = uri,
                            host = route?.host ?: parsedHost,
                            port = route?.port ?: parsedPort,
                            priority = route?.priority ?: DiscoveryRouteParser.fallbackHostPriority(parsedHost),
                            interfaceName = route?.interfaceName.orEmpty(),
                            interfaceType = route?.interfaceType ?: if (!ServerEndpointNormalizer.isLocalServerUri(uri)) "tunnel" else "",
                            deviceId = txtDeviceId,
                            deviceName = fallbackDeviceName,
                            latencyMs = probe.latencyMs,
                            isReachable = probe.isReachable,
                            authVerified = probe.authVerified,
                            errorMessage = probe.errorMessage
                        )
                    }
                }.awaitAll()
            }
            val sorted = sortCheckedEndpoints(probed)
            val activeChecked = sorted.firstOrNull { it.uri.equals(snap.activeServerUri, ignoreCase = true) }
            _state.update { cur ->
                cur.copy(
                    checkedEndpoints = sorted,
                    lastPingError = if (activeChecked != null && (!activeChecked.isReachable || !activeChecked.authVerified)) {
                        activeChecked.errorMessage
                    } else cur.lastPingError
                )
            }
            if (activeChecked?.isReachable == true) {
                refreshServerInfoIfNeeded(activeChecked.uri)
            }
            sorted
        } finally {
            _state.update { it.copy(isCheckingEndpoints = false) }
        }
    }

    /**
     * Triggers an active mDNS re-scan, checks all candidate IPs, and switches to the highest-ranked verified route.
     */
    suspend fun scanAndFailover(): String? {
        _state.update { it.copy(isScanningLan = true) }
        return try {
            refreshDiscoveryAndRoutes()
            delay(900L)
            checkAllEndpoints()
            refreshConnectionRoute()
        } finally {
            _state.update { it.copy(isScanningLan = false) }
        }
    }

    /**
     * Validates reachability and bearer auth on [rawUri] before switching [ServerState.activeServerUri].
     */
    suspend fun switchServerManually(rawUri: String): EndpointProbeResult {
        val normalized = ServerEndpointNormalizer.normalizeServerUri(rawUri)
        if (normalized.isBlank()) {
            return EndpointProbeResult(uri = "", latencyMs = null, isReachable = false, authVerified = false, errorMessage = "Invalid server URL")
        }
        _state.update { it.copy(isSwitchingServer = true) }
        return try {
            val token = currentInMemoryAccessToken()
            val probe = ServerPingHelper.probeEndpoint(uri = normalized, accessToken = token)
            if (probe.isReachable && probe.authVerified) {
                val isLocal = ServerEndpointNormalizer.isLocalServerUri(normalized)
                _state.update { cur ->
                    val nextDiscovered = if (isLocal && normalized !in cur.discoveredLanUris) {
                        cur.discoveredLanUris + normalized
                    } else cur.discoveredLanUris
                    cur.copy(
                        activeServerUri = normalized,
                        savedUri = if (isLocal) normalized else cur.savedUri,
                        discoveredLanUris = nextDiscovered,
                        latencyMs = probe.latencyMs,
                        lastPingError = null,
                        status = if (isLocal) ServerConnectionStatus.ONLINE_LOCAL else ServerConnectionStatus.ONLINE_TUNNEL
                    )
                }
                if (isLocal) {
                    runCatching { dataStoreManager.saveActiveServerUri(normalized) }
                }
                refreshServerInfoIfNeeded(normalized, force = true)
                checkAllEndpoints()
            } else {
                _state.update { it.copy(lastPingError = probe.errorMessage) }
            }
            probe
        } finally {
            _state.update { it.copy(isSwitchingServer = false) }
        }
    }

    private fun refreshServerInfoIfNeeded(uri: String, force: Boolean = false) {
        if (!force && _state.value.serverInfo != null) return
        internalScope.launch(Dispatchers.IO) {
            val info = ServerPingHelper.fetchSystemInfo(uri = uri)
            if (info != null) {
                _state.update { it.copy(serverInfo = info) }
            }
        }
    }

    private fun startDataStoreSync() {
        if (dataStoreSyncJob?.isActive == true) return
        dataStoreSyncJob = internalScope.launch {
            launch {
                dataStoreManager.prioritizedServerUris
                    .distinctUntilChanged()
                    .collectLatest { list ->
                        val normalized = list.mapNotNull {
                            ServerEndpointNormalizer.normalizeServerUri(it).ifBlank { null }
                        }.distinct()
                        hasHydratedFromStore = true
                        _state.update { cur ->
                            cur.copy(
                                prioritizedUris = normalized,
                                activeServerUri = cur.activeServerUri.ifBlank {
                                    normalized.firstOrNull().orEmpty()
                                }
                            )
                        }
                        scheduleImmediateRouteRefresh(debounceMs = 100L)
                    }
            }
            launch {
                dataStoreManager.tunnelServerUri
                    .distinctUntilChanged()
                    .collectLatest { raw ->
                        val normalized = raw?.let {
                            ServerEndpointNormalizer.normalizeServerUri(it, preferHttpsForRemote = true)
                        }.orEmpty()
                        hasHydratedFromStore = true
                        val changed = _state.value.tunnelUri != normalized
                        if (changed) {
                            _state.update { it.copy(tunnelUri = normalized) }
                            scheduleImmediateRouteRefresh(debounceMs = 100L)
                        }
                    }
            }
            launch {
                dataStoreManager.accessToken
                    .distinctUntilChanged()
                    .collectLatest { token ->
                        cachedAccessToken = token
                    }
            }
            launch {
                dataStoreManager.serverUri
                    .distinctUntilChanged()
                    .collectLatest { raw ->
                        val normalized = raw?.let {
                            ServerEndpointNormalizer.normalizeServerUri(it)
                        }.orEmpty()
                        hasHydratedFromStore = true
                        _state.update { cur ->
                            cur.copy(
                                savedUri = normalized,
                                activeServerUri = cur.activeServerUri.ifBlank { normalized }
                            )
                        }
                    }
            }
            launch {
                dataStoreManager.deviceId
                    .distinctUntilChanged()
                    .collectLatest { id ->
                        _state.update { it.copy(storedDeviceId = id.orEmpty()) }
                    }
            }
            launch {
                dataStoreManager.deviceName
                    .distinctUntilChanged()
                    .collectLatest { name ->
                        _state.update { it.copy(storedDeviceName = name.orEmpty()) }
                    }
            }
            launch {
                dataStoreManager.username
                    .distinctUntilChanged()
                    .collectLatest { user ->
                        _state.update { it.copy(storedUsername = user.orEmpty()) }
                    }
            }
        }
    }

    private fun startPeriodicHealthMonitor(scope: CoroutineScope, intervalMs: Long) {
        val effectiveIntervalMs = intervalMs.coerceAtLeast(5_000L)
        periodicJob?.cancel()
        periodicJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val sinceLastMs = System.currentTimeMillis() - lastRouteRefreshCompletedMs
                if (lastRouteRefreshCompletedMs == 0L || sinceLastMs >= effectiveIntervalMs / 2L) {
                    refreshConnectionRoute()
                }
                delay(effectiveIntervalMs)
            }
        }
    }

    private fun scheduleImmediateRouteRefresh(debounceMs: Long = ROUTE_DEBOUNCE_MS) {
        debouncedRefreshJob?.cancel()
        debouncedRefreshJob = internalScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            refreshConnectionRoute()
        }
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        try {
            val cm = connectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val handle = network.networkHandle
                    val networkChanged = lastObservedNetworkHandle != handle
                    lastObservedNetworkHandle = handle
                    lastObservedTransportMask = cm.getNetworkCapabilities(network)?.let(::computeTransportMask) ?: 0
                    if (networkChanged || _state.value.status == ServerConnectionStatus.OFFLINE) {
                        scheduleImmediateRouteRefresh(ROUTE_DEBOUNCE_MS)
                    }
                }

                override fun onLost(network: Network) {
                    if (lastObservedNetworkHandle == network.networkHandle) {
                        lastObservedNetworkHandle = null
                        lastObservedTransportMask = 0
                    }
                    scheduleImmediateRouteRefresh(ROUTE_DEBOUNCE_MS)
                }

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    val handle = network.networkHandle
                    val mask = computeTransportMask(capabilities)
                    val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    val shouldRefresh = shouldTriggerRefreshOnCapabilitiesChange(
                        previousNetworkHandle = lastObservedNetworkHandle,
                        previousTransportMask = lastObservedTransportMask,
                        currentNetworkHandle = handle,
                        currentTransportMask = mask,
                        hasInternet = hasInternet,
                        currentStatus = _state.value.status
                    )
                    if (hasInternet) {
                        lastObservedNetworkHandle = handle
                        lastObservedTransportMask = mask
                    }
                    if (shouldRefresh) {
                        scheduleImmediateRouteRefresh(ROUTE_DEBOUNCE_MS)
                    }
                }
            }
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
            Log.d(TAG, "Registered system default NetworkCallback for LAN <-> Tunnel failover.")
        } catch (e: Throwable) {
            Log.w(TAG, "Could not register ConnectivityManager NetworkCallback", e)
        }
    }

    private fun ensureHydratedOnce() {
        if (hasHydratedFromStore) return
        synchronized(this) {
            if (hasHydratedFromStore) return
            try {
                runBlocking(Dispatchers.IO) {
                    val prioritized = dataStoreManager.prioritizedServerUris.firstOrNull()
                        ?.mapNotNull { ServerEndpointNormalizer.normalizeServerUri(it).ifBlank { null } }
                        ?.distinct()
                        ?: emptyList()
                    val saved = dataStoreManager.serverUri.firstOrNull()
                        ?.let { ServerEndpointNormalizer.normalizeServerUri(it).ifBlank { null } }
                        ?: ""
                    val tunnel = dataStoreManager.tunnelServerUri.firstOrNull()
                        ?.let { ServerEndpointNormalizer.normalizeServerUri(it, preferHttpsForRemote = true).ifBlank { null } }
                        ?: ""
                    val deviceId = dataStoreManager.deviceId.firstOrNull().orEmpty()
                    val deviceName = dataStoreManager.deviceName.firstOrNull().orEmpty()
                    val username = dataStoreManager.username.firstOrNull().orEmpty()
                    cachedAccessToken = TokenManager.getInstance(appContext).accessTokenState.value
                        ?: dataStoreManager.accessToken.firstOrNull()
                    _state.update { cur ->
                        val best = ServerEndpointNormalizer.buildOrderedCandidates(
                            prioritized = prioritized,
                            discovered = cur.discoveredLanUris,
                            saved = saved,
                            tunnel = tunnel
                        ).allOrdered.firstOrNull() ?: ""
                        cur.copy(
                            prioritizedUris = prioritized,
                            savedUri = saved,
                            tunnelUri = tunnel,
                            storedDeviceId = cur.storedDeviceId.ifBlank { deviceId },
                            storedDeviceName = cur.storedDeviceName.ifBlank { deviceName },
                            storedUsername = cur.storedUsername.ifBlank { username },
                            activeServerUri = cur.activeServerUri.ifBlank { best }
                        )
                    }
                    hasHydratedFromStore = true
                }
            } catch (_: Throwable) {
                hasHydratedFromStore = true
            }
        }
    }

    private fun currentInMemoryAccessToken(): String? {
        return TokenManager.getInstance(appContext).accessTokenState.value ?: cachedAccessToken
    }

    private fun currentBestUri(): String {
        val snap = _state.value
        if (snap.activeServerUri.isNotBlank()) return snap.activeServerUri
        return ServerEndpointNormalizer.buildOrderedCandidates(
            prioritized = snap.prioritizedUris,
            discovered = snap.discoveredLanUris,
            saved = snap.savedUri,
            tunnel = snap.tunnelUri
        ).allOrdered.firstOrNull().orEmpty()
    }

    private fun formatHostWithOptionalBrackets(host: String): String {
        val clean = host.substringBefore("%").trim()
        return if (clean.contains(":") && !clean.startsWith("[")) "[$clean]" else clean
    }
}
