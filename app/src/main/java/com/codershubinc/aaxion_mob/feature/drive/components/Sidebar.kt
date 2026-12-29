package com.codershubinc.aaxion_mob.feature.drive.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.feature.account.resolveUserMediaUrl
import com.codershubinc.aaxion_mob.ui.theme.*
import com.codershubinc.aaxion_mob.feature.storage.SidebarStorageDevices
import androidx.core.net.toUri

import com.codershubinc.aaxion_mob.ui.designsystem.AaxionDynamicBrandWordmark
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.resolveAaxionPageBranding

/**
 * Navigation item used inside the sidebar with squircle icon and specular border
 */
@Composable
fun TabletSidebarItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = LocalAccentColor.current,
    showBadgeDot: Boolean = false,
    avatarUrl: String? = null
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    val iconContainerShape = RoundedCornerShape(CornerRadiusSmall)
    var avatarLoadFailed by remember(avatarUrl) { mutableStateOf(false) }
    val showAvatar = !avatarUrl.isNullOrBlank() && !avatarLoadFailed

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) selectedColor.copy(alpha = 0.15f) else Color.Transparent)
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = 0.75.dp,
                        brush = GlassBrushes.specularBorder(selectedColor.copy(alpha = 0.45f)),
                        shape = shape
                    )
                } else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = selectedColor)
            ) { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        val leadingShape = if (showAvatar) CircleShape else iconContainerShape
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(leadingShape)
                .background(if (isSelected) selectedColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f))
                .border(
                    width = if (showAvatar && isSelected) 1.dp else 0.5.dp,
                    color = if (isSelected) selectedColor.copy(alpha = if (showAvatar) 0.70f else 0.40f) else Color.White.copy(alpha = 0.08f),
                    shape = leadingShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (showAvatar) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    onError = { avatarLoadFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isSelected) selectedColor else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            color = if (isSelected) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(AccentEmerald)
            )
        }
    }
}

/**
 * Core content of the sidebar (header, navigation links, storage devices, settings)
 */
@Composable
fun SidebarContent(
    serverUri: String,
    activeServerUri: String,
    effectiveToken: String,
    prioritizedServerUris: List<String> = emptyList(),
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    showCloseButton: Boolean = true,
    onCloseSidebar: () -> Unit = {},
    onNavigateToConnectionManager: () -> Unit = {},
    onSelectStorageDevice: (path: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accentColor = LocalAccentColor.current
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(context) {
        com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore.ensureInitialized(context)
        com.codershubinc.aaxion_mob.core.update.AppUpdateManager.ensureInitialized(context)
    }
    val watchLibraryConfig by com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore.configState.collectAsState()
    val latestUpdateResult by com.codershubinc.aaxion_mob.core.update.AppUpdateManager.latestResult.collectAsState()
    val skippedUpdateTag by com.codershubinc.aaxion_mob.core.update.AppUpdateManager.skippedReleaseTag.collectAsState()
    val hasPendingUpdate = (latestUpdateResult as? com.codershubinc.aaxion_mob.core.update.UpdateCheckResult.UpdateAvailable)
        ?.let { it.release.tagName != skippedUpdateTag } == true
    val authState = com.codershubinc.aaxion_mob.core.data.LocalAuthState.current
    val sidebarShape = RoundedCornerShape(topEnd = CornerRadiusSheetLarge, bottomEnd = CornerRadiusSheetLarge)

    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .width(232.dp)
            .fillMaxHeight()
            .clip(sidebarShape)
            .background(GlassBrushes.glassSurface())
            .border(
                width = 0.5.dp,
                color = GlassHairline,
                shape = sidebarShape
            )
            .padding(12.dp)
    ) {
        // Top Block (Fixed): Logo header + navigation links
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val pageBranding = remember(currentTab, accentColor) {
                    resolveAaxionPageBranding(currentTab = currentTab, accentColor = accentColor)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                        .clickable { onNavigateToConnectionManager() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Crossfade(
                        targetState = pageBranding.iconRes,
                        label = "sidebar_brand_icon"
                    ) { iconRes ->
                        Image(
                            painter = painterResource(id = iconRes),
                            contentDescription = "Aaxion logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(CornerRadiusChip))
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        AaxionDynamicBrandWordmark(
                            suffix = pageBranding.suffix,
                            suffixColor = pageBranding.suffixColor,
                            primaryFontSize = 14.sp,
                            suffixFontSize = 13.5.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val displayHost = remember(serverUri) {
                                try {
                                    val u = serverUri.toUri()
                                    u.host ?: serverUri
                                } catch (e: Exception) {
                                    serverUri
                                }
                            }
                            Text(
                                text = displayHost.ifBlank { "No Server" },
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (prioritizedServerUris.contains(activeServerUri)) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Pinned IP",
                                    tint = accentColor,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                }

                if (showCloseButton) {
                    GlassPillIconButton(
                        onClick = onCloseSidebar,
                        icon = Icons.AutoMirrored.Filled.MenuOpen,
                        contentDescription = "Hide Sidebar",
                        size = 36.dp,
                        iconSize = 18.dp,
                        tint = TextSecondary,
                        accentHighlight = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Navigation Items (Home, Drive, Music, Storage & Hub)
            TabletSidebarItem(
                icon = Icons.Default.Home,
                label = "Home",
                isSelected = currentTab == 0,
                onClick = { onTabSelected(0) },
                selectedColor = accentColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            TabletSidebarItem(
                icon = Icons.Default.Folder,
                label = "My Drive",
                isSelected = currentTab == 1,
                onClick = { onTabSelected(1) },
                selectedColor = accentColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            TabletSidebarItem(
                icon = Icons.Default.Headphones,
                label = "Music",
                isSelected = currentTab == 2,
                onClick = { onTabSelected(2) },
                selectedColor = StreamerGreen
            )
            Spacer(modifier = Modifier.height(4.dp))
            TabletSidebarItem(
                icon = Icons.Default.Storage,
                label = "Storage & Hub",
                isSelected = currentTab == 3,
                onClick = { onTabSelected(3) },
                selectedColor = accentColor
            )
            if (watchLibraryConfig.isConfigured) {
                Spacer(modifier = Modifier.height(4.dp))
                TabletSidebarItem(
                    icon = Icons.Default.MovieFilter,
                    label = "Watch Library",
                    isSelected = currentTab == 5,
                    onClick = { onTabSelected(5) },
                    selectedColor = AccentAmber
                )
            }
        }

        // Middle Block (Scrollable): Storage header & devices list
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SidebarStorageDevices(
                serverUri = activeServerUri,
                token = effectiveToken,
                onSelectStorageDevice = onSelectStorageDevice,
                onStorageTitleClick = { onTabSelected(3) }
            )
        }

        // Upload Status Tile (Auto-resizes & expands on tap)
        SidebarUploadTile(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        )

        // Bottom Block (Fixed): Divider + Settings
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            HorizontalDivider(color = GlassHairline, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(10.dp))
            TabletSidebarItem(
                icon = Icons.Default.Person,
                label = authState.displayName.ifBlank { authState.username.ifBlank { "Account" } },
                isSelected = currentTab == 7,
                onClick = { onTabSelected(7) },
                selectedColor = accentColor,
                showBadgeDot = authState.unreadNotifications > 0,
                avatarUrl = resolveUserMediaUrl(activeServerUri, authState.avatarUrl, effectiveToken).takeIf { it.isNotBlank() }
            )
            Spacer(modifier = Modifier.height(4.dp))
            TabletSidebarItem(
                icon = Icons.Default.Settings,
                label = "Settings",
                isSelected = currentTab == 4,
                onClick = { onTabSelected(4) },
                selectedColor = accentColor,
                showBadgeDot = hasPendingUpdate
            )
        }
    }
}

/**
 * Responsive Sidebar component that renders the slide-in drawer and optional dimmed backdrop
 */
@Composable
fun BoxScope.Sidebar(
    isVisible: Boolean,
    isDesktop: Boolean,
    serverUri: String,
    activeServerUri: String,
    effectiveToken: String,
    prioritizedServerUris: List<String> = emptyList(),
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    onCloseSidebar: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onSelectStorageDevice: (path: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Dimmed overlay for mobile/tablet to tap and close the sidebar
    if (!isDesktop) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(120, easing = FastOutLinearInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onCloseSidebar() }
            )
        }
    }

    // Collapsible Sidebar with rounded corners (Overlaid with smooth slide, 0 frame drops)
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInHorizontally(
            initialOffsetX = { -it },
            animationSpec = tween(durationMillis = 200)
        ) + fadeIn(animationSpec = tween(150)),
        exit = slideOutHorizontally(
            targetOffsetX = { -it },
            animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
        ) + fadeOut(animationSpec = tween(120)),
        modifier = modifier.align(Alignment.CenterStart)
    ) {
        SidebarContent(
            serverUri = serverUri,
            activeServerUri = activeServerUri,
            effectiveToken = effectiveToken,
            prioritizedServerUris = prioritizedServerUris,
            currentTab = currentTab,
            onTabSelected = { tab ->
                if (!isDesktop) onCloseSidebar()
                onTabSelected(tab)
            },
            showCloseButton = true,
            onCloseSidebar = onCloseSidebar,
            onNavigateToConnectionManager = {
                if (!isDesktop) onCloseSidebar()
                onNavigateToConnectionManager()
            },
            onSelectStorageDevice = { path ->
                if (!isDesktop) onCloseSidebar()
                onSelectStorageDevice(path)
            }
        )
    }
}

@Composable
fun Sidebar(
    isVisible: Boolean,
    isDesktop: Boolean,
    serverUri: String,
    activeServerUri: String,
    effectiveToken: String,
    prioritizedServerUris: List<String> = emptyList(),
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    onCloseSidebar: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onSelectStorageDevice: (path: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Sidebar(
            isVisible = isVisible,
            isDesktop = isDesktop,
            serverUri = serverUri,
            activeServerUri = activeServerUri,
            effectiveToken = effectiveToken,
            prioritizedServerUris = prioritizedServerUris,
            currentTab = currentTab,
            onTabSelected = onTabSelected,
            onCloseSidebar = onCloseSidebar,
            onNavigateToConnectionManager = onNavigateToConnectionManager,
            onSelectStorageDevice = onSelectStorageDevice,
            modifier = modifier
        )
    }
}

@Composable
fun BoxScope.AppSidebar(
    isVisible: Boolean,
    isDesktop: Boolean,
    serverUri: String,
    activeServerUri: String,
    effectiveToken: String,
    prioritizedServerUris: List<String> = emptyList(),
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    onCloseSidebar: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onSelectStorageDevice: (path: String) -> Unit,
    modifier: Modifier = Modifier
) = Sidebar(
    isVisible = isVisible,
    isDesktop = isDesktop,
    serverUri = serverUri,
    activeServerUri = activeServerUri,
    effectiveToken = effectiveToken,
    prioritizedServerUris = prioritizedServerUris,
    currentTab = currentTab,
    onTabSelected = onTabSelected,
    onCloseSidebar = onCloseSidebar,
    onNavigateToConnectionManager = onNavigateToConnectionManager,
    onSelectStorageDevice = onSelectStorageDevice,
    modifier = modifier
)

@Composable
fun AppSidebar(
    isVisible: Boolean,
    isDesktop: Boolean,
    serverUri: String,
    activeServerUri: String,
    effectiveToken: String,
    prioritizedServerUris: List<String> = emptyList(),
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    onCloseSidebar: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onSelectStorageDevice: (path: String) -> Unit,
    modifier: Modifier = Modifier
) = Sidebar(
    isVisible = isVisible,
    isDesktop = isDesktop,
    serverUri = serverUri,
    activeServerUri = activeServerUri,
    effectiveToken = effectiveToken,
    prioritizedServerUris = prioritizedServerUris,
    currentTab = currentTab,
    onTabSelected = onTabSelected,
    onCloseSidebar = onCloseSidebar,
    onNavigateToConnectionManager = onNavigateToConnectionManager,
    onSelectStorageDevice = onSelectStorageDevice,
    modifier = modifier
)
