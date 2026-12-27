package com.codershubinc.aaxion_mob.core.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerHandlerTest {

    @Test
    fun testNormalizeServerUriHandlesSchemesPortsIpv6AndWhitespace() {
        assertEquals(
            "http://192.168.1.50:8080",
            ServerEndpointNormalizer.normalizeServerUri(" 192.168.1.50 ")
        )
        assertEquals(
            "http://192.168.1.50:9090",
            ServerEndpointNormalizer.normalizeServerUri("192.168.1.50:9090/")
        )
        assertEquals(
            "http://192.168.1.50:8080",
            ServerEndpointNormalizer.normalizeServerUri("HTTP://192.168.1.50:8080///")
        )
        assertEquals(
            "https://mybox.trycloudflare.com",
            ServerEndpointNormalizer.normalizeServerUri(
                rawUri = "mybox.trycloudflare.com/",
                preferHttpsForRemote = true
            )
        )
        assertEquals(
            "http://[fe80::1]:8080",
            ServerEndpointNormalizer.normalizeServerUri("fe80::1%wlan0")
        )
        assertEquals(
            "http://[2001:db8::1]:9000",
            ServerEndpointNormalizer.normalizeServerUri("http://[2001:db8::1]:9000/")
        )
        assertEquals("", ServerEndpointNormalizer.normalizeServerUri(""))
        assertEquals("", ServerEndpointNormalizer.normalizeServerUri("ftp://192.168.1.1:21"))
    }

    @Test
    fun testIsLocalServerUriCoversSubnetsLoopbackMdnsAndIpv6() {
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://192.168.1.100:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://10.0.0.5:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://172.16.4.12:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://172.31.255.254:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://localhost:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://127.0.0.1:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://aaxion-nas.local:8080"))
        assertTrue(ServerEndpointNormalizer.isLocalServerUri("http://[fe80::1]:8080"))

        assertFalse(ServerEndpointNormalizer.isLocalServerUri("https://aaxion.trycloudflare.com"))
        assertFalse(ServerEndpointNormalizer.isLocalServerUri("http://172.32.0.1:8080"))
        assertFalse(ServerEndpointNormalizer.isLocalServerUri("http://8.8.8.8:8080"))
        assertFalse(ServerEndpointNormalizer.isLocalServerUri(""))
    }

    @Test
    fun testBuildOrderedCandidatesDeduplicatesAndPrioritizesLanBeforeTunnel() {
        val candidates = ServerEndpointNormalizer.buildOrderedCandidates(
            prioritized = listOf("http://192.168.1.10:8080/", "https://custom.example.com"),
            discovered = listOf("HTTP://192.168.1.10:8080", "http://192.168.1.25:8080"),
            saved = "http://192.168.1.25:8080/",
            tunnel = "aaxion-tunnel.trycloudflare.com/"
        )

        assertEquals(
            listOf("http://192.168.1.10:8080", "http://192.168.1.25:8080"),
            candidates.localCandidates
        )
        assertEquals("https://aaxion-tunnel.trycloudflare.com", candidates.tunnelCandidate)
        assertEquals(listOf("https://custom.example.com"), candidates.remoteCandidates)
        assertEquals(
            listOf(
                "http://192.168.1.10:8080",
                "http://192.168.1.25:8080",
                "https://aaxion-tunnel.trycloudflare.com",
                "https://custom.example.com"
            ),
            candidates.allOrdered
        )
    }

    @Test
    fun testRewriteServerUrlUpdatesStaleOriginWhilePreservingExternalAndLocalFileUris() {
        val tunnelBase = "https://aaxion-demo.trycloudflare.com"

        assertEquals(
            "https://aaxion-demo.trycloudflare.com/api/v1/music/stream?id=42&tkn=abc",
            ServerEndpointNormalizer.rewriteServerUrl(
                url = "http://192.168.1.150:8080/api/v1/music/stream?id=42&tkn=abc",
                activeServerUri = tunnelBase
            )
        )
        assertEquals(
            "https://aaxion-demo.trycloudflare.com/api/v1/files/view?dir=/Movies",
            ServerEndpointNormalizer.rewriteServerUrl(
                url = "/api/v1/files/view?dir=/Movies",
                activeServerUri = tunnelBase
            )
        )
        // Must preserve local offline files and external poster/OMDb URLs untouched
        val offlineUri = "file:///data/user/0/com.codershubinc.aaxion_mob/files/offline_music/song.flac"
        assertEquals(offlineUri, ServerEndpointNormalizer.rewriteServerUrl(offlineUri, tunnelBase))

        val omdbPoster = "https://m.media-amazon.com/images/M/poster.jpg"
        assertEquals(omdbPoster, ServerEndpointNormalizer.rewriteServerUrl(omdbPoster, tunnelBase))
    }

    @Test
    fun testGlobalLookupFallsBackSafelyWhenUninitializedOnJvm() {
        assertEquals(
            "http://192.168.1.77:8080",
            ServerHandler.getServerUri(fallback = "192.168.1.77/")
        )
        assertEquals(
            "http://192.168.1.77:8080",
            ServerHandler.resolveForRequest("http://192.168.1.77:8080/")
        )
        assertNull(ServerHandler.getServerUriOrNull(" "))
    }

    @Test
    fun testServerStateComputedPropertiesReflectConnectionMode() {
        val local = ServerState(
            activeServerUri = "http://192.168.1.10:8080",
            status = ServerConnectionStatus.ONLINE_LOCAL,
            latencyMs = 4L
        )
        assertTrue(local.isLocalConnection)
        assertEquals(true, local.isOnline)

        val tunnel = ServerState(
            activeServerUri = "https://t.trycloudflare.com",
            status = ServerConnectionStatus.ONLINE_TUNNEL,
            latencyMs = 45L
        )
        assertFalse(tunnel.isLocalConnection)
        assertEquals(true, tunnel.isOnline)

        val checking = ServerState(status = ServerConnectionStatus.CHECKING)
        assertNull(checking.isOnline)

        val offline = ServerState(
            activeServerUri = "http://192.168.1.10:8080",
            status = ServerConnectionStatus.OFFLINE
        )
        assertTrue(offline.isLocalConnection)
        assertEquals(false, offline.isOnline)
    }

    @Test
    fun testParseRoutesTxtExtractsInterfacesAndPriorities() {
        val rawTxt = "routes=wlp4s0|192.168.1.109|2|wifi:5ghz," +
            "eno1|192.168.1.150|0|ethernet," +
            "wlp5s0|192.168.1.120|1|wifi:6ghz," +
            "wlp6s0|192.168.1.130|3|wifi:2.4ghz," +
            "docker0|172.17.0.1|-1|docker," +
            "lo|127.0.0.1|-2|local"

        val parsed = DiscoveryRouteParser.parseRoutesTxt(rawTxt)
        assertEquals(6, parsed.size)
        assertEquals("wlp4s0", parsed[0].interfaceName)
        assertEquals("192.168.1.109", parsed[0].address)
        assertEquals(DiscoveryPriority.WIFI_5GHZ, parsed[0].priority)
        assertEquals("wifi:5ghz", parsed[0].interfaceType)
        assertTrue(parsed[0].isBroadcastable)

        assertFalse(parsed[4].isBroadcastable)
        assertEquals(DiscoveryPriority.DOCKER, parsed[4].priority)
        assertFalse(parsed[5].isBroadcastable)
        assertEquals(DiscoveryPriority.LOCAL, parsed[5].priority)
    }

    @Test
    fun testSelectRankedCandidatesExcludesNegativePrioritiesAndDockerBridges() {
        val rawTxt = "wlp6s0|192.168.1.130|3|wifi:2.4ghz," +
            "docker0|172.17.0.1|-1|docker," +
            "br-abc|172.24.0.1|-1|docker," +
            "lo|127.0.0.1|-2|local," +
            "wlp4s0|192.168.1.109|2|wifi:5ghz," +
            "wlp5s0|192.168.1.120|1|wifi:6ghz," +
            "eno1|192.168.1.150|0|ethernet"

        // Even if NsdManager resolved fallback hosts start with Docker or loopback IPs, they must be dropped
        val fallbackHosts = listOf(
            "127.0.0.1",
            "172.17.0.1",
            "172.18.0.1",
            "::1",
            "fe80::1%wlan0",
            "192.168.1.109",
            "192.168.1.199"
        )

        val candidates = DiscoveryRouteParser.selectRankedCandidatesFromMdns(
            routesTxt = rawTxt,
            resolvedHosts = fallbackHosts,
            port = 8080
        )

        assertEquals(
            listOf(
                "http://192.168.1.150:8080",
                "http://192.168.1.120:8080",
                "http://192.168.1.109:8080",
                "http://192.168.1.130:8080",
                "http://192.168.1.199:8080"
            ),
            candidates.map { it.uri }
        )
        assertEquals(DiscoveryPriority.ETHERNET, candidates[0].priority)
        assertEquals("ethernet", candidates[0].interfaceType)
        assertEquals(DiscoveryPriority.WIFI_6GHZ, candidates[1].priority)
        assertEquals(DiscoveryPriority.WIFI_5GHZ, candidates[2].priority)
        assertEquals(DiscoveryPriority.WIFI_24GHZ, candidates[3].priority)
        assertEquals(DiscoveryRouteParser.fallbackHostPriority("192.168.1.199"), candidates[4].priority)
    }

    @Test
    fun testSelectBestReachableLocalPrefersEthernetOverWifiAndFallsBackCleanly() {
        val routes = listOf(
            ResolvedDiscoveryCandidate("http://192.168.1.150:8080", "192.168.1.150", 8080, DiscoveryPriority.ETHERNET, "eno1", "ethernet"),
            ResolvedDiscoveryCandidate("http://192.168.1.120:8080", "192.168.1.120", 8080, DiscoveryPriority.WIFI_6GHZ, "wlp5s0", "wifi:6ghz"),
            ResolvedDiscoveryCandidate("http://192.168.1.109:8080", "192.168.1.109", 8080, DiscoveryPriority.WIFI_5GHZ, "wlp4s0", "wifi:5ghz"),
            ResolvedDiscoveryCandidate("http://192.168.1.130:8080", "192.168.1.130", 8080, DiscoveryPriority.WIFI_24GHZ, "wlp6s0", "wifi:2.4ghz")
        ).associateBy { it.uri }

        // Ethernet (priority 0) must beat Wi-Fi even if 5GHz/6GHz had slightly lower ping sample
        val ethAndWifiUp = listOf(
            LocalProbeOutcome("http://192.168.1.130:8080", latencyMs = 3L),
            LocalProbeOutcome("http://192.168.1.109:8080", latencyMs = 2L),
            LocalProbeOutcome("http://192.168.1.120:8080", latencyMs = 2L),
            LocalProbeOutcome("http://192.168.1.150:8080", latencyMs = 5L)
        )
        assertEquals(
            "http://192.168.1.150:8080",
            DiscoveryRouteParser.selectBestReachableLocal(ethAndWifiUp, emptyList(), routes)?.uri
        )

        // When Ethernet is offline, 6GHz (1) beats 5GHz (2) and 2.4GHz (3)
        val ethOffline = listOf(
            LocalProbeOutcome("http://192.168.1.150:8080", latencyMs = null),
            LocalProbeOutcome("http://192.168.1.130:8080", latencyMs = 3L),
            LocalProbeOutcome("http://192.168.1.109:8080", latencyMs = 2L),
            LocalProbeOutcome("http://192.168.1.120:8080", latencyMs = 4L)
        )
        assertEquals(
            "http://192.168.1.120:8080",
            DiscoveryRouteParser.selectBestReachableLocal(ethOffline, emptyList(), routes)?.uri
        )

        // When only 5GHz and 2.4GHz are up, 5GHz (2) beats 2.4GHz (3)
        val only5And24Up = listOf(
            LocalProbeOutcome("http://192.168.1.150:8080", latencyMs = null),
            LocalProbeOutcome("http://192.168.1.120:8080", latencyMs = null),
            LocalProbeOutcome("http://192.168.1.130:8080", latencyMs = 2L),
            LocalProbeOutcome("http://192.168.1.109:8080", latencyMs = 6L)
        )
        assertEquals(
            "http://192.168.1.109:8080",
            DiscoveryRouteParser.selectBestReachableLocal(only5And24Up, emptyList(), routes)?.uri
        )

        // User-pinned URI takes precedence when reachable
        assertEquals(
            "http://192.168.1.109:8080",
            DiscoveryRouteParser.selectBestReachableLocal(
                probes = ethAndWifiUp,
                pinnedUris = listOf("http://192.168.1.109:8080"),
                discoveredRoutes = routes
            )?.uri
        )

        // ServerState exposes active interface metadata
        val state = ServerState(
            activeServerUri = "http://192.168.1.150:8080",
            status = ServerConnectionStatus.ONLINE_LOCAL,
            discoveredRoutes = routes
        )
        assertEquals("ethernet", state.activeInterfaceType)
        assertEquals(DiscoveryPriority.ETHERNET, state.activeInterfacePriority)
    }

    @Test
    fun testVerifyServerDeviceIdStatuses() {
        assertEquals(
            ServerIdVerificationStatus.VERIFIED,
            verifyServerDeviceId("dev-123", "dev-123")
        )
        assertEquals("ID VERIFIED", verifyServerDeviceId("dev-123", "dev-123").label)

        assertEquals(
            ServerIdVerificationStatus.MISMATCH,
            verifyServerDeviceId("dev-123", "dev-999")
        )
        assertEquals("ID MISMATCH", verifyServerDeviceId("dev-123", "dev-999").label)

        assertEquals(
            ServerIdVerificationStatus.SAVED,
            verifyServerDeviceId("dev-123", "")
        )
        assertEquals("ID SAVED", verifyServerDeviceId("dev-123", null).label)

        assertEquals(
            ServerIdVerificationStatus.NO_ID,
            verifyServerDeviceId("", "dev-123")
        )
        assertEquals("NO ID", verifyServerDeviceId(null, null).label)
    }

    @Test
    fun testSortCheckedEndpointsRanksVerifiedReachableByPriorityThenOffline() {
        val sorted = sortCheckedEndpoints(
            listOf(
                CheckedServerEndpoint(
                    uri = "http://192.168.1.130:8080",
                    host = "192.168.1.130",
                    port = 8080,
                    priority = DiscoveryPriority.WIFI_24GHZ,
                    latencyMs = null,
                    isReachable = false,
                    authVerified = false,
                    errorMessage = "Timed out"
                ),
                CheckedServerEndpoint(
                    uri = "http://192.168.1.109:8080",
                    host = "192.168.1.109",
                    port = 8080,
                    priority = DiscoveryPriority.WIFI_5GHZ,
                    latencyMs = 4L,
                    isReachable = true,
                    authVerified = true
                ),
                CheckedServerEndpoint(
                    uri = "http://192.168.1.140:8080",
                    host = "192.168.1.140",
                    port = 8080,
                    priority = DiscoveryPriority.ETHERNET,
                    latencyMs = 2L,
                    isReachable = true,
                    authVerified = false,
                    errorMessage = "HTTP 401"
                ),
                CheckedServerEndpoint(
                    uri = "http://192.168.1.150:8080",
                    host = "192.168.1.150",
                    port = 8080,
                    priority = DiscoveryPriority.ETHERNET,
                    latencyMs = 6L,
                    isReachable = true,
                    authVerified = true
                )
            )
        )

        assertEquals(
            listOf(
                "http://192.168.1.150:8080",
                "http://192.168.1.109:8080",
                "http://192.168.1.140:8080",
                "http://192.168.1.130:8080"
            ),
            sorted.map { it.uri }
        )
    }

    @Test
    fun capabilitiesChangeIgnoresNoisyUpdatesWhenNetworkAndTransportUnchanged() {
        assertFalse(
            ServerHandler.shouldTriggerRefreshOnCapabilitiesChange(
                previousNetworkHandle = 42L,
                previousTransportMask = 1,
                currentNetworkHandle = 42L,
                currentTransportMask = 1,
                hasInternet = true,
                currentStatus = ServerConnectionStatus.ONLINE_LOCAL
            )
        )
        assertTrue(
            ServerHandler.shouldTriggerRefreshOnCapabilitiesChange(
                previousNetworkHandle = 42L,
                previousTransportMask = 1,
                currentNetworkHandle = 99L,
                currentTransportMask = 2,
                hasInternet = true,
                currentStatus = ServerConnectionStatus.ONLINE_LOCAL
            )
        )
        assertTrue(
            ServerHandler.shouldTriggerRefreshOnCapabilitiesChange(
                previousNetworkHandle = 42L,
                previousTransportMask = 1,
                currentNetworkHandle = 42L,
                currentTransportMask = 1,
                hasInternet = true,
                currentStatus = ServerConnectionStatus.OFFLINE
            )
        )
    }
}
