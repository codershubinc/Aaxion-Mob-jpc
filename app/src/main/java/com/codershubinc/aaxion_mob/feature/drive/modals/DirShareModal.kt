package com.codershubinc.aaxion_mob.feature.drive.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.CreateShareRequest
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.ShareRouteMode
import com.codershubinc.aaxion_mob.core.model.TempShareResponse
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.LocalServerHandler
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.QrCodeMatrixEncoder
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionCardDivider
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Share an entire directory OR a ticked subset of files in the current directory
 * with configurable expiry, download cap (or unlimited), optional 4-digit PIN, and ZIP download on the web page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirShareModal(
    baseDir: String,
    availableItems: List<FileItem>,
    initialSelectedNames: List<String> = emptyList(),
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

    val effectiveUri = serverState.activeServerUri.ifBlank { activeServerUri }
    val resolvedBases = remember(
        effectiveUri,
        serverState.tunnelUri,
        serverState.checkedEndpoints,
        serverState.discoveredLanUris,
        serverState.savedUri
    ) {
        AaxionUrlBuilder.resolveShareBaseUrls(
            activeServerUri = effectiveUri,
            configuredTunnelUri = serverState.tunnelUri,
            checkedEndpoints = serverState.checkedEndpoints,
            discoveredLanUris = serverState.discoveredLanUris,
            savedUri = serverState.savedUri
        )
    }

    var shareMode by remember { mutableStateOf(if (initialSelectedNames.isNotEmpty()) "files" else "dir") }
    val tickedNames = remember {
        mutableStateListOf<String>().apply { addAll(initialSelectedNames) }
    }
    var label by remember { mutableStateOf("") }
    var ttlMinutes by remember { mutableIntStateOf(24 * 60) }
    var maxDownloads by remember { mutableIntStateOf(0) } // 0 = unlimited until expiry
    var usePin by remember { mutableStateOf(false) }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<TempShareResponse?>(null) }
    var routeMode by remember {
        mutableStateOf(if (resolvedBases.tunnelBaseUrl != null) ShareRouteMode.TUNNEL else ShareRouteMode.LOCAL)
    }

    val folderName = baseDir.trimEnd('/').substringAfterLast('/').ifBlank { "Root" }
    val modalShape = RoundedCornerShape(CornerRadiusModal)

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
                .background(ScrimDark)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .clip(modalShape)
                        .background(SurfaceModalOled)
                        .border(1.dp, GlassBrushes.modalTopLitBorder(), modalShape)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val badgeShape = RoundedCornerShape(CornerRadiusSmall)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(badgeShape)
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(0.8.dp, accent.copy(alpha = 0.35f), badgeShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.FolderShared, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("SHARE FILES / FOLDER", color = accent, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                Text(folderName, color = TextPrimary, fontFamily = ModernSans, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(baseDir, color = TextTertiary, style = MonoSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            }
                            GlassPillIconButton(
                                onClick = onDismiss,
                                icon = Icons.Default.Close,
                                contentDescription = "Close",
                                size = 34.dp,
                                iconSize = 16.dp,
                                tint = TextSecondary,
                                accentHighlight = accent
                            )
                        }

                        if (errorMsg != null) {
                            val errShape = RoundedCornerShape(CornerRadiusSmall)
                            Text(
                                text = errorMsg.orEmpty(),
                                color = AaxionDanger,
                                fontFamily = ModernSans,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(errShape)
                                    .background(AaxionDanger.copy(alpha = 0.12f))
                                    .border(0.8.dp, AaxionDanger.copy(alpha = 0.35f), errShape)
                                    .padding(10.dp)
                            )
                        }

                        val activeResult = created
                        if (activeResult == null) {
                            ActionSectionCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ShareTypeChip(
                                            label = "Entire Folder",
                                            selected = shareMode == "dir",
                                            accent = accent,
                                            onClick = { shareMode = "dir" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ShareTypeChip(
                                            label = "Ticked Files (${tickedNames.size})",
                                            selected = shareMode == "files",
                                            accent = accent,
                                            onClick = { shareMode = "files" },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    if (shareMode == "files") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("TICK FILES TO SHARE", color = TextTertiary, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = if (tickedNames.size == availableItems.size && availableItems.isNotEmpty()) "Clear All" else "Select All",
                                                color = accent,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.clickable {
                                                    if (tickedNames.size == availableItems.size) {
                                                        tickedNames.clear()
                                                    } else {
                                                        tickedNames.clear()
                                                        tickedNames.addAll(availableItems.map { it.name })
                                                    }
                                                }
                                            )
                                        }
                                        val listShape = RoundedCornerShape(CornerRadiusSmall)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 190.dp)
                                                .clip(listShape)
                                                .background(Surface2)
                                                .border(0.75.dp, GlassHairline, listShape)
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            if (availableItems.isEmpty()) {
                                                Text("No items in this folder.", color = TextTertiary, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                                            }
                                            availableItems.forEachIndexed { idx, item ->
                                                if (idx > 0) ActionCardDivider(startIndent = 10.dp)
                                                val checked = item.name in tickedNames
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            if (checked) tickedNames.remove(item.name) else tickedNames.add(item.name)
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { on ->
                                                            if (on && !checked) tickedNames.add(item.name)
                                                            else if (!on) tickedNames.remove(item.name)
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = accent)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(item.name, color = TextPrimary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(
                                                            text = if (item.isDir) "Folder" else IntentUtils.formatFileSize(item.size),
                                                            color = TextTertiary,
                                                            style = MonoSmall
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = label,
                                        onValueChange = { label = it },
                                        label = { Text("Share Label (optional)", fontSize = 12.sp) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accent,
                                            unfocusedBorderColor = GlassHairline,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary,
                                            cursorColor = accent
                                        ),
                                        shape = RoundedCornerShape(CornerRadiusPill),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Text("EXPIRES AFTER", color = TextTertiary, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(60 to "1h", 360 to "6h", 1440 to "24h", 4320 to "3d", 10080 to "7d").forEach { (mins, text) ->
                                            ShareTypeChip(label = text, selected = ttlMinutes == mins, accent = accent, onClick = { ttlMinutes = mins })
                                        }
                                    }

                                    Text("DOWNLOAD LIMIT", color = TextTertiary, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0 to "Unlimited", 1 to "1", 5 to "5", 10 to "10", 25 to "25").forEach { (cap, text) ->
                                            ShareTypeChip(label = text, selected = maxDownloads == cap, accent = AccentEmerald, onClick = { maxDownloads = cap })
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Protect with 4-digit PIN", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Auto-generated when link is created", color = TextTertiary, fontSize = 11.sp)
                                        }
                                        Switch(
                                            checked = usePin,
                                            onCheckedChange = { usePin = it },
                                            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White)
                                        )
                                    }
                                }
                            }

                            AaxionButton(
                                text = if (isSubmitting) "Generating Share Link..." else "Create Share Link",
                                icon = Icons.Default.FolderShared,
                                variant = AaxionButtonVariant.PRIMARY,
                                size = AaxionButtonSize.MD,
                                fullWidth = true,
                                enabled = !isSubmitting && (shareMode == "dir" || tickedNames.isNotEmpty()),
                                accentColor = accent,
                                onClick = {
                                    isSubmitting = true
                                    errorMsg = null
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val api = Fetcher.getInstance().getService(effectiveUri)
                                                val req = CreateShareRequest(
                                                    path = baseDir,
                                                    shareMode = shareMode,
                                                    items = if (shareMode == "files") tickedNames.toList() else emptyList(),
                                                    label = label.trim(),
                                                    maxDownloads = maxDownloads,
                                                    ttlMinutes = ttlMinutes,
                                                    usePin = usePin
                                                )
                                                val resp = tokenManager.withAuthRetry(effectiveUri, token) { auth ->
                                                    api.requestShare(req, "Bearer $auth")
                                                }
                                                if (resp.isSuccessful && resp.body() != null) {
                                                    Result.success(resp.body()!!)
                                                } else {
                                                    Result.failure(
                                                        IllegalStateException(
                                                            ApiErrorFormatter.formatRetrofitError(resp, "share", "Unable to create share link")
                                                        )
                                                    )
                                                }
                                            }.getOrElse { Result.failure(it) }
                                        }
                                        isSubmitting = false
                                        res.onSuccess { created = it }
                                            .onFailure { errorMsg = it.message ?: "Failed to create share link" }
                                    }
                                }
                            )
                        } else {
                            val selectedBase = when (routeMode) {
                                ShareRouteMode.LOCAL -> resolvedBases.localBaseUrl
                                ShareRouteMode.TUNNEL -> resolvedBases.tunnelBaseUrl
                            } ?: effectiveUri.trimEnd('/')
                            val sharePath = activeResult.shareLink.ifBlank { "/share/${activeResult.token}" }
                            val finalUrl = "${selectedBase.trimEnd('/')}$sharePath"
                            val qrMatrix = remember(finalUrl) { QrCodeMatrixEncoder.encode(finalUrl, marginModules = 1) }

                            ActionSectionCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ShareRoutePill(
                                            title = "Local (LAN)",
                                            subtitle = resolvedBases.localBaseUrl ?: "Unavailable",
                                            icon = Icons.Default.Wifi,
                                            selected = routeMode == ShareRouteMode.LOCAL,
                                            tint = AccentEmerald,
                                            onClick = { routeMode = ShareRouteMode.LOCAL },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ShareRoutePill(
                                            title = "Tunnel (Remote)",
                                            subtitle = resolvedBases.tunnelBaseUrl ?: "Configure in Network",
                                            icon = Icons.Default.Public,
                                            selected = routeMode == ShareRouteMode.TUNNEL,
                                            tint = accent,
                                            onClick = { routeMode = ShareRouteMode.TUNNEL },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    if (!activeResult.pin.isNullOrBlank()) {
                                        val pinShape = RoundedCornerShape(CornerRadiusSmall)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(pinShape)
                                                .background(accent.copy(alpha = 0.14f))
                                                .border(1.dp, accent.copy(alpha = 0.4f), pinShape)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                                Text("4-DIGIT PIN", color = accent, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(activeResult.pin.orEmpty(), color = TextPrimary, fontFamily = JetBrainsMono, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                                        }
                                    }

                                    if (qrMatrix != null) {
                                        QrCodeCard(matrix = qrMatrix, modifier = Modifier.size(180.dp))
                                    }

                                    val urlShape = RoundedCornerShape(CornerRadiusSmall)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(urlShape)
                                            .background(Surface2)
                                            .border(0.75.dp, GlassHairline, urlShape)
                                            .padding(10.dp)
                                    ) {
                                        Text(finalUrl, color = TextPrimary, style = MonoSmall, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
                                    }

                                    val shareText = buildString {
                                        append(finalUrl)
                                        if (!activeResult.pin.isNullOrBlank()) {
                                            append("\nPIN: ")
                                            append(activeResult.pin)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AaxionButton(
                                            text = "Copy URL",
                                            icon = Icons.Default.ContentCopy,
                                            variant = AaxionButtonVariant.PRIMARY,
                                            size = AaxionButtonSize.SM,
                                            accentColor = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Share URL", finalUrl))
                                                AaxionToast.success("Share URL copied")
                                            }
                                        )
                                        if (!activeResult.pin.isNullOrBlank()) {
                                            AaxionButton(
                                                text = "Copy PIN",
                                                icon = Icons.Default.Lock,
                                                variant = AaxionButtonVariant.SECONDARY,
                                                size = AaxionButtonSize.SM,
                                                accentColor = accent,
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Share PIN", activeResult.pin))
                                                    AaxionToast.success("PIN copied")
                                                }
                                            )
                                        }
                                        AaxionButton(
                                            text = "Share",
                                            icon = Icons.Default.Share,
                                            variant = AaxionButtonVariant.SECONDARY,
                                            size = AaxionButtonSize.SM,
                                            accentColor = accent,
                                            onClick = {
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                                }
                                                runCatching { context.startActivity(Intent.createChooser(send, "Share link")) }
                                            }
                                        )
                                    }
                                    AaxionButton(
                                        text = "New Share Link",
                                        icon = Icons.Default.Refresh,
                                        variant = AaxionButtonVariant.GHOST,
                                        size = AaxionButtonSize.SM,
                                        fullWidth = true,
                                        accentColor = accent,
                                        onClick = { created = null }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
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
