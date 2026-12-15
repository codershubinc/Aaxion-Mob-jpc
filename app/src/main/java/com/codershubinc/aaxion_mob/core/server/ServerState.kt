package com.codershubinc.aaxion_mob.core.server

import com.codershubinc.aaxion_mob.core.model.SystemInfoResponse

/**
 * Connectivity route state for the Aaxion server.
 */
enum class ServerConnectionStatus {
    ONLINE_LOCAL,
    ONLINE_TUNNEL,
    OFFLINE,
    CHECKING
}

/**
 * Immutable snapshot of the global server routing, discovery, and health state.
 */
data class ServerState(
    val activeServerUri: String = "",
    val status: ServerConnectionStatus = ServerConnectionStatus.OFFLINE,
    val latencyMs: Long? = null,
    val discoveredLanUris: List<String> = emptyList(),
    val discoveredRoutes: Map<String, ResolvedDiscoveryCandidate> = emptyMap(),
    val prioritizedUris: List<String> = emptyList(),
    val tunnelUri: String = "",
    val savedUri: String = "",
    val storedDeviceId: String = "",
    val storedDeviceName: String = "",
    val storedUsername: String = "",
    val serverTxtMetadata: Map<String, String> = emptyMap(),
    val serverInfo: SystemInfoResponse? = null,
    val checkedEndpoints: List<CheckedServerEndpoint> = emptyList(),
    val lastPingError: String? = null,
    val isPinging: Boolean = false,
    val isCheckingEndpoints: Boolean = false,
    val isScanningLan: Boolean = false,
    val isSwitchingServer: Boolean = false
) {
    val activeInterfaceType: String
        get() = discoveredRoutes[activeServerUri]?.interfaceType.orEmpty()

    val activeInterfacePriority: Int?
        get() = discoveredRoutes[activeServerUri]?.priority

    val isLocalConnection: Boolean
        get() = when (status) {
            ServerConnectionStatus.ONLINE_LOCAL -> true
            ServerConnectionStatus.ONLINE_TUNNEL -> false
            ServerConnectionStatus.OFFLINE,
            ServerConnectionStatus.CHECKING -> ServerEndpointNormalizer.isLocalServerUri(activeServerUri)
        }

    val isOnline: Boolean?
        get() = when (status) {
            ServerConnectionStatus.ONLINE_LOCAL,
            ServerConnectionStatus.ONLINE_TUNNEL -> true
            ServerConnectionStatus.OFFLINE -> false
            ServerConnectionStatus.CHECKING -> null
        }
}

/**
 * Result of comparing stored authenticated `device_id` with mDNS-discovered `device_id`.
 */
enum class ServerIdVerificationStatus(val label: String) {
    VERIFIED("ID VERIFIED"),
    MISMATCH("ID MISMATCH"),
    SAVED("ID SAVED"),
    NO_ID("NO ID")
}

/**
 * Ranked candidate endpoint probed for reachability and bearer authentication verification.
 */
data class CheckedServerEndpoint(
    val uri: String,
    val host: String,
    val port: Int,
    val priority: Int = DiscoveryPriority.FALLBACK_UNRANKED,
    val interfaceName: String = "",
    val interfaceType: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val latencyMs: Long? = null,
    val isReachable: Boolean = false,
    val authVerified: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Compares stored authenticated [storedDeviceId] against mDNS-discovered [discoveredDeviceId].
 */
fun verifyServerDeviceId(
    storedDeviceId: String?,
    discoveredDeviceId: String?
): ServerIdVerificationStatus {
    val stored = storedDeviceId?.trim().orEmpty()
    val discovered = discoveredDeviceId?.trim().orEmpty()
    return when {
        stored.isNotBlank() && discovered.isNotBlank() && stored == discovered -> ServerIdVerificationStatus.VERIFIED
        stored.isNotBlank() && discovered.isNotBlank() && stored != discovered -> ServerIdVerificationStatus.MISMATCH
        stored.isNotBlank() -> ServerIdVerificationStatus.SAVED
        else -> ServerIdVerificationStatus.NO_ID
    }
}

/**
 * Sorts checked endpoints fastest verified-working first, then auth-fail reachable, then offline.
 */
fun sortCheckedEndpoints(endpoints: List<CheckedServerEndpoint>): List<CheckedServerEndpoint> {
    return endpoints.sortedWith(
        compareBy<CheckedServerEndpoint>(
            { !(it.isReachable && it.authVerified) },
            { !it.isReachable },
            { it.priority },
            { it.latencyMs ?: Long.MAX_VALUE },
            { it.uri }
        )
    )
}
