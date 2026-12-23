package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.server.CheckedServerEndpoint
import com.codershubinc.aaxion_mob.core.util.QrCodeMatrixEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AaxionUrlBuilderAndQrTest {

    @Test
    fun buildTempShareUrlPrefersTokenAndFallsBackToShareLink() {
        val url = AaxionUrlBuilder.buildTempShareUrl(
            baseUrl = "http://192.168.1.150:8080/",
            shareToken = "abc123",
            shareLink = "/api/v1/share/temp/ignored"
        )
        assertEquals("http://192.168.1.150:8080/api/v1/share/temp/abc123", url)

        val fallback = AaxionUrlBuilder.buildTempShareUrl(
            baseUrl = "https://files.example.com/",
            shareToken = "",
            shareLink = "/api/v1/share/temp/xyz987"
        )
        assertEquals("https://files.example.com/api/v1/share/temp/xyz987", fallback)
    }

    @Test
    fun resolveShareBaseUrlsSeparatesLocalAndTunnel() {
        val fromLan = AaxionUrlBuilder.resolveShareBaseUrls(
            activeServerUri = "http://192.168.1.150:8080",
            configuredTunnelUri = "https://share.example.trycloudflare.com"
        )
        assertEquals("http://192.168.1.150:8080", fromLan.localBaseUrl)
        assertEquals("https://share.example.trycloudflare.com", fromLan.tunnelBaseUrl)

        val fromTunnel = AaxionUrlBuilder.resolveShareBaseUrls(
            activeServerUri = "https://remote.example.trycloudflare.com",
            configuredTunnelUri = "",
            checkedEndpoints = listOf(
                CheckedServerEndpoint(
                    uri = "http://192.168.1.150:8080",
                    host = "192.168.1.150",
                    port = 8080,
                    isReachable = true
                )
            )
        )
        assertEquals("http://192.168.1.150:8080", fromTunnel.localBaseUrl)
        assertEquals("https://remote.example.trycloudflare.com", fromTunnel.tunnelBaseUrl)
    }

    @Test
    fun qrCodeMatrixEncoderGeneratesValidMatrix() {
        assertNull(QrCodeMatrixEncoder.encode("   "))

        val matrix = QrCodeMatrixEncoder.encode("https://share.example.com/api/v1/share/temp/tok1")
        assertNotNull(matrix)
        assertTrue(matrix!!.size >= 21)
        assertTrue(matrix.isDark(1, 1))
    }
}
