package com.codershubinc.aaxion_mob.feature.drive.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.ShareLinkType
import com.codershubinc.aaxion_mob.core.model.ShareRouteMode
import com.codershubinc.aaxion_mob.core.model.TempShareResponse
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.server.LocalServerHandler
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.QrCodeMatrixEncoder
import com.codershubinc.aaxion_mob.core.util.QrMatrix
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionCardDivider
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.GlassTonalFill
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.floor

private object ShareModalSpacing {
    val ModalMaxWidth = 520.dp
    val OuterPadding = 16.dp
    val ContentPadding = 14.dp
    val CardPadding = 12.dp
    val SectionGap = 12.dp
    val ItemGap = 8.dp
    val MicroGap = 4.dp
    val PillHorizontal = 10.dp
    val PillVertical = 8.dp
    val HeaderBadgeSize = 40.dp
    val HeaderIconSize = 20.dp
    val PillBadgeSize = 28.dp
    val PillIconSize = 15.dp
    val CloseButtonSize = 34.dp
    val CloseIconSize = 16.dp
    val InputHeight = 38.dp
    val QrSize = 188.dp
    val QrPadding = 10.dp
    val EmptyIconSize = 42.dp
    val LoaderSize = 28.dp
    val BorderThin = 0.75.dp
    val BorderEmphasis = 1.dp
}

/**
 * Modal sheet/dialog for sharing a Drive file via scannable QR code and URL,
 * supporting Local (LAN) vs Tunnel (Remote) route switching and One-Time Public vs Authenticated links.
 */
@Composable
fun FileShareModal(
    file: FileItem,
    activeServerUri: String,
    token: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val serverHandler = LocalServerHandler.current ?: remember { ServerHandler.getInstance(context) }
    val tokenManager = remember { TokenManager.getInstance(context) }
    val serverState by serverHandler.state.collectAsState()
    val fileStyle = resolveFileStyle(file)

    val effectiveActiveUri = serverState.activeServerUri.ifBlank { activeServerUri }
    val resolvedBases = remember(
        effectiveActiveUri,
        serverState.tunnelUri,
        serverState.checkedEndpoints,
        serverState.discoveredLanUris,
        serverState.savedUri
    ) {
        AaxionUrlBuilder.resolveShareBaseUrls(
            activeServerUri = effectiveActiveUri,
            configuredTunnelUri = serverState.tunnelUri,
            checkedEndpoints = serverState.checkedEndpoints,
            discoveredLanUris = serverState.discoveredLanUris,
            savedUri = serverState.savedUri
        )
    }

    var routeMode by remember(file.rawPath) {
        mutableStateOf(
            if (resolvedBases.localBaseUrl != null) ShareRouteMode.LOCAL else ShareRouteMode.TUNNEL
        )
    }
    var linkType by remember(file.rawPath) { mutableStateOf(ShareLinkType.ONE_TIME_PUBLIC) }
    var tunnelDraftInput by remember(serverState.tunnelUri) { mutableStateOf(serverState.tunnelUri) }
    var showTunnelEditor by remember(file.rawPath) { mutableStateOf(false) }
    var tempShareResponse by remember(file.rawPath) { mutableStateOf<TempShareResponse?>(null) }
    var isRequestingTemp by remember(file.rawPath) { mutableStateOf(false) }
    var tempError by remember(file.rawPath) { mutableStateOf<String?>(null) }
    var regenerateSeq by remember(file.rawPath) { mutableIntStateOf(0) }

    val selectedBaseUrl = when (routeMode) {
        ShareRouteMode.LOCAL -> resolvedBases.localBaseUrl
        ShareRouteMode.TUNNEL -> resolvedBases.tunnelBaseUrl
    }

    LaunchedEffect(file.rawPath, effectiveActiveUri, token, regenerateSeq, linkType) {
        if (linkType != ShareLinkType.ONE_TIME_PUBLIC) return@LaunchedEffect
        val apiBase = ServerEndpointNormalizer.normalizeServerUri(effectiveActiveUri)
            .ifBlank { resolvedBases.localBaseUrl.orEmpty() }
            .ifBlank { resolvedBases.tunnelBaseUrl.orEmpty() }
        if (apiBase.isBlank()) {
            tempError = "No active server connection available"
            return@LaunchedEffect
        }
        isRequestingTemp = true
        tempError = null
        val outcome = withContext(Dispatchers.IO) {
            runCatching {
                val service = Fetcher.getInstance().getService(apiBase)
                val resp = tokenManager.withAuthRetry(apiBase, token) { auth ->
                    service.requestTempShare(filePath = file.rawPath, token = "Bearer $auth")
                }
                if (resp.isSuccessful && resp.body() != null) {
                    Result.success(resp.body()!!)
                } else {
                    Result.failure(
                        IllegalStateException(
                            com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatRetrofitError(
                                response = resp,
                                fallbackAction = "share",
                                fallbackMessage = "Unable to generate share link"
                            )
                        )
                    )
                }
            }.getOrElse { Result.failure(it) }
        }
        isRequestingTemp = false
        outcome
            .onSuccess { tempShareResponse = it }
            .onFailure { err -> tempError = err.message ?: "Unable to generate share link" }
    }

    val activeShareUrl = remember(
        selectedBaseUrl,
        linkType,
        tempShareResponse,
        file.rawPath,
        token
    ) {
        val base = selectedBaseUrl.orEmpty()
        if (base.isBlank()) return@remember ""
        when (linkType) {
            ShareLinkType.ONE_TIME_PUBLIC -> {
                val resp = tempShareResponse ?: return@remember ""
                AaxionUrlBuilder.buildTempShareUrl(
                    baseUrl = base,
                    shareToken = resp.token,
                    shareLink = resp.shareLink
                )
            }
            ShareLinkType.DIRECT_AUTHENTICATED -> file.buildDownloadUrl(base, token)
        }
    }

    val qrMatrix = remember(activeShareUrl) {
        if (activeShareUrl.isBlank()) null else QrCodeMatrixEncoder.encode(activeShareUrl, marginModules = 1)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        SyncDialogWindow(clearDimBehind = true)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShareModalSpacing.ModalMaxWidth)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(ShareModalSpacing.OuterPadding)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val modalShape = RoundedCornerShape(CornerRadiusModal)
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .clip(modalShape)
                        .background(SurfaceModalOled)
                        .border(ShareModalSpacing.BorderEmphasis, GlassBrushes.modalTopLitBorder(), modalShape)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(ShareModalSpacing.ContentPadding),
                        verticalArrangement = Arrangement.spacedBy(ShareModalSpacing.SectionGap)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.SectionGap)
                        ) {
                            val badgeShape = RoundedCornerShape(CornerRadiusSmall)
                            Box(
                                modifier = Modifier
                                    .size(ShareModalSpacing.HeaderBadgeSize)
                                    .clip(badgeShape)
                                    .background(fileStyle.tint.copy(alpha = 0.14f))
                                    .border(ShareModalSpacing.BorderThin, fileStyle.tint.copy(alpha = 0.35f), badgeShape),
                                contentAlignment = Alignment.Center
                            ) {
                                FileVisualIcon(fileStyle = fileStyle, iconSize = ShareModalSpacing.HeaderIconSize)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "SHARE FILE",
                                    color = accent,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = file.name,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.MiddleEllipsis
                                )
                                Text(
                                    text = IntentUtils.formatFileSize(file.size),
                                    color = TextTertiary,
                                    style = MonoSmall
                                )
                            }
                            GlassPillIconButton(
                                onClick = onDismiss,
                                icon = Icons.Default.Close,
                                contentDescription = "Close Share dialog",
                                size = ShareModalSpacing.CloseButtonSize,
                                iconSize = ShareModalSpacing.CloseIconSize,
                                tint = TextSecondary,
                                accentHighlight = accent
                            )
                        }

                        ActionSectionCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(ShareModalSpacing.CardPadding),
                                verticalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ROUTE (LOCAL / TUNNEL)",
                                        color = TextTertiary,
                                        fontSize = 10.sp,
                                        fontFamily = ModernSans,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                    if (routeMode == ShareRouteMode.TUNNEL && !resolvedBases.tunnelBaseUrl.isNullOrBlank()) {
                                        AaxionIconButton(
                                            icon = Icons.Default.Edit,
                                            contentDescription = "Edit fallback tunnel URI",
                                            onClick = { showTunnelEditor = !showTunnelEditor },
                                            variant = AaxionButtonVariant.GHOST,
                                            size = ShareModalSpacing.PillBadgeSize,
                                            iconSize = ShareModalSpacing.PillIconSize,
                                            accentColor = accent,
                                            tintOverride = TextSecondary
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap)
                                ) {
                                    ShareRoutePill(
                                        title = "Local (LAN)",
                                        subtitle = resolvedBases.localBaseUrl ?: "Not detected",
                                        icon = Icons.Default.Wifi,
                                        selected = routeMode == ShareRouteMode.LOCAL,
                                        tint = AccentEmerald,
                                        onClick = { routeMode = ShareRouteMode.LOCAL },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ShareRoutePill(
                                        title = "Tunnel (Remote)",
                                        subtitle = resolvedBases.tunnelBaseUrl ?: "Configure below",
                                        icon = Icons.Default.Public,
                                        selected = routeMode == ShareRouteMode.TUNNEL,
                                        tint = accent,
                                        onClick = { routeMode = ShareRouteMode.TUNNEL },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                AnimatedVisibility(
                                    visible = routeMode == ShareRouteMode.TUNNEL &&
                                        (resolvedBases.tunnelBaseUrl.isNullOrBlank() || showTunnelEditor),
                                    enter = expandVertically(
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                    ) + fadeIn(tween(180)),
                                    exit = shrinkVertically(
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                    ) + fadeOut(tween(140))
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap)) {
                                        ActionCardDivider(startIndent = 0.dp)
                                        Text(
                                            text = "Fallback Tunnel URL (persists to Network Manager):",
                                            color = TextSecondary,
                                            fontFamily = ModernSans,
                                            fontSize = 11.5.sp
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val inputShape = RoundedCornerShape(CornerRadiusPill)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(ShareModalSpacing.InputHeight)
                                                    .clip(inputShape)
                                                    .background(Surface2)
                                                    .border(ShareModalSpacing.BorderThin, GlassHairline, inputShape)
                                                    .padding(horizontal = ShareModalSpacing.CardPadding),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (tunnelDraftInput.isEmpty()) {
                                                    Text(
                                                        text = "https://your-server.trycloudflare.com",
                                                        color = TextTertiary,
                                                        style = MonoSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                BasicTextField(
                                                    value = tunnelDraftInput,
                                                    onValueChange = { tunnelDraftInput = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp, fontFamily = JetBrainsMono),
                                                    cursorBrush = SolidColor(accent),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            AaxionButton(
                                                text = "Save",
                                                icon = Icons.Default.Save,
                                                variant = AaxionButtonVariant.PRIMARY,
                                                size = AaxionButtonSize.SM,
                                                accentColor = accent,
                                                onClick = {
                                                    scope.launch {
                                                        serverHandler.setTunnelUri(tunnelDraftInput)
                                                        showTunnelEditor = false
                                                        if (tunnelDraftInput.isBlank()) {
                                                            AaxionToast.show(context, "Cleared fallback tunnel URI")
                                                        } else {
                                                            AaxionToast.success("Saved fallback tunnel URI")
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                ActionCardDivider(startIndent = 0.dp)

                                Text(
                                    text = "LINK TYPE",
                                    color = TextTertiary,
                                    fontSize = 10.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap)
                                ) {
                                    ShareTypeChip(
                                        label = "One-Time Public",
                                        selected = linkType == ShareLinkType.ONE_TIME_PUBLIC,
                                        accent = accent,
                                        onClick = { linkType = ShareLinkType.ONE_TIME_PUBLIC },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ShareTypeChip(
                                        label = "Direct Auth Link",
                                        selected = linkType == ShareLinkType.DIRECT_AUTHENTICATED,
                                        accent = AccentAmber,
                                        onClick = { linkType = ShareLinkType.DIRECT_AUTHENTICATED },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(
                                    text = if (linkType == ShareLinkType.ONE_TIME_PUBLIC) {
                                        "No login required • Single-use download token consumed after first download."
                                    } else {
                                        "Includes your current session token • Reusable until access token expires."
                                    },
                                    color = TextTertiary,
                                    fontFamily = ModernSans,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        ActionSectionCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(ShareModalSpacing.ContentPadding),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(ShareModalSpacing.SectionGap)
                            ) {
                                when {
                                    selectedBaseUrl.isNullOrBlank() -> {
                                        Icon(
                                            imageVector = Icons.Default.QrCode2,
                                            contentDescription = null,
                                            tint = TextTertiary,
                                            modifier = Modifier.size(ShareModalSpacing.EmptyIconSize)
                                        )
                                        Text(
                                            text = if (routeMode == ShareRouteMode.TUNNEL) {
                                                "Save a Tunnel URI above to generate a remote share link & QR code."
                                            } else {
                                                "No Local LAN server URI detected. Switch to Tunnel or run LAN scan in Network Manager."
                                            },
                                            color = TextSecondary,
                                            fontFamily = ModernSans,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    linkType == ShareLinkType.ONE_TIME_PUBLIC && isRequestingTemp -> {
                                        Box(
                                            modifier = Modifier.size(ShareModalSpacing.QrSize),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                color = accent,
                                                modifier = Modifier.size(ShareModalSpacing.LoaderSize),
                                                strokeWidth = 2.5.dp
                                            )
                                        }
                                        Text(
                                            text = "Generating one-time share token...",
                                            color = TextSecondary,
                                            style = MonoSmall
                                        )
                                    }
                                    linkType == ShareLinkType.ONE_TIME_PUBLIC && tempError != null -> {
                                        Text(
                                            text = tempError ?: "Failed to generate temp link",
                                            color = AaxionDanger,
                                            fontFamily = ModernSans,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        AaxionButton(
                                            text = "Retry",
                                            icon = Icons.Default.Refresh,
                                            variant = AaxionButtonVariant.PRIMARY,
                                            size = AaxionButtonSize.SM,
                                            accentColor = accent,
                                            onClick = { regenerateSeq++ }
                                        )
                                    }
                                    activeShareUrl.isNotBlank() -> {
                                        if (qrMatrix != null) {
                                            QrCodeCard(
                                                matrix = qrMatrix,
                                                modifier = Modifier.size(ShareModalSpacing.QrSize)
                                            )
                                        }

                                        val urlShape = RoundedCornerShape(CornerRadiusSmall)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(urlShape)
                                                .background(Surface2)
                                                .border(ShareModalSpacing.BorderThin, GlassHairline, urlShape)
                                                .padding(
                                                    horizontal = ShareModalSpacing.PillHorizontal,
                                                    vertical = ShareModalSpacing.PillVertical
                                                )
                                        ) {
                                            Text(
                                                text = activeShareUrl,
                                                color = TextPrimary,
                                                style = MonoSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.MiddleEllipsis
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AaxionButton(
                                                text = "Copy Link",
                                                icon = Icons.Default.ContentCopy,
                                                variant = AaxionButtonVariant.PRIMARY,
                                                size = AaxionButtonSize.SM,
                                                accentColor = accent,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Share Link", activeShareUrl))
                                                    AaxionToast.success("Share link copied to clipboard")
                                                }
                                            )
                                            AaxionButton(
                                                text = "Share",
                                                icon = Icons.Default.Share,
                                                variant = AaxionButtonVariant.SECONDARY,
                                                size = AaxionButtonSize.SM,
                                                accentColor = accent,
                                                onClick = {
                                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_SUBJECT, file.name)
                                                        putExtra(Intent.EXTRA_TEXT, activeShareUrl)
                                                    }
                                                    runCatching {
                                                        context.startActivity(Intent.createChooser(sendIntent, "Share ${file.name}"))
                                                    }.onFailure {
                                                        AaxionToast.error("No share handler available")
                                                    }
                                                }
                                            )
                                            if (linkType == ShareLinkType.ONE_TIME_PUBLIC) {
                                                AaxionIconButton(
                                                    icon = Icons.Default.Refresh,
                                                    contentDescription = "Generate new one-time link",
                                                    variant = AaxionButtonVariant.TONAL,
                                                    size = ShareModalSpacing.CloseButtonSize,
                                                    iconSize = ShareModalSpacing.CloseIconSize,
                                                    accentColor = accent,
                                                    onClick = { regenerateSeq++ }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ShareModalSpacing.ItemGap))
                AaxionButton(
                    text = "Close",
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.MD,
                    fullWidth = true,
                    accentColor = accent,
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
internal fun ShareRoutePill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) tint.copy(alpha = 0.14f) else Surface2.copy(alpha = 0.7f))
            .border(
                width = ShareModalSpacing.BorderEmphasis,
                color = if (selected) tint.copy(alpha = 0.55f) else GlassHairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = ShareModalSpacing.PillHorizontal,
                vertical = ShareModalSpacing.PillVertical
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap)
    ) {
        Box(
            modifier = Modifier
                .size(ShareModalSpacing.PillBadgeSize)
                .clip(CircleShape)
                .background(if (selected) tint.copy(alpha = 0.2f) else GlassTonalFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) tint else TextSecondary,
                modifier = Modifier.size(ShareModalSpacing.PillIconSize)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 12.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = if (selected) tint else TextTertiary,
                style = MonoSmall,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        }
    }
}

@Composable
internal fun ShareTypeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusSmall)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else Surface2.copy(alpha = 0.7f))
            .border(
                width = ShareModalSpacing.BorderThin,
                color = if (selected) accent.copy(alpha = 0.55f) else GlassHairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = ShareModalSpacing.PillHorizontal,
                vertical = ShareModalSpacing.PillVertical
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 11.5.sp,
            fontFamily = ModernSans,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun QrCodeCard(
    matrix: QrMatrix,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusMedium)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White)
            .border(ShareModalSpacing.BorderEmphasis, Color.White.copy(alpha = 0.85f), shape)
            .padding(ShareModalSpacing.QrPadding)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val modulesCount = matrix.size
            if (modulesCount <= 0) return@Canvas
            val cellSize = minOf(size.width, size.height) / modulesCount.toFloat()
            val offsetX = (size.width - cellSize * modulesCount) / 2f
            val offsetY = (size.height - cellSize * modulesCount) / 2f
            for (y in 0 until modulesCount) {
                for (x in 0 until modulesCount) {
                    if (matrix.isDark(x, y)) {
                        val left = floor(offsetX + x * cellSize)
                        val top = floor(offsetY + y * cellSize)
                        val right = floor(offsetX + (x + 1) * cellSize)
                        val bottom = floor(offsetY + (y + 1) * cellSize)
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(left, top),
                            size = Size(
                                (right - left).coerceAtLeast(1f),
                                (bottom - top).coerceAtLeast(1f)
                            )
                        )
                    }
                }
            }
        }
    }
}
