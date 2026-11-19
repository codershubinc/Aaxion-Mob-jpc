package com.codershubinc.aaxion_mob.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * State representing connection status to the Aaxion server.
 */
enum class ConnectionStatus {
    ONLINE_LOCAL,
    ONLINE_TUNNEL,
    OFFLINE,
    CHECKING
}

/**
 * Centralized manager coordinating server discovery, connection health checks,
 * latency monitoring, and smart LAN/Tunnel route failover.
 */
class NetworkManager private constructor(private val context: Context) {

    private val dataStoreManager = DataStoreManager(context)
    private val routeMutex = Mutex()
    private var periodicPingJob: Job? = null
    private var serverDiscovery: ServerDiscovery? = null

    private val connectivityManager: ConnectivityManager? by lazy {
        try {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        } catch (_: Throwable) {
            null
        }
    }
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val _activeServerUri = MutableStateFlow("")
    val activeServerUri: StateFlow<String> = _activeServerUri.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.OFFLINE)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _currentLatencyMs = MutableStateFlow<Long?>(null)
    val currentLatencyMs: StateFlow<Long?> = _currentLatencyMs.asStateFlow()

    private val _discoveredLanUris = MutableStateFlow<List<String>>(emptyList())
    val discoveredLanUris: StateFlow<List<String>> = _discoveredLanUris.asStateFlow()

    companion object {
        private const val TAG = "NetworkManager"
        const val DEFAULT_PING_INTERVAL_MS = 30_000L // 30 seconds

        @Volatile
        private var instance: NetworkManager? = null

        fun getInstance(context: Context): NetworkManager {
            return instance ?: synchronized(this) {
                instance ?: NetworkManager(context.applicationContext).also {
                    instance = it
                    HttpClientFactory.initialize(context.applicationContext)
                }
            }
        }

        /**
         * Robust host extraction supporting IPv4, IPv6, localhost, and hostnames with/without ports.
         * Safe on standard JVM without requiring android.net.Uri.
         */
        fun extractHost(uri: String): String {
            val withoutScheme = if (uri.contains("://")) uri.substringAfter("://") else uri
            val withoutPath = withoutScheme.substringBefore("/").substringBefore("?")
            return if (withoutPath.startsWith("[")) {
                // IPv6 bracketed host
                withoutPath.substringBefore("]") + "]"
            } else {
                withoutPath.substringBefore(":")
            }
        }

        /**
         * Determines whether [uri] points to a private local subnet, loopback, or LAN IP.
         */
        fun isLocalConnection(uri: String): Boolean {
            if (uri.isBlank()) return false
            val host = extractHost(uri).trim().lowercase()
            if (host == "localhost" || host == "127.0.0.1") return true
            if (host.startsWith("192.168.")) return true
            if (host.startsWith("10.")) return true
            if (host.startsWith("172.")) {
                val parts = host.split(".")
                if (parts.size >= 2) {
                    val second = parts[1].toIntOrNull()
                    if (second != null && second in 16..31) return true
                }
            }
            return false
        }
    }

    fun isLocalConnection(uri: String = _activeServerUri.value): Boolean =
        Companion.isLocalConnection(uri)

    fun addDiscoveredUri(uri: String) {
        if (uri.isBlank()) return
        val current = _discoveredLanUris.value
        if (!current.contains(uri)) {
            _discoveredLanUris.value = current + uri
            Log.d(TAG, "Added discovered LAN URI: $uri (Total: ${_discoveredLanUris.value.size})")
        }
    }

    fun setActiveServerUri(uri: String) {
        _activeServerUri.value = uri
    }

    fun startDiscovery() {
        if (serverDiscovery == null) {
            try {
                serverDiscovery = ServerDiscovery(context) { host, port ->
                    val uri = "http://$host:$port"
                    addDiscoveredUri(uri)
                }
                serverDiscovery?.startDiscovery()
                Log.d(TAG, "Started NSD ServerDiscovery")
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to start ServerDiscovery", e)
            }
        }
    }

    fun stopDiscovery() {
        try {
            serverDiscovery?.stopDiscovery()
            serverDiscovery = null
            Log.d(TAG, "Stopped NSD ServerDiscovery")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to stop ServerDiscovery", e)
        }
    }

    /**
     * Evaluates candidate server URIs in priority order:
     * 1. Prioritized URIs from DataStore
     * 2. Discovered LAN URIs
     * 3. Saved Server URI
     * 4. Cloudflare / Tunnel URI
     *
     * Automatically fails over from local LAN to remote tunnel if local is unreachable.
     */
    suspend fun refreshConnectionRoute(): String? = routeMutex.withLock {
        _connectionStatus.value = ConnectionStatus.CHECKING

        val prioritized = dataStoreManager.prioritizedServerUris.firstOrNull() ?: emptyList()
        val discovered = _discoveredLanUris.value
        val saved = dataStoreManager.serverUri.firstOrNull()
        val tunnel = dataStoreManager.tunnelServerUri.firstOrNull()

        // 1. Gather and ping local candidates first
        val localCandidates = (prioritized + discovered + listOfNotNull(saved.takeIf { !it.isNullOrBlank() }))
            .filter { it.isNotBlank() && isLocalConnection(it) }
            .distinct()

        for (uri in localCandidates) {
            val latency = ServerPingHelper.pingServer(uri = uri)
            if (latency != null) {
                _activeServerUri.value = uri
                _currentLatencyMs.value = latency
                _connectionStatus.value = ConnectionStatus.ONLINE_LOCAL
                Log.i(TAG, "Connected to local server at $uri (${latency}ms)")
                return uri
            }
        }

        // 2. Local connection unavailable; evaluate remote/tunnel endpoint
        if (!tunnel.isNullOrBlank()) {
            val latency = ServerPingHelper.pingServer(uri = tunnel)
            if (latency != null) {
                _activeServerUri.value = tunnel
                _currentLatencyMs.value = latency
                _connectionStatus.value = ConnectionStatus.ONLINE_TUNNEL
                Log.i(TAG, "Failed over to tunnel server at $tunnel (${latency}ms)")
                return tunnel
            }
        }

        // 3. Fallback to any remaining non-local candidates (e.g. custom public domain in prioritized)
        val remoteCandidates = (prioritized + listOfNotNull(saved.takeIf { !it.isNullOrBlank() }))
            .filter { it.isNotBlank() && !isLocalConnection(it) && it != tunnel }
            .distinct()

        for (uri in remoteCandidates) {
            val latency = ServerPingHelper.pingServer(uri = uri)
            if (latency != null) {
                _activeServerUri.value = uri
                _currentLatencyMs.value = latency
                _connectionStatus.value = ConnectionStatus.ONLINE_TUNNEL
                Log.i(TAG, "Connected to remote server at $uri (${latency}ms)")
                return uri
            }
        }

        // All candidates offline
        _currentLatencyMs.value = null
        _connectionStatus.value = ConnectionStatus.OFFLINE
        Log.w(TAG, "All candidate server endpoints are offline.")
        return null
    }

    /**
     * Starts periodic ping monitoring and registers a system network callback
     * to trigger immediate zero-latency route failover on Wi-Fi/Cellular transitions.
     */
    fun startMonitoring(scope: CoroutineScope, intervalMs: Long = DEFAULT_PING_INTERVAL_MS) {
        registerNetworkCallback(scope)
        periodicPingJob?.cancel()
        periodicPingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                refreshConnectionRoute()
                delay(intervalMs)
            }
        }
    }

    private fun registerNetworkCallback(scope: CoroutineScope) {
        if (networkCallback != null) return
        try {
            val cm = connectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    Log.d(TAG, "Network became available. Triggering immediate route refresh.")
                    scope.launch(Dispatchers.IO) { refreshConnectionRoute() }
                }

                override fun onLost(network: Network) {
                    Log.d(TAG, "Network lost. Triggering immediate route refresh/failover.")
                    scope.launch(Dispatchers.IO) { refreshConnectionRoute() }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        scope.launch(Dispatchers.IO) { refreshConnectionRoute() }
                    }
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
            Log.d(TAG, "Registered system NetworkCallback for zero-latency failover.")
        } catch (e: Throwable) {
            Log.w(TAG, "Could not register ConnectivityManager NetworkCallback", e)
        }
    }

    fun stopMonitoring() {
        periodicPingJob?.cancel()
        periodicPingJob = null
        networkCallback?.let { callback ->
            try {
                connectivityManager?.unregisterNetworkCallback(callback)
            } catch (_: Throwable) {}
            networkCallback = null
        }
    }
}
