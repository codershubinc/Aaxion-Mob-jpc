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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.runtime.mutableLongStateOf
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
import com.codershubinc.aaxion_mob.core.model.AnonymousUploadCreateRequest
import com.codershubinc.aaxion_mob.core.model.AnonymousUploadCreateResponse
import com.codershubinc.aaxion_mob.core.model.ShareRouteMode
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.LocalServerHandler
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.QrCodeMatrixEncoder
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnonymousUploadModal(
    targetDir: String,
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

    var label by remember { mutableStateOf("") }
    var maxUploads by remember { mutableIntStateOf(5) }
    var expiryHours by remember { mutableIntStateOf(24) }
    var maxFileSize by remember { mutableLongStateOf(1024L * 1024L * 1024L) } // 1 GB
    var allowedTypePreset by remember { mutableStateOf("all") }
    var usePin by remember { mutableStateOf(true) }
    var requireNote by remember { mutableStateOf(false) }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<AnonymousUploadCreateResponse?>(null) }
    var routeMode by remember {
        mutableStateOf(if (resolvedBases.tunnelBaseUrl != null) ShareRouteMode.TUNNEL else ShareRouteMode.LOCAL)
    }

    val folderName = targetDir.trimEnd('/').substringAfterLast('/').ifBlank { "Root" }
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
                                    .background(AccentEmerald.copy(alpha = 0.14f))
                                    .border(0.8.dp, AccentEmerald.copy(alpha = 0.35f), badgeShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "GUEST UPLOAD LINK",
                                    color = AccentEmerald,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = folderName,
                                    color = TextPrimary,
                                    fontFamily = ModernSans,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = targetDir,
                                    color = TextTertiary,
                                    style = MonoSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.MiddleEllipsis
                                )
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
                                    OutlinedTextField(
                                        value = label,
                                        onValueChange = { label = it },
                                        label = { Text("Title / Label (optional)", fontSize = 12.sp) },
                                        placeholder = { Text("e.g. Trip photos", fontSize = 12.sp) },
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

                                    OptionLabel("FILE LIMIT")
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(1, 5, 10, 25, 50).forEach { count ->
                                            ShareTypeChip(
                                                label = "$count ${if (count == 1) "file" else "files"}",
                                                selected = maxUploads == count,
                                                accent = AccentEmerald,
                                                onClick = { maxUploads = count }
                                            )
                                        }
                                    }

                                    OptionLabel("EXPIRES AFTER")
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(1 to "1h", 6 to "6h", 24 to "24h", 72 to "3d", 168 to "7d").forEach { (hrs, text) ->
                                            ShareTypeChip(
                                                label = text,
                                                selected = expiryHours == hrs,
                                                accent = accent,
                                                onClick = { expiryHours = hrs }
                                            )
                                        }
                                    }

                                    OptionLabel("MAX SIZE PER FILE")
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            100L * 1024 * 1024 to "100 MB",
                                            1024L * 1024 * 1024 to "1 GB",
                                            5L * 1024 * 1024 * 1024 to "5 GB",
                                            10L * 1024 * 1024 * 1024 to "10 GB"
                                        ).forEach { (bytes, text) ->
                                            ShareTypeChip(
                                                label = text,
                                                selected = maxFileSize == bytes,
                                                accent = accent,
                                                onClick = { maxFileSize = bytes }
                                            )
                                        }
                                    }

                                    OptionLabel("ALLOWED FILE TYPES")
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            "all" to "All Files",
                                            "images_videos" to "Photos & Videos",
                                            "docs" to "Documents"
                                        ).forEach { (key, text) ->
                                            ShareTypeChip(
                                                label = text,
                                                selected = allowedTypePreset == key,
                                                accent = accent,
                                                onClick = { allowedTypePreset = key }
                                            )
                                        }
                                    }

                                    ActionCardDivider(startIndent = 0.dp)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto 4-digit PIN lock", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Generated automatically & hashed on server", color = TextTertiary, fontSize = 11.sp)
                                        }
                                        Switch(
                                            checked = usePin,
                                            onCheckedChange = { usePin = it },
                                            colors = SwitchDefaults.colors(checkedTrackColor = AccentEmerald, checkedThumbColor = Color.White)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Require uploader name", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Guests enter a name before dropping files", color = TextTertiary, fontSize = 11.sp)
                                        }
                                        Switch(
                                            checked = requireNote,
                                            onCheckedChange = { requireNote = it },
                                            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White)
                                        )
                                    }
                                }
                            }

                            AaxionButton(
                                text = if (isSubmitting) "Creating Link..." else "Create Upload Link",
                                icon = Icons.Default.UploadFile,
                                variant = AaxionButtonVariant.PRIMARY,
                                size = AaxionButtonSize.MD,
                                fullWidth = true,
                                enabled = !isSubmitting,
                                accentColor = AccentEmerald,
                                onClick = {
                                    isSubmitting = true
                                    errorMsg = null
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val api = Fetcher.getInstance().getService(effectiveUri)
                                                val req = AnonymousUploadCreateRequest(
                                                    targetDir = targetDir,
                                                    label = label.trim(),
                                                    maxUploads = maxUploads,
                                                    expiryHours = expiryHours,
                                                    maxFileSize = maxFileSize,
                                                    usePin = usePin,
                                                    allowedTypes = if (allowedTypePreset == "all") emptyList() else listOf(allowedTypePreset),
                                                    requireNote = requireNote
                                                )
                                                val resp = tokenManager.withAuthRetry(effectiveUri, token) { auth ->
                                                    api.generateAnonymousUploadToken(req, "Bearer $auth")
                                                }
                                                if (resp.isSuccessful && resp.body() != null) {
                                                    Result.success(resp.body()!!)
                                                } else {
                                                    Result.failure(
                                                        IllegalStateException(
                                                            ApiErrorFormatter.formatRetrofitError(resp, "create upload link", "Unable to create upload link")
                                                        )
                                                    )
                                                }
                                            }.getOrElse { Result.failure(it) }
                                        }
                                        isSubmitting = false
                                        res.onSuccess { created = it }
                                            .onFailure { errorMsg = it.message ?: "Failed to create upload link" }
                                    }
                                }
                            )
                        } else {
                            val selectedBase = when (routeMode) {
                                ShareRouteMode.LOCAL -> resolvedBases.localBaseUrl
                                ShareRouteMode.TUNNEL -> resolvedBases.tunnelBaseUrl
                            } ?: effectiveUri.trimEnd('/')
                            val uploadPath = activeResult.uploadPath.ifBlank { "/upload?token=${activeResult.token}" }
                            val finalUrl = "${selectedBase.trimEnd('/')}$uploadPath"
                            val qrMatrix = remember(finalUrl) { QrCodeMatrixEncoder.encode(finalUrl, marginModules = 1) }

                            ActionSectionCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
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
                                                .background(AccentEmerald.copy(alpha = 0.14f))
                                                .border(1.dp, AccentEmerald.copy(alpha = 0.4f), pinShape)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
                                                Column {
                                                    Text("4-DIGIT PIN (SHOWN ONCE)", color = AccentEmerald, fontFamily = JetBrainsMono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                                    Text("Share separately or copy together", color = TextTertiary, fontSize = 10.5.sp)
                                                }
                                            }
                                            Text(
                                                text = activeResult.pin.orEmpty(),
                                                color = TextPrimary,
                                                fontFamily = JetBrainsMono,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 4.sp
                                            )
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
                                            accentColor = AccentEmerald,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Upload URL", finalUrl))
                                                AaxionToast.success("Upload URL copied")
                                            }
                                        )
                                        if (!activeResult.pin.isNullOrBlank()) {
                                            AaxionButton(
                                                text = "Copy PIN",
                                                icon = Icons.Default.Lock,
                                                variant = AaxionButtonVariant.SECONDARY,
                                                size = AaxionButtonSize.SM,
                                                accentColor = AccentEmerald,
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Upload PIN", activeResult.pin))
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
                                                runCatching { context.startActivity(Intent.createChooser(send, "Share upload link")) }
                                            }
                                        )
                                    }
                                    AaxionButton(
                                        text = "Create Another Link",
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

@Composable
private fun OptionLabel(text: String) {
    Text(
        text = text,
        color = TextTertiary,
        fontFamily = JetBrainsMono,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp
    )
}
