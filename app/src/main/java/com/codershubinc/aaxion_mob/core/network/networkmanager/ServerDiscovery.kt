package com.codershubinc.aaxion_mob.core.network.networkmanager

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.codershubinc.aaxion_mob.core.server.DiscoveryRouteParser
import com.codershubinc.aaxion_mob.core.server.LocalProbeOutcome
import com.codershubinc.aaxion_mob.core.server.ResolvedDiscoveryCandidate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.InetAddress

class ServerDiscovery(
    context: Context,
    private val onServerFound: (ip: String, port: Int) -> Unit,
    private val onServerLost: ((ip: String, port: Int) -> Unit)? = null,
    private val onRoutesResolved: ((candidates: List<ResolvedDiscoveryCandidate>, deviceId: String, deviceName: String) -> Unit)? = null,
    private val onTxtMetadataResolved: ((Map<String, String>) -> Unit)? = null
) {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val serviceType = "_aaxion._tcp"
    private var isDiscoveryStarted = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var probeScope: CoroutineScope? = null

    private val discoveryListener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) {
            Log.d("ServerDiscovery", "Service discovery started")
        }

        override fun onServiceFound(service: NsdServiceInfo) {
            Log.d("ServerDiscovery", "Service discovery success: $service")
            // NsdManager might return serviceType with a dot at the end, or prefixed with a dot
            if (service.serviceType.contains(serviceType)) {
                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        Log.e("ServerDiscovery", "Resolve failed: Error code: $errorCode")
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        Log.d("ServerDiscovery", "Resolve Succeeded. $serviceInfo")
                        val port = serviceInfo.port
                        if (port <= 0) return

                        val attrs = runCatching { serviceInfo.attributes }.getOrDefault(emptyMap())
                        val txtMetadata = buildMap {
                            attrs.forEach { (k, v) ->
                                val decoded = v?.toString(Charsets.UTF_8)?.trim()
                                if (!decoded.isNullOrEmpty()) {
                                    put(k, decoded)
                                }
                            }
                        }
                        val routesTxt = txtMetadata["routes"]
                        val deviceId = txtMetadata["device_id"].orEmpty()
                        val deviceName = txtMetadata["device_name"].orEmpty()
                        val hostname = runCatching { serviceInfo.host?.hostName }.getOrNull()
                        val primaryHost = runCatching { serviceInfo.host?.hostAddress }.getOrNull()

                        val activeScope = probeScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO).also {
                            probeScope = it
                        }
                        activeScope.launch {
                            val resolvedAddresses = buildList {
                                if (!hostname.isNullOrBlank()) {
                                    val allByName = runCatching { InetAddress.getAllByName(hostname).toList() }
                                        .getOrDefault(emptyList())
                                    allByName
                                        .filterIsInstance<Inet4Address>()
                                        .mapNotNull { it.hostAddress }
                                        .forEach(::add)
                                    allByName
                                        .filterNot { it is Inet4Address }
                                        .mapNotNull { it.hostAddress }
                                        .forEach(::add)
                                }
                                if (!primaryHost.isNullOrBlank()) {
                                    add(primaryHost)
                                }
                            }

                            val rankedCandidates = DiscoveryRouteParser.selectRankedCandidatesFromMdns(
                                routesTxt = routesTxt,
                                resolvedHosts = resolvedAddresses,
                                port = port
                            )
                            if (rankedCandidates.isEmpty()) {
                                Log.w("ServerDiscovery", "No broadcastable LAN routes in mDNS resolve (routes=$routesTxt)")
                                return@launch
                            }

                            val probeOutcomes = coroutineScope {
                                rankedCandidates.map { candidate ->
                                    async(Dispatchers.IO) {
                                        val latency = ServerPingHelper.pingServer(uri = candidate.uri)
                                        LocalProbeOutcome(uri = candidate.uri, latencyMs = latency)
                                    }
                                }.awaitAll()
                            }
                            val bestReachable = DiscoveryRouteParser.selectBestReachableLocal(
                                probes = probeOutcomes,
                                pinnedUris = emptyList(),
                                discoveredRoutes = rankedCandidates.associateBy { it.uri }
                            )
                            val selected = bestReachable?.let { outcome ->
                                rankedCandidates.firstOrNull { it.uri == outcome.uri }
                            } ?: rankedCandidates.first()

                            val formattedHost = if (selected.host.contains(":")) "[${selected.host}]" else selected.host
                            mainHandler.post {
                                if (txtMetadata.isNotEmpty()) {
                                    onTxtMetadataResolved?.invoke(txtMetadata)
                                }
                                onRoutesResolved?.invoke(rankedCandidates, deviceId, deviceName)
                                onServerFound(formattedHost, selected.port)
                            }
                        }
                    }
                })
            }
        }

        override fun onServiceLost(service: NsdServiceInfo) {
            Log.w("ServerDiscovery", "Service lost: $service")
            val lostHost = service.host?.hostAddress?.substringBefore("%")
            val lostPort = service.port
            if (!lostHost.isNullOrBlank() && lostPort > 0) {
                val formatted = if (lostHost.contains(":")) "[$lostHost]" else lostHost
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onServerLost?.invoke(formatted, lostPort)
                }
            }
        }

        override fun onDiscoveryStopped(serviceType: String) {
            Log.i("ServerDiscovery", "Discovery stopped: $serviceType")
        }

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            Log.e("ServerDiscovery", "Discovery failed: Error code: $errorCode")
            stopDiscovery()
        }

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
            Log.e("ServerDiscovery", "Stop discovery failed: Error code: $errorCode")
            nsdManager.stopServiceDiscovery(this)
        }
    }

    fun startDiscovery() {
        if (!isDiscoveryStarted) {
            try {
                probeScope?.cancel()
                probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
                isDiscoveryStarted = true
            } catch (e: Exception) {
                Log.e("ServerDiscovery", "Failed to start discovery", e)
            }
        }
    }

    fun stopDiscovery() {
        if (isDiscoveryStarted) {
            try {
                nsdManager.stopServiceDiscovery(discoveryListener)
            } catch (e: Exception) {
                Log.e("ServerDiscovery", "Failed to stop discovery", e)
            }
            isDiscoveryStarted = false
        }
        probeScope?.cancel()
        probeScope = null
    }
}
