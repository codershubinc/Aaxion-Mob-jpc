package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.LocalServerHandler
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Suppress("UNUSED_PARAMETER")
@Composable
fun ConnectionManagerScreen(
    onBackClick: () -> Unit,
    discoveredUris: List<String>,
    currentActiveUri: String,
    initialPrioritizedUris: List<String> = emptyList(),
    initialTunnelUri: String? = null,
    onRefresh: () -> Unit,
    onReauthenticate: (() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val serverHandler = LocalServerHandler.current ?: remember { ServerHandler.getInstance(context) }
    val serverState by serverHandler.state.collectAsState()

    val normalizedActiveUri = remember(serverState.activeServerUri, currentActiveUri) {
        ServerEndpointNormalizer.normalizeServerUri(
            serverState.activeServerUri.ifBlank { currentActiveUri }
        )
    }
    val savedTunnelUri = remember(serverState.tunnelUri, initialTunnelUri) {
        serverState.tunnelUri.ifBlank { initialTunnelUri.orEmpty() }
    }
    val allDiscoveredUris = remember(serverState.discoveredLanUris, discoveredUris) {
        (serverState.discoveredLanUris + discoveredUris)
            .mapNotNull { ServerEndpointNormalizer.normalizeServerUri(it).ifBlank { null } }
            .distinct()
    }

    var manualUriInput by remember(normalizedActiveUri) { mutableStateOf(normalizedActiveUri) }
    var tunnelUriInput by remember(savedTunnelUri) { mutableStateOf(savedTunnelUri) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { serverHandler.pingActiveServer() }
            launch { serverHandler.checkAllEndpoints() }
        }
    }

    val uncheckedDiscoveredUris = remember(serverState.checkedEndpoints, allDiscoveredUris) {
        val checkedUris = serverState.checkedEndpoints.mapTo(HashSet()) { it.uri.lowercase() }
        allDiscoveredUris.filter { it.lowercase() !in checkedUris }
    }

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        AaxionToast.show("Copied $text")
    }

    val onSwitchEndpoint: (String) -> Unit = { targetUri ->
        scope.launch {
            val result = serverHandler.switchServerManually(targetUri)
            if (result.isReachable && result.authVerified) {
                AaxionToast.success("Connected to ${result.uri} (${result.latencyMs ?: 1}ms)")
            } else if (result.isReachable) {
                AaxionToast.error("Auth verification failed on ${result.uri}")
            } else {
                AaxionToast.error(result.errorMessage ?: "Server unreachable")
            }
        }
    }

    val onSaveTunnel: (String) -> Unit = { raw ->
        scope.launch {
            serverHandler.setTunnelUri(raw)
            if (raw.isBlank()) {
                AaxionToast.show("Cleared fallback tunnel URI")
            } else {
                AaxionToast.success("Saved fallback tunnel URI")
            }
        }
    }

    val onClearTunnel: () -> Unit = {
        tunnelUriInput = ""
        scope.launch {
            serverHandler.setTunnelUri("")
            AaxionToast.show("Cleared fallback tunnel URI")
        }
    }

    AmoledGlassBackground(accentColor = accent) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val isWideTablet = maxWidth >= 720.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                NetworkManagerHeader(
                    isWideTablet = isWideTablet,
                    isPinging = serverState.isPinging,
                    isCheckingEndpoints = serverState.isCheckingEndpoints,
                    isScanningLan = serverState.isScanningLan,
                    accent = accent,
                    onBackClick = {
                        focusManager.clearFocus(force = true)
                        onBackClick()
                    },
                    onPing = { scope.launch { serverHandler.pingActiveServer() } },
                    onCheckAllIps = { scope.launch { serverHandler.checkAllEndpoints() } },
                    onScanAndFailover = {
                        onRefresh()
                        scope.launch {
                            val switched = serverHandler.scanAndFailover()
                            if (switched != null) {
                                AaxionToast.success("Active route: $switched")
                            } else {
                                AaxionToast.error("No reachable server endpoint found")
                            }
                        }
                    }
                )

                if (isWideTablet) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .imePadding()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ActiveConnectionCard(
                                serverState = serverState,
                                normalizedActiveUri = normalizedActiveUri,
                                manualUriInput = manualUriInput,
                                onManualUriChange = { manualUriInput = it },
                                accent = accent,
                                onCopyUri = { copyToClipboard("Aaxion Server URL", normalizedActiveUri) },
                                onConnectManual = {
                                    if (!serverState.isSwitchingServer && manualUriInput.isNotBlank()) {
                                        onSwitchEndpoint(manualUriInput)
                                    }
                                }
                            )
                            FallbackTunnelCard(
                                savedTunnelUri = savedTunnelUri,
                                tunnelUriInput = tunnelUriInput,
                                onTunnelUriChange = { tunnelUriInput = it },
                                normalizedActiveUri = normalizedActiveUri,
                                checkedEndpoints = serverState.checkedEndpoints,
                                isSwitchingServer = serverState.isSwitchingServer,
                                accent = accent,
                                onSaveTunnel = onSaveTunnel,
                                onUseTunnel = {
                                    manualUriInput = savedTunnelUri
                                    onSwitchEndpoint(savedTunnelUri)
                                },
                                onClearTunnel = onClearTunnel
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .imePadding()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            DiscoveredCheckedIpsCard(
                                checkedEndpoints = serverState.checkedEndpoints,
                                uncheckedDiscoveredUris = uncheckedDiscoveredUris,
                                discoveredRoutes = serverState.discoveredRoutes,
                                normalizedActiveUri = normalizedActiveUri,
                                serverTxtMetadata = serverState.serverTxtMetadata,
                                storedDeviceName = serverState.storedDeviceName,
                                isCheckingEndpoints = serverState.isCheckingEndpoints,
                                isScanningLan = serverState.isScanningLan,
                                isSwitchingServer = serverState.isSwitchingServer,
                                accent = accent,
                                onUseEndpoint = { uri ->
                                    if (!serverState.isSwitchingServer) {
                                        manualUriInput = uri
                                        onSwitchEndpoint(uri)
                                    }
                                }
                            )
                            ServerInfoCard(
                                serverState = serverState,
                                normalizedActiveUri = normalizedActiveUri,
                                accent = accent,
                                onCopyServerId = { id -> copyToClipboard("Aaxion Server ID", id) },
                                onReauthenticate = onReauthenticate
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .imePadding()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ActiveConnectionCard(
                            serverState = serverState,
                            normalizedActiveUri = normalizedActiveUri,
                            manualUriInput = manualUriInput,
                            onManualUriChange = { manualUriInput = it },
                            accent = accent,
                            onCopyUri = { copyToClipboard("Aaxion Server URL", normalizedActiveUri) },
                            onConnectManual = {
                                if (!serverState.isSwitchingServer && manualUriInput.isNotBlank()) {
                                    onSwitchEndpoint(manualUriInput)
                                }
                            }
                        )
                        FallbackTunnelCard(
                            savedTunnelUri = savedTunnelUri,
                            tunnelUriInput = tunnelUriInput,
                            onTunnelUriChange = { tunnelUriInput = it },
                            normalizedActiveUri = normalizedActiveUri,
                            checkedEndpoints = serverState.checkedEndpoints,
                            isSwitchingServer = serverState.isSwitchingServer,
                            accent = accent,
                            onSaveTunnel = onSaveTunnel,
                            onUseTunnel = {
                                manualUriInput = savedTunnelUri
                                onSwitchEndpoint(savedTunnelUri)
                            },
                            onClearTunnel = onClearTunnel
                        )
                        DiscoveredCheckedIpsCard(
                            checkedEndpoints = serverState.checkedEndpoints,
                            uncheckedDiscoveredUris = uncheckedDiscoveredUris,
                            discoveredRoutes = serverState.discoveredRoutes,
                            normalizedActiveUri = normalizedActiveUri,
                            serverTxtMetadata = serverState.serverTxtMetadata,
                            storedDeviceName = serverState.storedDeviceName,
                            isCheckingEndpoints = serverState.isCheckingEndpoints,
                            isScanningLan = serverState.isScanningLan,
                            isSwitchingServer = serverState.isSwitchingServer,
                            accent = accent,
                            onUseEndpoint = { uri ->
                                if (!serverState.isSwitchingServer) {
                                    manualUriInput = uri
                                    onSwitchEndpoint(uri)
                                }
                            }
                        )
                        ServerInfoCard(
                            serverState = serverState,
                            normalizedActiveUri = normalizedActiveUri,
                            accent = accent,
                            onCopyServerId = { id -> copyToClipboard("Aaxion Server ID", id) }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NetworkManagerHeader(
    isWideTablet: Boolean,
    isPinging: Boolean,
    isCheckingEndpoints: Boolean,
    isScanningLan: Boolean,
    accent: Color,
    onBackClick: () -> Unit,
    onPing: () -> Unit,
    onCheckAllIps: () -> Unit,
    onScanAndFailover: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Surface2)
                        .border(1.dp, GlassHairline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Network Manager",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage active connection, fallback tunnel, and LAN endpoints",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isWideTablet) {
                Spacer(modifier = Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderActionButtons(
                        isPinging = isPinging,
                        isCheckingEndpoints = isCheckingEndpoints,
                        isScanningLan = isScanningLan,
                        accent = accent,
                        onPing = onPing,
                        onCheckAllIps = onCheckAllIps,
                        onScanAndFailover = onScanAndFailover
                    )
                }
            }
        }

        if (!isWideTablet) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeaderActionButtons(
                    isPinging = isPinging,
                    isCheckingEndpoints = isCheckingEndpoints,
                    isScanningLan = isScanningLan,
                    accent = accent,
                    onPing = onPing,
                    onCheckAllIps = onCheckAllIps,
                    onScanAndFailover = onScanAndFailover
                )
            }
        }
    }
}

@Composable
private fun HeaderActionButtons(
    isPinging: Boolean,
    isCheckingEndpoints: Boolean,
    isScanningLan: Boolean,
    accent: Color,
    onPing: () -> Unit,
    onCheckAllIps: () -> Unit,
    onScanAndFailover: () -> Unit
) {
    NetworkTonalButton(
        text = if (isPinging) "Pinging..." else "Ping",
        icon = Icons.Default.Refresh,
        accent = accent,
        onClick = onPing
    )
    NetworkTonalButton(
        text = if (isCheckingEndpoints) "Checking..." else "Check All IPs",
        icon = Icons.Default.SwapHoriz,
        accent = accent,
        onClick = { if (!isCheckingEndpoints) onCheckAllIps() }
    )
    NetworkTonalButton(
        text = if (isScanningLan) "Scanning..." else "Scan & Failover",
        icon = Icons.Default.Radar,
        accent = accent,
        isPrimary = true,
        onClick = { if (!isScanningLan) onScanAndFailover() }
    )
}
