package com.codershubinc.aaxion_mob.core.server

import java.util.Locale

/**
 * Classification tiers matching Aaxion server `_aaxion._tcp.local.` `routes` TXT schema.
 * Lower non-negative integer means higher preference; `< 0` means excluded from broadcast.
 */
object DiscoveryPriority {
    const val ETHERNET = 0
    const val WIFI_6GHZ = 1
    const val WIFI_5GHZ = 2
    const val WIFI_24GHZ = 3
    const val WIFI_UNKNOWN = 4
    const val OTHER_LAN = 5
    const val FALLBACK_UNRANKED = 50
    const val DOCKER = -1
    const val LOCAL = -2
}

/**
 * Parsed route tuple from mDNS `routes` TXT record (`<iface>|<ip>|<priority>|<type[:band]>`).
 */
data class ServerDiscoveryRoute(
    val interfaceName: String,
    val address: String,
    val priority: Int,
    val interfaceType: String = ""
) {
    val isBroadcastable: Boolean
        get() = priority >= 0
}

/**
 * Ranked candidate endpoint resolved from mDNS TXT routes and/or OS host address resolution.
 */
data class ResolvedDiscoveryCandidate(
    val uri: String,
    val host: String,
    val port: Int,
    val priority: Int,
    val interfaceName: String = "",
    val interfaceType: String = ""
)

/**
 * Ping probe outcome used for deterministic ranking & failover selection.
 */
data class LocalProbeOutcome(
    val uri: String,
    val latencyMs: Long?,
    val isReachable: Boolean = latencyMs != null
)

/**
 * Pure Kotlin parser and ranker for Aaxion server mDNS `routes` TXT records, virtual/loopback
 * interface filtering, Docker bridge IP exclusion, and Ethernet -> Wi-Fi upgrade/failover.
 */
object DiscoveryRouteParser {

    private val EXCLUDED_INTERFACE_PREFIXES = listOf(
        "docker",
        "br-",
        "veth",
        "tun",
        "tap",
        "wg",
        "tailscale",
        "virbr",
        "vmnet",
        "vboxnet"
    )

    fun cleanHost(rawHost: String): String {
        return rawHost
            .trim()
            .removePrefix("[")
            .removeSuffix("]")
            .substringBefore('%')
            .trim()
            .trimEnd('.')
            .trim()
    }

    fun isExcludedInterfaceName(ifaceName: String): Boolean {
        val lower = ifaceName.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return false
        if (lower == "lo") return true
        return EXCLUDED_INTERFACE_PREFIXES.any { lower.startsWith(it) }
    }

    /**
     * Checks whether [host] belongs to loopback (`127.x`, `localhost`, `::1`), IPv6 link-local
     * (`fe80::`), or Docker/container bridge subnets (`172.17-31.*`).
     */
    fun isDockerOrLocalFallbackHost(host: String): Boolean {
        val clean = cleanHost(host).lowercase(Locale.ROOT)
        if (clean.isEmpty()) return true
        if (clean == "localhost" || clean == "::1" || clean.startsWith("127.")) return true
        if (clean.startsWith("fe80:") || clean.startsWith("169.254.")) return true
        if (clean.startsWith("172.")) {
            val second = clean.split('.').getOrNull(1)?.toIntOrNull()
            // Docker default (172.17.0.0/16) and user-defined Docker bridge pools (172.17..172.31)
            if (second != null && second in 17..31) return true
        }
        return false
    }

    /**
     * Fallback subnet ranker when server `routes` TXT is absent (older server versions).
     */
    fun fallbackHostPriority(host: String): Int {
        val clean = cleanHost(host).lowercase(Locale.ROOT)
        if (clean.isBlank()) return 99
        if (clean == "127.0.0.1" || clean == "localhost" || clean == "::1") return 98
        val parts = clean.split('.')
        val isIpv4 = !clean.contains(':') && parts.size == 4 &&
            parts.all { seg -> seg.toIntOrNull()?.let { it in 0..255 } == true }
        if (isIpv4) {
            return when {
                clean.startsWith("192.168.") -> 10
                clean.startsWith("10.") -> 11
                clean.startsWith("169.254.") -> 85
                clean.startsWith("172.") -> {
                    val second = parts[1].toIntOrNull()
                    if (second != null && second in 16..31) 80 else 12
                }
                else -> 12
            }
        }
        if (clean.contains(':')) {
            return if (clean.startsWith("fe80:")) 95 else 90
        }
        return 99
    }

    /**
     * Parses compact mDNS `routes` TXT string:
     * `routes=eno1|192.168.1.150|0|ethernet,wlp4s0|192.168.1.109|2|wifi:5ghz`
     * (Accepts either with or without leading `routes=` prefix.)
     */
    fun parseRoutesTxt(rawRoutes: String?): List<ServerDiscoveryRoute> {
        if (rawRoutes.isNullOrBlank()) return emptyList()
        val payload = rawRoutes.trim().removePrefix("routes=").trim()
        if (payload.isEmpty()) return emptyList()

        return payload.split(',')
            .mapNotNull { token ->
                val parts = token.trim().split('|')
                if (parts.size < 3) return@mapNotNull null
                val ifaceName = parts[0].trim()
                val addr = cleanHost(parts[1])
                val priority = parts[2].trim().toIntOrNull() ?: return@mapNotNull null
                val ifaceType = parts.getOrNull(3)?.trim().orEmpty()
                if (addr.isBlank()) return@mapNotNull null
                ServerDiscoveryRoute(
                    interfaceName = ifaceName,
                    address = addr,
                    priority = priority,
                    interfaceType = ifaceType
                )
            }
    }

    /**
     * Builds deduplicated, priority-sorted candidates (`0` Ethernet -> `1` 6GHz -> `2` 5GHz -> `3` 2.4GHz)
     * from server [routesTxt] and fallback resolved host addresses [resolvedHosts].
     * Any entry with `priority < 0` (`-1` Docker, `-2` local), excluded interface name, or fallback
     * loopback/Docker-bridge address (`127.0.0.1`, `172.17-31.*`, `fe80::`) is dropped.
     */
    fun selectRankedCandidatesFromMdns(
        routesTxt: String?,
        resolvedHosts: List<String>,
        port: Int
    ): List<ResolvedDiscoveryCandidate> {
        if (port <= 0) return emptyList()

        val allRoutes = parseRoutesTxt(routesTxt)
        val excludedAddrs = allRoutes
            .filter { !it.isBroadcastable || isExcludedInterfaceName(it.interfaceName) }
            .map { cleanHost(it.address).lowercase(Locale.ROOT) }
            .toMutableSet()

        val routeCandidates = allRoutes
            .filter { route ->
                route.isBroadcastable &&
                    !isExcludedInterfaceName(route.interfaceName) &&
                    cleanHost(route.address).lowercase(Locale.ROOT) !in excludedAddrs &&
                    !isDockerOrLocalFallbackHost(route.address)
            }
            .mapNotNull { route ->
                val cleanAddr = cleanHost(route.address)
                val uri = ServerEndpointNormalizer.normalizeServerUri(
                    rawUri = if (cleanAddr.contains(':')) "http://[$cleanAddr]:$port" else "http://$cleanAddr:$port"
                )
                if (uri.isBlank()) null else {
                    ResolvedDiscoveryCandidate(
                        uri = uri,
                        host = cleanAddr,
                        port = port,
                        priority = route.priority,
                        interfaceName = route.interfaceName,
                        interfaceType = route.interfaceType
                    )
                }
            }

        val routeHostsLower = routeCandidates.map { it.host.lowercase(Locale.ROOT) }.toSet()

        val fallbackCandidates = resolvedHosts
            .map(::cleanHost)
            .filter { host ->
                val lower = host.lowercase(Locale.ROOT)
                lower.isNotBlank() &&
                    lower !in excludedAddrs &&
                    lower !in routeHostsLower &&
                    !isDockerOrLocalFallbackHost(host) &&
                    // Ignore bare hostnames (.local) when concrete IP exists
                    (!lower.endsWith(".local") && (host.contains('.') || host.contains(':')))
            }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .mapNotNull { host ->
                val uri = ServerEndpointNormalizer.normalizeServerUri(
                    rawUri = if (host.contains(':')) "http://[$host]:$port" else "http://$host:$port"
                )
                if (uri.isBlank()) null else {
                    ResolvedDiscoveryCandidate(
                        uri = uri,
                        host = host,
                        port = port,
                        priority = fallbackHostPriority(host),
                        interfaceName = "",
                        interfaceType = ""
                    )
                }
            }

        return (routeCandidates + fallbackCandidates)
            .distinctBy { it.uri }
            .sortedWith(
                compareBy<ResolvedDiscoveryCandidate>(
                    { it.priority },
                    { fallbackHostPriority(it.host) },
                    { it.uri }
                )
            )
    }

    /**
     * Selects the highest-ranked reachable local endpoint:
     * 1. Explicit user-pinned order in [pinnedUris] (if any)
     * 2. Server-advertised interface priority (`0` Ethernet -> `1` 6GHz -> `2` 5GHz -> `3` 2.4GHz)
     * 3. Lowest measured ping latency (`latencyMs`)
     */
    fun selectBestReachableLocal(
        probes: List<LocalProbeOutcome>,
        pinnedUris: List<String>,
        discoveredRoutes: Map<String, ResolvedDiscoveryCandidate>
    ): LocalProbeOutcome? {
        val reachable = probes.filter { it.isReachable }
        if (reachable.isEmpty()) return null

        val pinnedIndexMap = pinnedUris.withIndex().associate { (i, uri) -> uri to i }
        return reachable.minWithOrNull(
            compareBy<LocalProbeOutcome>(
                { outcome -> pinnedIndexMap[outcome.uri] ?: Int.MAX_VALUE },
                { outcome ->
                    discoveredRoutes[outcome.uri]?.priority ?: DiscoveryPriority.FALLBACK_UNRANKED
                },
                { outcome -> fallbackHostPriority(ServerEndpointNormalizer.extractHost(outcome.uri)) },
                { outcome -> outcome.latencyMs ?: Long.MAX_VALUE }
            )
        )
    }
}
