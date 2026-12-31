package com.codershubinc.aaxion_mob.feature.network.modals

import com.codershubinc.aaxion_mob.feature.network.connectionmanager.NetworkSpacing
import com.codershubinc.aaxion_mob.feature.network.connectionmanager.NetworkTextInput

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary

@Composable
internal fun ManualServerUrlDialog(
    initialUri: String,
    isSwitchingServer: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit
) {
    var uriDraft by remember(initialUri) { mutableStateOf(initialUri) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Switch Server URL",
        accentHighlight = accent,
        dismissButton = {
            AaxionButton(
                text = "Cancel",
                onClick = onDismiss,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accent
            )
        },
        confirmButton = {
            AaxionButton(
                text = if (isSwitchingServer) "Verifying..." else "Connect",
                icon = Icons.Default.SwapHoriz,
                onClick = { onConnect(uriDraft) },
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                isLoading = isSwitchingServer,
                enabled = !isSwitchingServer && uriDraft.isNotBlank(),
                accentColor = accent
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)) {
            Text(
                text = "Enter the LAN IP or HTTPS URL of your Aaxion server. Reachability and auth will be verified before switching.",
                color = TextSecondary,
                fontFamily = ModernSans,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            NetworkTextInput(
                value = uriDraft,
                onValueChange = { uriDraft = it },
                placeholder = "http://192.168.1.150:8080",
                accent = accent,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun FallbackTunnelEditDialog(
    savedTunnelUri: String,
    normalizedActiveUri: String,
    isSwitchingServer: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
    onSaveTunnel: (String) -> Unit,
    onUseTunnel: (String) -> Unit,
    onClearTunnel: () -> Unit
) {
    var tunnelDraft by remember(savedTunnelUri) { mutableStateOf(savedTunnelUri) }
    val canUseTunnel = savedTunnelUri.isNotBlank() &&
        !savedTunnelUri.equals(normalizedActiveUri, ignoreCase = true)

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Fallback Tunnel URI",
        accentHighlight = accent,
        dismissButton = {
            AaxionButton(
                text = "Cancel",
                onClick = onDismiss,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accent
            )
        },
        confirmButton = {
            AaxionButton(
                text = "Save",
                icon = Icons.Default.Save,
                onClick = {
                    onSaveTunnel(tunnelDraft)
                    onDismiss()
                },
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                accentColor = accent
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)) {
            Text(
                text = "Auto-used when LAN is unreachable and as the Remote option in Share File.",
                color = TextSecondary,
                fontFamily = ModernSans,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            NetworkTextInput(
                value = tunnelDraft,
                onValueChange = { tunnelDraft = it },
                placeholder = "https://your-server.trycloudflare.com",
                accent = accent,
                modifier = Modifier.fillMaxWidth()
            )
            if (savedTunnelUri.isNotBlank()) {
                Spacer(modifier = Modifier.height(NetworkSpacing.MicroGap))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
                ) {
                    if (canUseTunnel) {
                        AaxionButton(
                            text = "Use Now",
                            icon = Icons.Default.SwapHoriz,
                            onClick = {
                                onUseTunnel(savedTunnelUri)
                                onDismiss()
                            },
                            variant = AaxionButtonVariant.TONAL,
                            size = AaxionButtonSize.SM,
                            enabled = !isSwitchingServer,
                            accentColor = accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AaxionButton(
                        text = "Clear",
                        icon = Icons.Default.Close,
                        onClick = {
                            onClearTunnel()
                            onDismiss()
                        },
                        variant = AaxionButtonVariant.DANGER,
                        size = AaxionButtonSize.SM,
                        accentColor = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
