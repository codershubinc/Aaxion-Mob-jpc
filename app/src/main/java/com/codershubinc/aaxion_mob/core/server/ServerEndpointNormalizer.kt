package com.codershubinc.aaxion_mob.core.server

import java.net.URI
import java.util.Locale

/**
 * Partitioned, normalized, deduplicated server endpoint candidates ready for probing.
 */
data class ServerCandidateSet(
    val localCandidates: List<String>,
    val tunnelCandidate: String?,
    val remoteCandidates: List<String>
) {
    val allOrdered: List<String>
        get() = (localCandidates + listOfNotNull(tunnelCandidate) + remoteCandidates).distinct()
}

/**
 * Pure Kotlin URL normalization, host classification, candidate ordering, and origin-rewriting
 * utilities shared across [ServerHandler], request clients, upload workers, and media players.
 */
object ServerEndpointNormalizer {

    private val EXTERNAL_DOMAINS = listOf(
        "omdbapi.com",
        "media-amazon.com",
        "imdb.com",
        "jsdelivr.net",
        "cloudfront.net",
        "github.com",
        "githubusercontent.com"
    )

    /**
     * Normalizes a user-entered, mDNS-discovered, or stored server endpoint into a clean
     * `<scheme>://<host>[:<port>]` origin without trailing slashes or path fragments.
     *
     * Returns `""` when [rawUri] is blank or unparseable.
     */
    fun normalizeServerUri(
        rawUri: String,
        defaultPort: Int = 8080,
        preferHttpsForRemote: Boolean = false
    ): String {
        val trimmed = rawUri.trim()
        if (trimmed.isBlank()) return ""

        // Strip trailing slashes and whitespace; attach default scheme when omitted
        val withScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
            trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
            trimmed.contains("://") -> return "" // Reject unsupported schemes like ftp:// or file://
            else -> {
                val bare = trimmed.trimEnd('/')
                val normalizedBare = formatBareHostPort(bare, defaultPort)
                val guessedScheme = if (preferHttpsForRemote && !isLocalServerUri(normalizedBare)) {
                    "https"
                } else {
                    "http"
                }
                "$guessedScheme://$normalizedBare"
            }
        }

        return try {
            val parsed = URI(withScheme)
            val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return ""
            if (scheme != "http" && scheme != "https") return ""

            var host = parsed.host?.trim()?.lowercase(Locale.ROOT)
            // Fallback for bare IPv6 hosts that URI parses oddly if zone id or brackets slipped through
            if (host.isNullOrBlank()) {
                val authority = parsed.rawAuthority ?: withScheme.substringAfter("://").substringBefore("/")
                val cleanAuth = authority.substringBefore("%").trim()
                if (cleanAuth.isBlank()) return ""
                return "$scheme://$cleanAuth".trimEnd('/')
            }

            if (host.contains("%")) {
                host = host.substringBefore("%")
            }
            // Bracket IPv6 address if unbracketed
            val formattedHost = if (host.contains(":") && !host.startsWith("[")) "[$host]" else host
            val port = parsed.port
            if (port != -1) {
                if ((scheme == "http" && port == 80) || (scheme == "https" && port == 443)) {
                    "$scheme://$formattedHost"
                } else {
                    "$scheme://$formattedHost:$port"
                }
            } else {
                "$scheme://$formattedHost"
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun formatBareHostPort(bare: String, defaultPort: Int): String {
        val noPath = bare.substringBefore("/").substringBefore("?").trim()
        if (noPath.startsWith("[")) {
            // IPv6 bracketed, possibly with zone id inside brackets
            val inside = noPath.substringAfter("[").substringBefore("]").substringBefore("%")
            val after = noPath.substringAfter("]", "")
            return if (after.startsWith(":")) {
                "[$inside]$after"
            } else {
                "[$inside]:$defaultPort"
            }
        }
        val colonCount = noPath.count { it == ':' }
        return when {
            colonCount > 1 -> {
                // Unbracketed IPv6 like fe80::1%wlan0
                val cleanV6 = noPath.substringBefore("%")
                "[$cleanV6]:$defaultPort"
            }
            colonCount == 1 -> noPath // host:port already present
            isLocalIpv4Literal(noPath) || noPath.equals("localhost", ignoreCase = true) -> "$noPath:$defaultPort"
            else -> noPath // domain like mybox.trycloudflare.com
        }
    }

    /**
     * Extracts the lowercase host (retaining brackets for IPv6) from any URI/origin string.
     */
    fun extractHost(uri: String): String {
        if (uri.isBlank()) return ""
        val withoutScheme = if (uri.contains("://")) uri.substringAfter("://") else uri
        val withoutPath = withoutScheme.substringBefore("/").substringBefore("?").trim()
        val rawHost = if (withoutPath.startsWith("[")) {
            withoutPath.substringBefore("]") + "]"
        } else {
            val colonCount = withoutPath.count { it == ':' }
            if (colonCount > 1) {
                "[${withoutPath.substringBefore("%")}]"
            } else {
                withoutPath.substringBefore(":")
            }
        }
        return rawHost.lowercase(Locale.ROOT)
    }

    /**
     * Determines whether [uri] points to a local LAN IP, loopback, link-local, or mDNS `.local` host.
     */
    fun isLocalServerUri(uri: String): Boolean {
        if (uri.isBlank()) return false
        val host = extractHost(uri).removeSurrounding("[", "]").substringBefore("%").trim()
        if (host.isEmpty()) return false
        if (host == "localhost" || host == "127.0.0.1" || host == "::1") return true
        if (host.endsWith(".local")) return true
        if (host.startsWith("192.168.")) return true
        if (host.startsWith("10.")) return true
        if (host.startsWith("169.254.")) return true
        if (host.startsWith("127.")) return true
        if (host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")) return true
        if (host.startsWith("172.")) {
            val parts = host.split(".")
            if (parts.size >= 2) {
                val second = parts[1].toIntOrNull()
                if (second != null && second in 16..31) return true
            }
        }
        return false
    }

    private fun isLocalIpv4Literal(host: String): Boolean {
        val parts = host.split(".")
        return parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
    }

    /**
     * Orders and deduplicates normalized candidate endpoints into:
     * 1. Local LAN endpoints (`prioritized local` -> `discovered mDNS` -> `saved local`)
     * 2. Explicit Tunnel endpoint
     * 3. Any remaining remote endpoints (`prioritized remote` -> `saved remote`)
     */
    fun buildOrderedCandidates(
        prioritized: List<String>,
        discovered: List<String>,
        saved: String?,
        tunnel: String?
    ): ServerCandidateSet {
        val normalizedPrioritized = prioritized.mapNotNull { normalizeServerUri(it).ifBlank { null } }.distinct()
        val normalizedDiscovered = discovered.mapNotNull { normalizeServerUri(it).ifBlank { null } }.distinct()
        val normalizedSaved = saved?.let { normalizeServerUri(it).ifBlank { null } }
        val normalizedTunnel = tunnel?.let {
            normalizeServerUri(it, preferHttpsForRemote = true).ifBlank { null }
        }

        val localPool = (normalizedPrioritized + normalizedDiscovered + listOfNotNull(normalizedSaved))
            .filter { isLocalServerUri(it) }
            .distinct()

        val remotePool = (normalizedPrioritized + listOfNotNull(normalizedSaved))
            .filter { !isLocalServerUri(it) && it != normalizedTunnel }
            .distinct()

        return ServerCandidateSet(
            localCandidates = localPool,
            tunnelCandidate = normalizedTunnel,
            remoteCandidates = remotePool
        )
    }

    /**
     * Rewrites an Aaxion `/api/...` URL (or relative `/api/...` path) to target [activeServerUri]
     * when the app switches between LAN and Tunnel, while leaving local `file://` URIs and
     * external domains (OMDb, IMDb/Amazon posters, CDNs) untouched.
     */
    fun rewriteServerUrl(url: String, activeServerUri: String): String {
        val cleanActive = normalizeServerUri(activeServerUri)
        if (url.isBlank() || cleanActive.isBlank()) return url
        val trimmed = url.trim()
        if (trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true)
        ) {
            return trimmed
        }
        if (trimmed.startsWith("/")) {
            return "$cleanActive$trimmed"
        }

        val host = extractHost(trimmed)
        if (EXTERNAL_DOMAINS.any { host.contains(it) }) {
            return trimmed
        }

        val lower = trimmed.lowercase(Locale.ROOT)
        val apiIdx = lower.indexOf("/api/")
        if (apiIdx < 0) return trimmed

        val pathAndQuery = trimmed.substring(apiIdx)
        return "$cleanActive$pathAndQuery"
    }
}
