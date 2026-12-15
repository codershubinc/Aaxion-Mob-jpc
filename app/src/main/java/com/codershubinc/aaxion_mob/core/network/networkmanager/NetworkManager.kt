package com.codershubinc.aaxion_mob.core.network.networkmanager

import android.content.Context
import com.codershubinc.aaxion_mob.core.server.ServerConnectionStatus
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * State representing connection status to the Aaxion server.
 */
enum class ConnectionStatus {
    ONLINE_LOCAL,
    ONLINE_TUNNEL,
    OFFLINE,
    CHECKING;

    companion object {
        internal fun fromServerStatus(status: ServerConnectionStatus): ConnectionStatus = when (status) {
            ServerConnectionStatus.ONLINE_LOCAL -> ONLINE_LOCAL
            ServerConnectionStatus.ONLINE_TUNNEL -> ONLINE_TUNNEL
            ServerConnectionStatus.OFFLINE -> OFFLINE
            ServerConnectionStatus.CHECKING -> CHECKING
        }
    }
}

/**
 * Backward-compatible facade delegating server routing, discovery, and health monitoring
 * to [ServerHandler] in `core/server/`.
 */
class NetworkManager private constructor(context: Context) {

    private val serverHandler = ServerHandler.initialize(context)
    private val facadeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val activeServerUri: StateFlow<String> = serverHandler.state
        .map { it.activeServerUri }
        .stateIn(facadeScope, SharingStarted.Eagerly, serverHandler.state.value.activeServerUri)

    val connectionStatus: StateFlow<ConnectionStatus> = serverHandler.state
        .map { ConnectionStatus.fromServerStatus(it.status) }
        .stateIn(facadeScope, SharingStarted.Eagerly, ConnectionStatus.fromServerStatus(serverHandler.state.value.status))

    val currentLatencyMs: StateFlow<Long?> = serverHandler.state
        .map { it.latencyMs }
        .stateIn(facadeScope, SharingStarted.Eagerly, serverHandler.state.value.latencyMs)

    val discoveredLanUris: StateFlow<List<String>> = serverHandler.state
        .map { it.discoveredLanUris }
        .stateIn(facadeScope, SharingStarted.Eagerly, serverHandler.state.value.discoveredLanUris)

    companion object {
        const val DEFAULT_PING_INTERVAL_MS = ServerHandler.DEFAULT_PING_INTERVAL_MS

        @Volatile
        private var instance: NetworkManager? = null

        fun getInstance(context: Context): NetworkManager {
            return instance ?: synchronized(this) {
                instance ?: NetworkManager(context.applicationContext).also {
                    instance = it
                }
            }
        }

        fun extractHost(uri: String): String = ServerEndpointNormalizer.extractHost(uri)

        fun isLocalConnection(uri: String): Boolean = ServerEndpointNormalizer.isLocalServerUri(uri)
    }

    fun isLocalConnection(uri: String = activeServerUri.value): Boolean =
        Companion.isLocalConnection(uri)

    fun addDiscoveredUri(uri: String) = serverHandler.addDiscoveredUri(uri)

    fun setActiveServerUri(uri: String) = serverHandler.setActiveServerUri(uri)

    fun startDiscovery() = serverHandler.startDiscovery()

    fun stopDiscovery() = serverHandler.stopDiscovery()

    suspend fun refreshConnectionRoute(): String? = serverHandler.refreshConnectionRoute()

    fun startMonitoring(scope: CoroutineScope, intervalMs: Long = DEFAULT_PING_INTERVAL_MS) {
        serverHandler.start(scope, intervalMs)
    }

    fun stopMonitoring() = serverHandler.stop()
}
