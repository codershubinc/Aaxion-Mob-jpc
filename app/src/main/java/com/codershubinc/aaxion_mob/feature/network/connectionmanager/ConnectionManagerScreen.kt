package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import com.codershubinc.aaxion_mob.feature.network.modals.FallbackTunnelEditDialog
import com.codershubinc.aaxion_mob.feature.network.modals.ManualServerUrlDialog

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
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

    var showEditUrlDialog by remember { mutableStateOf(false) }
    var showTunnelDialog by remember { mutableStateOf(false) }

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

    val onSwitchEndpoint: (String, Boolean) -> Unit = { targetUri, closeUrlDialogOnSuccess ->
        scope.launch {
            val result = serverHandler.switchServerManually(targetUri)
            if (result.isReachable && result.authVerified) {
                if (closeUrlDialogOnSuccess) showEditUrlDialog = false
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
        scope.launch {
            serverHandler.setTunnelUri("")
            AaxionToast.show("Cleared fallback tunnel URI")
        }
    }

    val onRefreshAll: () -> Unit = {
        onRefresh()
        scope.launch {
            coroutineScope {
                launch { serverHandler.pingActiveServer() }
                launch { serverHandler.checkAllEndpoints() }
            }
        }
    }

    val onScanAndFailover: () -> Unit = {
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

    AmoledGlassBackground(accentColor = accent) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    horizontal = NetworkSpacing.ScreenHorizontal,
                    vertical = NetworkSpacing.ScreenVertical
                )
        ) {
            val isWideTablet = maxWidth >= 720.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(NetworkSpacing.SectionGap)
            ) {
                NetworkManagerHeader(
                    isRefreshing = serverState.isPinging || serverState.isCheckingEndpoints,
                    isScanningLan = serverState.isScanningLan,
                    accent = accent,
                    onBackClick = {
                        focusManager.clearFocus(force = true)
                        onBackClick()
                    },
                    onRefresh = onRefreshAll,
                    onScanAndFailover = onScanAndFailover
                )

                if (isWideTablet) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.SectionGap)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .imePadding()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(NetworkSpacing.SectionGap)
                        ) {
                            ActiveConnectionCard(
                                serverState = serverState,
                                normalizedActiveUri = normalizedActiveUri,
                                accent = accent,
                                onPingClick = { scope.launch { serverHandler.pingActiveServer() } },
                                onCopyUri = { copyToClipboard("Aaxion Server URL", normalizedActiveUri) },
                                onEditUrlClick = { showEditUrlDialog = true },
                                onReauthenticate = onReauthenticate
                            )
                            ServerInfoCard(
                                serverState = serverState,
                                normalizedActiveUri = normalizedActiveUri,
                                accent = accent,
                                onCopyServerId = { id -> copyToClipboard("Aaxion Server ID", id) },
                                onReauthenticate = onReauthenticate
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .imePadding()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(NetworkSpacing.SectionGap)
                        ) {
                            DiscoveredCheckedIpsCard(
                                checkedEndpoints = serverState.checkedEndpoints,
                                uncheckedDiscoveredUris = uncheckedDiscoveredUris,
                                discoveredRoutes = serverState.discoveredRoutes,
                                normalizedActiveUri = normalizedActiveUri,
                                savedTunnelUri = savedTunnelUri,
                                isCheckingEndpoints = serverState.isCheckingEndpoints,
                                isScanningLan = serverState.isScanningLan,
                                isSwitchingServer = serverState.isSwitchingServer,
                                accent = accent,
                                onUseEndpoint = { uri ->
                                    if (!serverState.isSwitchingServer) {
                                        onSwitchEndpoint(uri, false)
                                    }
                                },
                                onConfigureTunnelClick = { showTunnelDialog = true }
                            )
                            QuickNetworkToolsRow(
                                isPinging = serverState.isPinging,
                                isCheckingEndpoints = serverState.isCheckingEndpoints,
                                accent = accent,
                                onPing = { scope.launch { serverHandler.pingActiveServer() } },
                                onCheckAllIps = {
                                    if (!serverState.isCheckingEndpoints) {
                                        scope.launch { serverHandler.checkAllEndpoints() }
                                    }
                                }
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
                        verticalArrangement = Arrangement.spacedBy(NetworkSpacing.SectionGap)
                    ) {
                        ActiveConnectionCard(
                            serverState = serverState,
                            normalizedActiveUri = normalizedActiveUri,
                            accent = accent,
                            onPingClick = { scope.launch { serverHandler.pingActiveServer() } },
                            onCopyUri = { copyToClipboard("Aaxion Server URL", normalizedActiveUri) },
                            onEditUrlClick = { showEditUrlDialog = true },
                            onReauthenticate = onReauthenticate
                        )
                        DiscoveredCheckedIpsCard(
                            checkedEndpoints = serverState.checkedEndpoints,
                            uncheckedDiscoveredUris = uncheckedDiscoveredUris,
                            discoveredRoutes = serverState.discoveredRoutes,
                            normalizedActiveUri = normalizedActiveUri,
                            savedTunnelUri = savedTunnelUri,
                            isCheckingEndpoints = serverState.isCheckingEndpoints,
                            isScanningLan = serverState.isScanningLan,
                            isSwitchingServer = serverState.isSwitchingServer,
                            accent = accent,
                            onUseEndpoint = { uri ->
                                if (!serverState.isSwitchingServer) {
                                    onSwitchEndpoint(uri, false)
                                }
                            },
                            onConfigureTunnelClick = { showTunnelDialog = true }
                        )
                        QuickNetworkToolsRow(
                            isPinging = serverState.isPinging,
                            isCheckingEndpoints = serverState.isCheckingEndpoints,
                            accent = accent,
                            onPing = { scope.launch { serverHandler.pingActiveServer() } },
                            onCheckAllIps = {
                                if (!serverState.isCheckingEndpoints) {
                                    scope.launch { serverHandler.checkAllEndpoints() }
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
                        Spacer(modifier = Modifier.height(NetworkSpacing.ScreenVertical))
                    }
                }
            }
        }
    }

    if (showEditUrlDialog) {
        ManualServerUrlDialog(
            initialUri = normalizedActiveUri,
            isSwitchingServer = serverState.isSwitchingServer,
            accent = accent,
            onDismiss = { showEditUrlDialog = false },
            onConnect = { uri -> onSwitchEndpoint(uri, true) }
        )
    }

    if (showTunnelDialog) {
        FallbackTunnelEditDialog(
            savedTunnelUri = savedTunnelUri,
            normalizedActiveUri = normalizedActiveUri,
            isSwitchingServer = serverState.isSwitchingServer,
            accent = accent,
            onDismiss = { showTunnelDialog = false },
            onSaveTunnel = onSaveTunnel,
            onUseTunnel = { uri -> onSwitchEndpoint(uri, false) },
            onClearTunnel = onClearTunnel
        )
    }
}

@Composable
private fun NetworkManagerHeader(
    isRefreshing: Boolean,
    isScanningLan: Boolean,
    accent: Color,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onScanAndFailover: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
    ) {
        GlassPillIconButton(
            onClick = onBackClick,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            size = NetworkSpacing.TopBarButtonSize,
            iconSize = NetworkSpacing.TopBarIconSize,
            tint = TextPrimary,
            accentHighlight = accent
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(NetworkSpacing.MicroGap / 2)
        ) {
            Text(
                text = "Network Manager",
                color = TextPrimary,
                fontSize = 19.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Active route, LAN endpoints & tunnel",
                color = TextSecondary,
                fontFamily = ModernSans,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        AaxionIconButton(
            icon = Icons.Default.Refresh,
            contentDescription = "Refresh routes and ping active server",
            onClick = onRefresh,
            variant = AaxionButtonVariant.SECONDARY,
            size = NetworkSpacing.TopBarButtonSize,
            iconSize = NetworkSpacing.TopBarIconSize,
            isLoading = isRefreshing,
            enabled = !isRefreshing,
            accentColor = accent,
            tintOverride = TextPrimary
        )
        AaxionButton(
            text = if (isScanningLan) "Scanning" else "Scan & Failover",
            icon = Icons.Default.Radar,
            onClick = onScanAndFailover,
            variant = AaxionButtonVariant.PRIMARY,
            size = AaxionButtonSize.SM,
            isLoading = isScanningLan,
            enabled = !isScanningLan,
            accentColor = accent
        )
    }
}

@Composable
private fun QuickNetworkToolsRow(
    isPinging: Boolean,
    isCheckingEndpoints: Boolean,
    accent: Color,
    onPing: () -> Unit,
    onCheckAllIps: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
    ) {
        AaxionButton(
            text = if (isPinging) "Pinging..." else "Ping Test",
            icon = Icons.Default.NetworkPing,
            onClick = onPing,
            variant = AaxionButtonVariant.SECONDARY,
            size = AaxionButtonSize.SM,
            isLoading = isPinging,
            enabled = !isPinging,
            accentColor = accent,
            modifier = Modifier.weight(1f)
        )
        AaxionButton(
            text = if (isCheckingEndpoints) "Checking..." else "Check All IPs",
            icon = Icons.Default.SwapHoriz,
            onClick = onCheckAllIps,
            variant = AaxionButtonVariant.SECONDARY,
            size = AaxionButtonSize.SM,
            isLoading = isCheckingEndpoints,
            enabled = !isCheckingEndpoints,
            accentColor = accent,
            modifier = Modifier.weight(1f)
        )
    }
}
