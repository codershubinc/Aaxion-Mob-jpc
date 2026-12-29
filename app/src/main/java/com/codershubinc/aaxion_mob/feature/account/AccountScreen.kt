package com.codershubinc.aaxion_mob.feature.account

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.core.data.LocalAuthState
import com.codershubinc.aaxion_mob.core.data.LocalTokenManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.AccessibleDirsResponse
import com.codershubinc.aaxion_mob.core.model.AdminReviewRequestBody
import com.codershubinc.aaxion_mob.core.model.AdminUserSummaryDto
import com.codershubinc.aaxion_mob.core.model.NotificationDto
import com.codershubinc.aaxion_mob.core.model.PermissionRequestBody
import com.codershubinc.aaxion_mob.core.model.PermissionRequestDto
import com.codershubinc.aaxion_mob.core.model.RenameDeviceRequest
import com.codershubinc.aaxion_mob.core.model.ScopeInfoDto
import com.codershubinc.aaxion_mob.core.model.UserDeviceDto
import com.codershubinc.aaxion_mob.core.model.UserProfileDto
import com.codershubinc.aaxion_mob.core.model.UserSessionDto
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsIconBadge
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsSectionHeader
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsStatusPill
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

private fun extractServerErrorMessage(res: retrofit2.Response<*>, fallback: String): String =
    com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatRetrofitError(
        response = res,
        fallbackMessage = fallback
    )

private data class AccountPageState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val profile: UserProfileDto? = null,
    val effectiveScopes: List<String> = emptyList(),
    val devices: List<UserDeviceDto> = emptyList(),
    val sessions: List<UserSessionDto> = emptyList(),
    val catalog: List<ScopeInfoDto> = emptyList(),
    val myRequests: List<PermissionRequestDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0,
    val adminUsers: List<AdminUserSummaryDto> = emptyList(),
    val adminRequests: List<PermissionRequestDto> = emptyList(),
    val accessibleDirs: AccessibleDirsResponse? = null
)

private data class MediaTarget(
    val userId: Long,
    val kind: String,
    val currentUrl: String,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(
    serverUri: String,
    token: String,
    onBackClick: () -> Unit,
    wrapWithBackground: Boolean = false
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    val tokenManager = LocalTokenManager.current ?: remember { TokenManager.getInstance(context) }
    val authState = LocalAuthState.current
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val liveServerState by serverHandler.state.collectAsState()
    val resolvedUri = liveServerState.activeServerUri.ifBlank { ServerHandler.resolveForRequest(serverUri) }
    val effectiveToken = authState.accessToken?.ifBlank { null } ?: token

    var ui by remember { mutableStateOf(AccountPageState()) }
    var isMutating by remember { mutableStateOf(false) }

    var showEditProfile by remember { mutableStateOf(false) }
    var mediaTarget by remember { mutableStateOf<MediaTarget?>(null) }
    var renameDeviceTarget by remember { mutableStateOf<UserDeviceDto?>(null) }
    var selectedReqScopes by remember { mutableStateOf(setOf<String>()) }
    var reqReason by remember { mutableStateOf("") }

    var showCreateUserDialog by remember { mutableStateOf(false) }
    var editingAdminUser by remember { mutableStateOf<AdminUserSummaryDto?>(null) }
    var reviewingReq by remember { mutableStateOf<Pair<PermissionRequestDto, Boolean>?>(null) }
    var sessionsExpanded by remember { mutableStateOf(false) }

    fun loadAll(showSpinner: Boolean = false) {
        if (resolvedUri.isBlank()) {
            ui = ui.copy(isLoading = false, error = "No active server connection.")
            return
        }
        scope.launch {
            if (showSpinner) ui = ui.copy(isLoading = true, error = null)
            try {
                val next = withContext(Dispatchers.IO) {
                    val api = Fetcher.getInstance().getService(resolvedUri)
                    coroutineScope {
                        val meDef = async { tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getMe("Bearer $it") } }
                        val devDef = async { tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getDevices("Bearer $it") } }
                        val sessDef = async { tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getSessions("Bearer $it") } }
                        val catDef = async { tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getPermissionsCatalog("Bearer $it") } }
                        val reqDef = async { tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getMyPermissionRequests("Bearer $it") } }
                        val notifDef = async { tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getNotifications("Bearer $it") } }
                        val dirsDef = async {
                            runCatching {
                                tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getAccessibleDirs("Bearer $it") }.body()
                            }.getOrNull()
                        }

                        val meRes = meDef.await()
                        val meBody = meRes.body()
                        val user = meBody?.user
                        if (meRes.isSuccessful && user != null) {
                            tokenManager.applyUserProfile(user, meBody.effectiveScopes)
                            tokenManager.onIncomingNotification(meBody.unreadNotificationCount)
                        }
                        val effScopes = meBody?.effectiveScopes?.ifEmpty { user?.scopes.orEmpty() }.orEmpty()
                        val isAdmin = user?.role.equals("admin", ignoreCase = true) ||
                            "*" in effScopes || "SYSTEM_ADMIN" in effScopes

                        val adminUsers = if (isAdmin) {
                            runCatching {
                                tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getAdminUsers("Bearer $it") }.body()?.users.orEmpty()
                            }.getOrDefault(emptyList())
                        } else emptyList()

                        val adminReqs = if (isAdmin) {
                            runCatching {
                                tokenManager.withAuthRetry(resolvedUri, effectiveToken) { api.getAdminPermissionRequests(null, "Bearer $it") }.body()?.requests.orEmpty()
                            }.getOrDefault(emptyList())
                        } else emptyList()

                        val notifBody = notifDef.await().body()
                        AccountPageState(
                            isLoading = false,
                            error = if (!meRes.isSuccessful) extractServerErrorMessage(meRes, "Unable to load account.") else null,
                            profile = user,
                            effectiveScopes = effScopes,
                            devices = devDef.await().body()?.devices.orEmpty(),
                            sessions = sessDef.await().body()?.sessions.orEmpty(),
                            catalog = catDef.await().body()?.scopes.orEmpty(),
                            myRequests = reqDef.await().body()?.requests.orEmpty(),
                            notifications = notifBody?.notifications.orEmpty(),
                            unreadCount = notifBody?.unreadCount ?: meBody?.unreadNotificationCount ?: 0,
                            adminUsers = adminUsers,
                            adminRequests = adminReqs,
                            accessibleDirs = dirsDef.await()
                        )
                    }
                }
                ui = next
            } catch (e: Exception) {
                ui = ui.copy(isLoading = false, error = e.localizedMessage ?: "Failed to load account.")
            }
        }
    }

    LaunchedEffect(resolvedUri) {
        loadAll(showSpinner = ui.profile == null)
    }

    fun uploadUserImageFromUri(target: MediaTarget, uri: Uri) {
        scope.launch {
            isMutating = true
            try {
                val res = withContext(Dispatchers.IO) {
                    val cr = context.contentResolver
                    val mime = cr.getType(uri) ?: "image/jpeg"
                    val fileName = cr.query(uri, null, null, null, null)?.use { c ->
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                    } ?: "upload.jpg"
                    val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read selected image.")
                    val part = MultipartBody.Part.createFormData(
                        "file",
                        fileName,
                        bytes.toRequestBody(mime.toMediaTypeOrNull())
                    )
                    tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                        Fetcher.getInstance().getService(resolvedUri)
                            .uploadUserMediaMultipart(target.userId, target.kind, part, "Bearer $t")
                    }
                }
                if (res.isSuccessful) {
                    val nextUrl = res.body()?.url.orEmpty()
                    if (target.userId == ui.profile?.id && nextUrl.isNotBlank()) {
                        tokenManager.applyAvatarUrl(target.kind, nextUrl)
                    }
                    AaxionToast.success("${target.label} updated")
                    mediaTarget = null
                    loadAll(showSpinner = false)
                } else {
                    AaxionToast.error(extractServerErrorMessage(res, "Upload failed"))
                }
            } catch (e: Exception) {
                AaxionToast.error(e.localizedMessage ?: "Upload failed")
            } finally {
                isMutating = false
            }
        }
    }

    val content = @Composable {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = if (wrapWithBackground) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Account & Access",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        GlassPillIconButton(
                            onClick = onBackClick,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            size = AccountSpacing.HeaderButtonSize,
                            iconSize = AccountSpacing.HeaderIconSize,
                            tint = TextPrimary,
                            accentHighlight = accentColor,
                            modifier = Modifier.padding(start = AccountSpacing.CompactGap)
                        )
                    },
                    actions = {
                        GlassPillIconButton(
                            onClick = { loadAll(showSpinner = false) },
                            icon = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            size = AccountSpacing.HeaderButtonSize,
                            iconSize = AccountSpacing.HeaderIconSize,
                            tint = TextSecondary,
                            accentHighlight = accentColor,
                            modifier = Modifier.padding(end = AccountSpacing.CompactGap)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { paddingValues ->
            val profile = ui.profile
            val effScopes = ui.effectiveScopes.ifEmpty { profile?.scopes.orEmpty() }
            val isAdmin = profile?.role.equals("admin", ignoreCase = true) ||
                "*" in effScopes || "SYSTEM_ADMIN" in effScopes

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = AccountSpacing.ScreenHorizontal,
                        vertical = AccountSpacing.ScreenVertical
                    ),
                verticalArrangement = Arrangement.spacedBy(AccountSpacing.SectionGap)
            ) {
                if (ui.isLoading && profile == null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp)
                    }
                } else if (ui.error != null && profile == null) {
                    InsetGroupedGlassCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)
                        ) {
                            Text(ui.error.orEmpty(), color = AaxionDanger, fontFamily = ModernSans, fontSize = 13.sp)
                            AaxionButton(
                                text = "Retry",
                                icon = Icons.Default.Refresh,
                                onClick = { loadAll(showSpinner = true) },
                                variant = AaxionButtonVariant.TONAL,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor
                            )
                        }
                    }
                } else if (profile != null) {
                    val avatarFullUrl = resolveUserMediaUrl(resolvedUri, profile.avatarUrl, effectiveToken)
                    val artworkFullUrl = resolveUserMediaUrl(resolvedUri, profile.artworkUrl, effectiveToken)

                    // 1. Profile Hero Card
                    InsetGroupedGlassCard(cornerRadius = CornerRadiusCard) {
                        if (artworkFullUrl.isNotBlank()) {
                            AsyncImage(
                                model = artworkFullUrl,
                                contentDescription = "Cover artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(AccountSpacing.BannerHeight)
                            )
                        }
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(AccountSpacing.ItemGap)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AccountSpacing.ItemGap)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(AccountSpacing.AvatarHeroSize)
                                        .clickable {
                                            mediaTarget = MediaTarget(
                                                userId = profile.id,
                                                kind = "avatar",
                                                currentUrl = avatarFullUrl,
                                                label = "Avatar"
                                            )
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(Surface2)
                                            .border(1.5.dp, accentColor.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (avatarFullUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = avatarFullUrl,
                                                contentDescription = profile.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = (profile.displayName.ifBlank { profile.username }).take(1).uppercase(),
                                                color = TextPrimary,
                                                fontSize = 24.sp,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(accentColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = "Change avatar",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = profile.displayName.ifBlank { profile.username },
                                        color = TextPrimary,
                                        fontSize = 17.sp,
                                        fontFamily = ModernSans,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${profile.username}${if (profile.email.isNotBlank()) " · ${profile.email}" else ""}",
                                        color = TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontFamily = JetBrainsMono,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SettingsStatusPill(
                                            text = profile.role.uppercase(),
                                            color = if (isAdmin) AccentAmber else accentColor
                                        )
                                        SettingsStatusPill(
                                            text = profile.status.uppercase(),
                                            color = if (profile.isActive) AccentEmerald else AaxionDanger
                                        )
                                    }
                                }
                            }

                            if (profile.bio.isNotBlank()) {
                                Text(
                                    text = profile.bio,
                                    color = TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontFamily = ModernSans
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap),
                                verticalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)
                            ) {
                                AaxionButton(
                                    text = "Edit Profile",
                                    icon = Icons.Default.Edit,
                                    onClick = { showEditProfile = true },
                                    variant = AaxionButtonVariant.PRIMARY,
                                    size = AaxionButtonSize.SM,
                                    accentColor = accentColor
                                )
                                AaxionButton(
                                    text = "Avatar",
                                    icon = Icons.Default.CameraAlt,
                                    onClick = {
                                        mediaTarget = MediaTarget(
                                            userId = profile.id,
                                            kind = "avatar",
                                            currentUrl = avatarFullUrl,
                                            label = "Avatar"
                                        )
                                    },
                                    variant = AaxionButtonVariant.SECONDARY,
                                    size = AaxionButtonSize.SM,
                                    accentColor = accentColor
                                )
                                AaxionButton(
                                    text = "Cover Art",
                                    icon = Icons.Default.Image,
                                    onClick = {
                                        mediaTarget = MediaTarget(
                                            userId = profile.id,
                                            kind = "artwork",
                                            currentUrl = artworkFullUrl,
                                            label = "Cover Artwork"
                                        )
                                    },
                                    variant = AaxionButtonVariant.SECONDARY,
                                    size = AaxionButtonSize.SM,
                                    accentColor = accentColor
                                )
                            }
                        }
                    }

                    // 2. Notifications
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsSectionHeader(
                            if (ui.unreadCount > 0) "NOTIFICATIONS (${ui.unreadCount} UNREAD)" else "NOTIFICATIONS"
                        )
                        if (ui.unreadCount > 0) {
                            AaxionButton(
                                text = "Mark Read",
                                icon = Icons.Default.DoneAll,
                                onClick = {
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                Fetcher.getInstance().getService(resolvedUri).markAllNotificationsRead("Bearer $t")
                                            }
                                        }
                                        if (res.isSuccessful) {
                                            tokenManager.onIncomingNotification(0)
                                            loadAll(false)
                                        }
                                    }
                                },
                                variant = AaxionButtonVariant.SECONDARY,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor
                            )
                        }
                    }
                    InsetGroupedGlassCard {
                        if (ui.notifications.isEmpty()) {
                            Text(
                                "You're all caught up.",
                                color = TextTertiary,
                                fontSize = 12.sp,
                                fontFamily = ModernSans,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            ui.notifications.take(15).forEachIndexed { idx, n ->
                                if (idx > 0) InsetGlassDivider(startIndent = AccountSpacing.DividerIndent)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!n.isRead) {
                                                scope.launch {
                                                    withContext(Dispatchers.IO) {
                                                        tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                            Fetcher.getInstance().getService(resolvedUri).markNotificationRead(n.id, "Bearer $t")
                                                        }
                                                    }
                                                    loadAll(false)
                                                }
                                            }
                                        }
                                        .padding(
                                            horizontal = AccountSpacing.RowHorizontal,
                                            vertical = AccountSpacing.RowVertical
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SettingsIconBadge(
                                        icon = Icons.Default.Notifications,
                                        tint = if (!n.isRead) accentColor else TextTertiary
                                    )
                                    Spacer(modifier = Modifier.width(AccountSpacing.ItemGap))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = n.title,
                                            color = if (!n.isRead) TextPrimary else TextSecondary,
                                            fontSize = 12.5.sp,
                                            fontFamily = ModernSans,
                                            fontWeight = if (!n.isRead) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Text(
                                            text = "${n.message} · ${formatAccountTime(n.createdAtMs)}",
                                            color = TextTertiary,
                                            fontSize = 11.sp,
                                            fontFamily = ModernSans
                                        )
                                    }
                                    if (!n.isRead) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(accentColor)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Admin: Pending Approvals & Users Directory
                    if (isAdmin) {
                        val pendingReqs = ui.adminRequests.filter { it.status == "pending" }
                        if (pendingReqs.isNotEmpty()) {
                            SettingsSectionHeader("ADMIN · APPROVALS (${pendingReqs.size})")
                            InsetGroupedGlassCard {
                                pendingReqs.forEachIndexed { idx, r ->
                                    if (idx > 0) InsetGlassDivider(startIndent = 14.dp)
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)
                                    ) {
                                        Text(
                                            text = "${r.displayName.ifBlank { r.username }} (@${r.username})",
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontFamily = ModernSans,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Requested: ${r.requestedScopes.joinToString(", ")}${if (r.reason.isNotBlank()) " — ${r.reason}" else ""}",
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            fontFamily = JetBrainsMono
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)) {
                                            AaxionButton(
                                                text = "Approve",
                                                icon = Icons.Default.Check,
                                                onClick = { reviewingReq = r to true },
                                                variant = AaxionButtonVariant.PRIMARY,
                                                size = AaxionButtonSize.SM,
                                                accentColor = AccentEmerald
                                            )
                                            AaxionButton(
                                                text = "Reject",
                                                icon = Icons.Default.Close,
                                                onClick = { reviewingReq = r to false },
                                                variant = AaxionButtonVariant.DANGER,
                                                size = AaxionButtonSize.SM,
                                                accentColor = AaxionDanger
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsSectionHeader("USERS (${ui.adminUsers.size})")
                            AaxionButton(
                                text = "New User",
                                icon = Icons.Default.Add,
                                onClick = { showCreateUserDialog = true },
                                variant = AaxionButtonVariant.PRIMARY,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor
                            )
                        }
                        InsetGroupedGlassCard {
                            ui.adminUsers.forEachIndexed { idx, u ->
                                if (idx > 0) InsetGlassDivider(startIndent = AccountSpacing.DividerIndent)
                                val uAvatarUrl = resolveUserMediaUrl(resolvedUri, u.avatarUrl, effectiveToken)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingAdminUser = u }
                                        .padding(
                                            horizontal = AccountSpacing.RowHorizontal,
                                            vertical = AccountSpacing.RowVertical
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(AccountSpacing.AvatarListSize)
                                                .clip(CircleShape)
                                                .background(Surface2)
                                                .border(0.75.dp, GlassHairline, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (uAvatarUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = uAvatarUrl,
                                                    contentDescription = u.displayName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(Icons.Default.Person, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(AccountSpacing.ItemGap))
                                        Column {
                                            Text(
                                                text = u.displayName.ifBlank { u.username },
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                fontFamily = ModernSans,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val dirNote = when {
                                                u.role == "admin" -> "all dirs"
                                                u.rootPath.isNotBlank() || u.allowedPaths.isNotEmpty() -> {
                                                    val cnt = u.allowedPaths.size + if (u.rootPath.isNotBlank()) 1 else 0
                                                    "$cnt dir(s)"
                                                }
                                                u.role == "guest" -> "no dirs"
                                                else -> "default dirs"
                                            }
                                            Text(
                                                text = "@${u.username} · ${u.deviceCount} dev · ${u.activeSessions} sess · $dirNote · ${u.playCount} plays",
                                                color = TextTertiary,
                                                fontSize = 10.5.sp,
                                                fontFamily = JetBrainsMono,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SettingsStatusPill(
                                            text = if (u.isActive) u.role.uppercase() else u.status.uppercase(),
                                            color = when {
                                                !u.isActive -> AaxionDanger
                                                u.role == "admin" -> AccentAmber
                                                u.role == "guest" -> TextSecondary
                                                else -> accentColor
                                            }
                                        )
                                        if (u.id != profile.id) {
                                            AaxionIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Delete user",
                                                onClick = {
                                                    scope.launch {
                                                        val res = withContext(Dispatchers.IO) {
                                                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                                Fetcher.getInstance().getService(resolvedUri).deleteAdminUser(u.id, "Bearer $t")
                                                            }
                                                        }
                                                        if (res.isSuccessful) {
                                                            AaxionToast.success("Deleted @${u.username}")
                                                            loadAll(false)
                                                        } else AaxionToast.error(extractServerErrorMessage(res, "Delete failed"))
                                                    }
                                                },
                                                variant = AaxionButtonVariant.GHOST,
                                                size = 30.dp,
                                                iconSize = 15.dp,
                                                accentColor = AaxionDanger,
                                                tintOverride = AaxionDanger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Accessible Directories
                    ui.accessibleDirs?.let { dirInfo ->
                        SettingsSectionHeader(
                            when {
                                !dirInfo.canReadFiles -> "ACCESSIBLE DIRECTORIES (NO READ_FILES)"
                                dirInfo.restricted -> "ACCESSIBLE DIRECTORIES (RESTRICTED)"
                                else -> "ACCESSIBLE DIRECTORIES (DEFAULT ROOTS)"
                            }
                        )
                        InsetGroupedGlassCard {
                            when {
                                !dirInfo.canReadFiles -> {
                                    Text(
                                        "You don't have permission to browse directories.",
                                        color = TextTertiary,
                                        fontSize = 12.sp,
                                        fontFamily = ModernSans,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                                dirInfo.directories.isEmpty() -> {
                                    Text(
                                        "No accessible directories configured.",
                                        color = TextTertiary,
                                        fontSize = 12.sp,
                                        fontFamily = ModernSans,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                                else -> {
                                    dirInfo.directories.forEachIndexed { idx, d ->
                                        if (idx > 0) InsetGlassDivider(startIndent = 14.dp)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = d.name.ifBlank { d.path },
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontFamily = ModernSans,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = d.path,
                                                    color = TextTertiary,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = JetBrainsMono,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (!d.exists) SettingsStatusPill("MISSING", AaxionDanger)
                                                if (d.canRead) SettingsStatusPill("READ", accentColor)
                                                if (d.canWrite) SettingsStatusPill("WRITE", AccentEmerald)
                                                if (d.canReadHidden) SettingsStatusPill("HIDDEN", AccentAmber)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Permissions & Scopes
                    SettingsSectionHeader("PERMISSIONS & SCOPES")
                    InsetGroupedGlassCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(AccountSpacing.ItemGap)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                effScopes.forEach { s ->
                                    SettingsStatusPill(
                                        text = if (s == "*") "ALL (*)" else s,
                                        color = AccentEmerald
                                    )
                                }
                            }

                            if (!isAdmin) {
                                val requestable = ui.catalog.filter { !it.adminOnly && it.scope !in effScopes }
                                if (requestable.isNotEmpty()) {
                                    InsetGlassDivider(startIndent = 0.dp)
                                    Text(
                                        text = "Request Additional Scopes",
                                        color = TextPrimary,
                                        fontSize = 12.5.sp,
                                        fontFamily = ModernSans,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    requestable.forEach { sc ->
                                        val checked = sc.scope in selectedReqScopes
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                                .clickable {
                                                    selectedReqScopes = if (checked) selectedReqScopes - sc.scope else selectedReqScopes + sc.scope
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { on ->
                                                    selectedReqScopes = if (on) selectedReqScopes + sc.scope else selectedReqScopes - sc.scope
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = accentColor, uncheckedColor = TextTertiary)
                                            )
                                            Column {
                                                Text(sc.scope, color = TextPrimary, fontSize = 12.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold)
                                                Text(sc.description, color = TextTertiary, fontSize = 11.sp, fontFamily = ModernSans)
                                            }
                                        }
                                    }
                                    AccountTextField(
                                        value = reqReason,
                                        onValueChange = { reqReason = it },
                                        label = "Reason (optional)",
                                        accentColor = accentColor
                                    )
                                    AaxionButton(
                                        text = "Request Admin Approval",
                                        icon = Icons.Default.Shield,
                                        onClick = {
                                            if (selectedReqScopes.isEmpty()) {
                                                AaxionToast.warning("Select at least one scope")
                                                return@AaxionButton
                                            }
                                            scope.launch {
                                                isMutating = true
                                                try {
                                                    val res = withContext(Dispatchers.IO) {
                                                        tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                            Fetcher.getInstance().getService(resolvedUri)
                                                                .requestPermission(PermissionRequestBody(selectedReqScopes.toList(), reqReason.trim()), "Bearer $t")
                                                        }
                                                    }
                                                    if (res.isSuccessful) {
                                                        selectedReqScopes = emptySet()
                                                        reqReason = ""
                                                        AaxionToast.success("Permission request submitted")
                                                        loadAll(showSpinner = false)
                                                    } else AaxionToast.error(extractServerErrorMessage(res, "Request failed"))
                                                } finally {
                                                    isMutating = false
                                                }
                                            }
                                        },
                                        variant = AaxionButtonVariant.TONAL,
                                        size = AaxionButtonSize.SM,
                                        enabled = !isMutating,
                                        accentColor = accentColor
                                    )
                                }

                                if (ui.myRequests.isNotEmpty()) {
                                    InsetGlassDivider(startIndent = 0.dp)
                                    ui.myRequests.forEach { r ->
                                        val color = when (r.status) {
                                            "approved" -> AccentEmerald
                                            "rejected" -> AaxionDanger
                                            else -> AccentAmber
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(r.requestedScopes.joinToString(", "), color = TextPrimary, fontSize = 11.5.sp, fontFamily = JetBrainsMono)
                                                Text(
                                                    "${formatAccountTime(r.createdAtMs)}${if (r.reviewNote.isNotBlank()) " · ${r.reviewNote}" else ""}",
                                                    color = TextTertiary,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = ModernSans
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                SettingsStatusPill(r.status.uppercase(), color)
                                                if (r.status == "pending") {
                                                    AaxionIconButton(
                                                        icon = Icons.Default.Close,
                                                        contentDescription = "Cancel request",
                                                        onClick = {
                                                            scope.launch {
                                                                val res = withContext(Dispatchers.IO) {
                                                                    tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                                        Fetcher.getInstance().getService(resolvedUri).cancelPermissionRequest(r.id, "Bearer $t")
                                                                    }
                                                                }
                                                                if (res.isSuccessful) loadAll(false)
                                                            }
                                                        },
                                                        variant = AaxionButtonVariant.GHOST,
                                                        size = 28.dp,
                                                        iconSize = 15.dp,
                                                        accentColor = accentColor,
                                                        tintOverride = TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Registered Devices
                    SettingsSectionHeader("REGISTERED DEVICES (${ui.devices.size})")
                    InsetGroupedGlassCard {
                        if (ui.devices.isEmpty()) {
                            Text(
                                "No devices registered yet.",
                                color = TextTertiary,
                                fontSize = 12.sp,
                                fontFamily = ModernSans,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            ui.devices.forEachIndexed { idx, d ->
                                if (idx > 0) InsetGlassDivider(startIndent = AccountSpacing.DividerIndent)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = AccountSpacing.RowHorizontal,
                                            vertical = AccountSpacing.RowVertical
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        SettingsIconBadge(
                                            icon = Icons.Default.Devices,
                                            tint = if (d.isRevoked) AaxionDanger else accentColor
                                        )
                                        Spacer(modifier = Modifier.width(AccountSpacing.ItemGap))
                                        Column {
                                            Text(
                                                text = d.deviceName.ifBlank { d.deviceId },
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                fontFamily = ModernSans,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${d.platform.ifBlank { "client" }} · ${d.lastIp.ifBlank { "—" }} · ${formatAccountTime(d.lastSeenMs)}",
                                                color = TextTertiary,
                                                fontSize = 10.5.sp,
                                                fontFamily = JetBrainsMono,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SettingsStatusPill(
                                            text = if (d.isRevoked) "REVOKED" else "${d.activeSessions} SESS",
                                            color = if (d.isRevoked) AaxionDanger else AccentEmerald
                                        )
                                        if (!d.isRevoked) {
                                            AaxionIconButton(
                                                icon = Icons.Default.Edit,
                                                contentDescription = "Rename device",
                                                onClick = { renameDeviceTarget = d },
                                                variant = AaxionButtonVariant.GHOST,
                                                size = 30.dp,
                                                iconSize = 15.dp,
                                                accentColor = accentColor,
                                                tintOverride = TextSecondary
                                            )
                                            AaxionIconButton(
                                                icon = Icons.Default.Delete,
                                                contentDescription = "Revoke device",
                                                onClick = {
                                                    scope.launch {
                                                        val res = withContext(Dispatchers.IO) {
                                                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                                Fetcher.getInstance().getService(resolvedUri).revokeDevice(d.deviceId, "Bearer $t")
                                                            }
                                                        }
                                                        if (res.isSuccessful) {
                                                            AaxionToast.success("Device revoked")
                                                            loadAll(false)
                                                        } else AaxionToast.error(extractServerErrorMessage(res, "Revoke failed"))
                                                    }
                                                },
                                                variant = AaxionButtonVariant.GHOST,
                                                size = 30.dp,
                                                iconSize = 15.dp,
                                                accentColor = AaxionDanger,
                                                tintOverride = AaxionDanger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 7. Active Sessions (collapsible, moved to last)
                    val activeSessCount = ui.sessions.count { it.isActive }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .clickable { sessionsExpanded = !sessionsExpanded }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsSectionHeader("ACTIVE SESSIONS ($activeSessCount/${ui.sessions.size})")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (sessionsExpanded && ui.sessions.any { it.isActive && !it.isCurrent }) {
                                AaxionButton(
                                    text = "Sign Out Others",
                                    onClick = {
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                    Fetcher.getInstance().getService(resolvedUri).revokeOtherSessions("Bearer $t")
                                                }
                                            }
                                            if (res.isSuccessful) {
                                                AaxionToast.success("Signed out other devices")
                                                loadAll(false)
                                            } else AaxionToast.error(extractServerErrorMessage(res, "Failed to sign out others"))
                                        }
                                    },
                                    variant = AaxionButtonVariant.SECONDARY,
                                    size = AaxionButtonSize.SM,
                                    accentColor = accentColor
                                )
                            }
                            Icon(
                                imageVector = if (sessionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (sessionsExpanded) "Collapse sessions" else "Expand sessions",
                                tint = TextSecondary
                            )
                        }
                    }
                    AnimatedVisibility(visible = sessionsExpanded) {
                        InsetGroupedGlassCard {
                            if (ui.sessions.isEmpty()) {
                                Text(
                                    "No sessions found.",
                                    color = TextTertiary,
                                    fontSize = 12.sp,
                                    fontFamily = ModernSans,
                                    modifier = Modifier.padding(14.dp)
                                )
                            } else {
                                ui.sessions.forEachIndexed { idx, s ->
                                    if (idx > 0) InsetGlassDivider(startIndent = AccountSpacing.DividerIndent)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = AccountSpacing.RowHorizontal,
                                                vertical = AccountSpacing.RowVertical
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            SettingsIconBadge(
                                                icon = Icons.Default.Security,
                                                tint = if (s.isActive) AccentEmerald else AaxionDanger
                                            )
                                            Spacer(modifier = Modifier.width(AccountSpacing.ItemGap))
                                            Column {
                                                Text(
                                                    text = "${s.deviceName.ifBlank { s.clientType.ifBlank { "Session" } }}${if (s.isCurrent) " (Current)" else ""}",
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontFamily = ModernSans,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${s.ipAddress.ifBlank { "—" }} · ${s.platform.ifBlank { "client" }} · ${formatAccountTime(s.lastSeenMs)}",
                                                    color = TextTertiary,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = JetBrainsMono,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            SettingsStatusPill(
                                                text = if (s.isActive) "ACTIVE" else s.revokedReason.ifBlank { "REVOKED" }.uppercase(),
                                                color = if (s.isActive) AccentEmerald else AaxionDanger
                                            )
                                            if (s.isActive && !s.isCurrent) {
                                                AaxionIconButton(
                                                    icon = Icons.Default.Close,
                                                    contentDescription = "Revoke session",
                                                    onClick = {
                                                        scope.launch {
                                                            val res = withContext(Dispatchers.IO) {
                                                                tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                                                    Fetcher.getInstance().getService(resolvedUri).revokeSession(s.id, "Bearer $t")
                                                                }
                                                            }
                                                            if (res.isSuccessful) {
                                                                AaxionToast.success("Session revoked")
                                                                loadAll(false)
                                                            }
                                                        }
                                                    },
                                                    variant = AaxionButtonVariant.GHOST,
                                                    size = 30.dp,
                                                    iconSize = 15.dp,
                                                    accentColor = AaxionDanger,
                                                    tintOverride = AaxionDanger
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AccountSpacing.BottomSpacer))
            }
        }
    }

    if (wrapWithBackground) {
        AmoledGlassBackground(accentColor = accentColor) { content() }
    } else {
        content()
    }

    if (showEditProfile && ui.profile != null) {
        EditProfileDialog(
            profile = ui.profile!!,
            accentColor = accentColor,
            isSaving = isMutating,
            onDismiss = { showEditProfile = false },
            onSave = { req ->
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri).updateMe(req, "Bearer $t")
                            }
                        }
                        val updated = res.body()?.user
                        if (res.isSuccessful && updated != null) {
                            tokenManager.applyUserProfile(updated, res.body()?.effectiveScopes.orEmpty())
                            AaxionToast.success("Profile updated")
                            showEditProfile = false
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Update failed"))
                    } finally {
                        isMutating = false
                    }
                }
            }
        )
    }

    mediaTarget?.let { target ->
        UserImageEditDialog(
            title = "Update ${target.label}",
            subtitle = if (target.kind == "avatar") "Auto-cropped 1:1 profile picture." else "Banner artwork shown on your profile.",
            currentImageUrl = target.currentUrl,
            isCircular = target.kind == "avatar",
            accentColor = accentColor,
            isBusy = isMutating,
            onDismiss = { mediaTarget = null },
            onUploadUri = { uri -> uploadUserImageFromUri(target, uri) },
            onSaveUrl = { url ->
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri)
                                    .uploadUserMediaUrl(target.userId, target.kind, mapOf("imageUrl" to url), "Bearer $t")
                            }
                        }
                        if (res.isSuccessful) {
                            val nextUrl = res.body()?.url.orEmpty()
                            if (target.userId == ui.profile?.id && nextUrl.isNotBlank()) {
                                tokenManager.applyAvatarUrl(target.kind, nextUrl)
                            }
                            AaxionToast.success("${target.label} updated")
                            mediaTarget = null
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Save failed"))
                    } finally {
                        isMutating = false
                    }
                }
            },
            onDelete = {
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri).deleteUserMedia(target.userId, target.kind, "Bearer $t")
                            }
                        }
                        if (res.isSuccessful) {
                            if (target.userId == ui.profile?.id) tokenManager.applyAvatarUrl(target.kind, "")
                            AaxionToast.success("${target.label} removed")
                            mediaTarget = null
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Delete failed"))
                    } finally {
                        isMutating = false
                    }
                }
            }
        )
    }

    renameDeviceTarget?.let { dev ->
        RenameDeviceDialog(
            initialName = dev.deviceName.ifBlank { dev.deviceId },
            accentColor = accentColor,
            isSaving = isMutating,
            onDismiss = { renameDeviceTarget = null },
            onSave = { newName ->
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri)
                                    .renameDevice(dev.deviceId, RenameDeviceRequest(newName), "Bearer $t")
                            }
                        }
                        if (res.isSuccessful) {
                            AaxionToast.success("Device renamed")
                            renameDeviceTarget = null
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Rename failed"))
                    } finally {
                        isMutating = false
                    }
                }
            }
        )
    }

    if (showCreateUserDialog || editingAdminUser != null) {
        AdminUserFormDialog(
            editingUser = editingAdminUser,
            catalog = ui.catalog,
            accentColor = accentColor,
            isSaving = isMutating,
            onDismiss = {
                showCreateUserDialog = false
                editingAdminUser = null
            },
            onEditAvatar = { targetUser ->
                editingAdminUser = null
                mediaTarget = MediaTarget(
                    userId = targetUser.id,
                    kind = "avatar",
                    currentUrl = resolveUserMediaUrl(resolvedUri, targetUser.avatarUrl, effectiveToken),
                    label = "@${targetUser.username} Avatar"
                )
            },
            onCreate = { req ->
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri).createAdminUser(req, "Bearer $t")
                            }
                        }
                        if (res.isSuccessful) {
                            AaxionToast.success("Created @${req.username}")
                            showCreateUserDialog = false
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Create failed"))
                    } finally {
                        isMutating = false
                    }
                }
            },
            onUpdate = { userId, req ->
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri).updateAdminUser(userId, req, "Bearer $t")
                            }
                        }
                        if (res.isSuccessful) {
                            AaxionToast.success("User updated")
                            editingAdminUser = null
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Update failed"))
                    } finally {
                        isMutating = false
                    }
                }
            }
        )
    }

    reviewingReq?.let { (req, approve) ->
        AdminReviewRequestDialog(
            req = req,
            approve = approve,
            accentColor = accentColor,
            isSaving = isMutating,
            onDismiss = { reviewingReq = null },
            onConfirm = { approvedScopes, note ->
                scope.launch {
                    isMutating = true
                    try {
                        val res = withContext(Dispatchers.IO) {
                            tokenManager.withAuthRetry(resolvedUri, effectiveToken) { t ->
                                Fetcher.getInstance().getService(resolvedUri).reviewAdminPermissionRequest(
                                    id = req.id,
                                    decision = if (approve) "approve" else "reject",
                                    body = AdminReviewRequestBody(approvedScopes, note),
                                    token = "Bearer $t"
                                )
                            }
                        }
                        if (res.isSuccessful) {
                            AaxionToast.success(if (approve) "Request approved" else "Request rejected")
                            reviewingReq = null
                            loadAll(false)
                        } else AaxionToast.error(extractServerErrorMessage(res, "Action failed"))
                    } finally {
                        isMutating = false
                    }
                }
            }
        )
    }
}
