package com.codershubinc.aaxion_mob.feature.drive.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.AnonymousUploadTokenDto
import com.codershubinc.aaxion_mob.core.model.ShareTokenSummary
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionCardDivider
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ActiveLinksModal(
    serverUri: String,
    token: String,
    canReadShare: Boolean,
    canWriteShare: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val tokenManager = remember { TokenManager.getInstance(context) }

    var activeTab by remember { mutableIntStateOf(if (canWriteShare) 0 else 1) }
    var isLoading by remember { mutableStateOf(true) }
    var uploads by remember { mutableStateOf<List<AnonymousUploadTokenDto>>(emptyList()) }
    var shares by remember { mutableStateOf<List<ShareTokenSummary>>(emptyList()) }
    var reloadSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(serverUri, token, reloadSeq) {
        isLoading = true
        withContext(Dispatchers.IO) {
            val api = Fetcher.getInstance().getService(serverUri)
            if (canWriteShare) {
                runCatching {
                    val r = tokenManager.withAuthRetry(serverUri, token) { a ->
                        api.listAnonymousUploadTokens("Bearer $a")
                    }
                    if (r.isSuccessful) uploads = r.body()?.tokens.orEmpty()
                }
            }
            if (canReadShare) {
                runCatching {
                    val r = tokenManager.withAuthRetry(serverUri, token) { a ->
                        api.listShareTokens("Bearer $a")
                    }
                    if (r.isSuccessful) shares = r.body()?.shares.orEmpty()
                }
            }
        }
        isLoading = false
    }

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
                                Icon(Icons.Default.Link, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ACTIVE LINKS", color = accent, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                Text("Guest Uploads & Shares", color = TextPrimary, fontFamily = ModernSans, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            GlassPillIconButton(
                                onClick = { reloadSeq++ },
                                icon = Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                size = 34.dp,
                                iconSize = 16.dp,
                                tint = TextSecondary,
                                accentHighlight = accent
                            )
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

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canWriteShare) {
                                ShareTypeChip(
                                    label = "Guest Uploads (${uploads.size})",
                                    selected = activeTab == 0,
                                    accent = AccentEmerald,
                                    onClick = { activeTab = 0 },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (canReadShare) {
                                ShareTypeChip(
                                    label = "Shared Links (${shares.size})",
                                    selected = activeTab == 1,
                                    accent = accent,
                                    onClick = { activeTab = 1 },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (isLoading) {
                            Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = accent, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            }
                        } else if (activeTab == 0) {
                            if (uploads.isEmpty()) {
                                Text("No active guest upload links.", color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                            } else {
                                ActionSectionCard {
                                    uploads.forEachIndexed { idx, item ->
                                        if (idx > 0) ActionCardDivider(startIndent = 12.dp)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = item.label.ifBlank { item.targetDir.substringAfterLast('/') },
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.uploadsRemaining}/${item.maxUploads} left${if (item.hasPin) " • PIN" else ""} • ${item.targetDir}",
                                                    color = TextTertiary,
                                                    style = MonoSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.MiddleEllipsis
                                                )
                                                if (item.recentUploads.isNotEmpty()) {
                                                    val latest = item.recentUploads.first()
                                                    Text(
                                                        text = "Latest: ${latest.filename}${if (latest.uploaderName.isNotBlank()) " by ${latest.uploaderName}" else ""}",
                                                        color = AccentEmerald,
                                                        fontSize = 10.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            AaxionIconButton(
                                                icon = Icons.Default.ContentCopy,
                                                contentDescription = "Copy URL",
                                                variant = AaxionButtonVariant.SECONDARY,
                                                size = 32.dp,
                                                iconSize = 15.dp,
                                                accentColor = accent,
                                                onClick = {
                                                    val url = "${serverUri.trimEnd('/')}${item.uploadPath.ifBlank { "/upload?token=${item.token}" }}"
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Upload URL", url))
                                                    AaxionToast.success("Upload link copied")
                                                }
                                            )
                                            AaxionIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Revoke",
                                                variant = AaxionButtonVariant.DANGER,
                                                size = 32.dp,
                                                iconSize = 15.dp,
                                                tintOverride = AaxionDanger,
                                                onClick = {
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) {
                                                            runCatching {
                                                                val api = Fetcher.getInstance().getService(serverUri)
                                                                tokenManager.withAuthRetry(serverUri, token) { a ->
                                                                    api.revokeAnonymousUploadToken(item.token, "Bearer $a")
                                                                }
                                                            }
                                                        }
                                                        AaxionToast.show(context, "Upload link revoked")
                                                        reloadSeq++
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            if (shares.isEmpty()) {
                                Text("No active share links.", color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                            } else {
                                ActionSectionCard {
                                    shares.forEachIndexed { idx, item ->
                                        if (idx > 0) ActionCardDivider(startIndent = 12.dp)
                                        val sharePath = if (item.shareMode != "file" || item.hasPin) "/share/${item.token}" else "/api/v1/share/temp/${item.token}"
                                        val dlText = if (item.maxDownloads > 0) "${item.downloadCount}/${item.maxDownloads} dl" else "${item.downloadCount} dl (∞)"
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = item.label.ifBlank { item.filePath.substringAfterLast('/') },
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.shareMode.uppercase()} • $dlText${if (item.hasPin) " • PIN" else ""}",
                                                    color = TextTertiary,
                                                    style = MonoSmall,
                                                    maxLines = 1
                                                )
                                            }
                                            if (item.token.isNotBlank()) {
                                                AaxionIconButton(
                                                    icon = Icons.Default.ContentCopy,
                                                    contentDescription = "Copy URL",
                                                    variant = AaxionButtonVariant.SECONDARY,
                                                    size = 32.dp,
                                                    iconSize = 15.dp,
                                                    accentColor = accent,
                                                    onClick = {
                                                        val url = "${serverUri.trimEnd('/')}$sharePath"
                                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                        cm?.setPrimaryClip(ClipData.newPlainText("Share URL", url))
                                                        AaxionToast.success("Share link copied")
                                                    }
                                                )
                                                AaxionIconButton(
                                                    icon = Icons.Default.Delete,
                                                    contentDescription = "Revoke",
                                                    variant = AaxionButtonVariant.DANGER,
                                                    size = 32.dp,
                                                    iconSize = 15.dp,
                                                    tintOverride = AaxionDanger,
                                                    onClick = {
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) {
                                                                runCatching {
                                                                    val api = Fetcher.getInstance().getService(serverUri)
                                                                    tokenManager.withAuthRetry(serverUri, token) { a ->
                                                                        api.revokeShareToken(item.token, "Bearer $a")
                                                                    }
                                                                }
                                                            }
                                                            AaxionToast.show(context, "Share link revoked")
                                                            reloadSeq++
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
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
