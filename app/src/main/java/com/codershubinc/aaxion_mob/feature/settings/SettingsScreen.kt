package com.codershubinc.aaxion_mob.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.model.IconPackTheme
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    serverUri: String,
    token: String,
    onBackClick: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onOpenAbout: () -> Unit = {},
    wrapWithBackground: Boolean = false
) {
    val accentColor = LocalAccentColor.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val tokenManager = remember { TokenManager.getInstance(context) }
    val dataStoreManager = remember { DataStoreManager(context) }
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val liveServerState by serverHandler.state.collectAsState()
    val resolvedServerUri = liveServerState.activeServerUri.ifBlank {
        ServerHandler.resolveForRequest(serverUri)
    }

    val savedAccentId by dataStoreManager.accentTheme.collectAsState(initial = null)
    val savedIconPackId by dataStoreManager.iconPackTheme.collectAsState(initial = null)
    val hideStatusBar by dataStoreManager.hideStatusBar.collectAsState(initial = false)
    val hideNavBar by dataStoreManager.hideNavigationBar.collectAsState(initial = false)

    val currentAccent = remember(savedAccentId) {
        AccentTheme.fromId(savedAccentId)
    }
    val currentIconPack = remember(savedIconPackId) {
        IconPackTheme.fromId(savedIconPackId)
    }

    val isRefreshingToken by tokenManager.isRefreshing.collectAsState()
    val lastRefreshTs by tokenManager.lastRefreshTimestamp.collectAsState()
    val activeMasterToken by tokenManager.masterTokenState.collectAsState()
    val activeAccessToken by tokenManager.accessTokenState.collectAsState()

    var showMasterToken by remember { mutableStateOf(false) }
    var showAccessToken by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    val omdbDb = remember { OmdbMetadataCacheDb.getInstance(context) }
    val cachedOmdbItems by omdbDb.cachedItems.collectAsState()
    val mediaDirManager = remember { MediaDirectoryManager.getInstance(context) }
    val designatedDirs by mediaDirManager.directoryTypes.collectAsState()
    val musicOfflineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val offlineMusicRecords by musicOfflineCacheManager.offlineRecords.collectAsState()
    val musicCacheBytes by musicOfflineCacheManager.cacheStorageBytes.collectAsState()
    var currentOmdbKey by remember { mutableStateOf(OmdbClient.getApiKey(context)) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    var watchLibraryUrl by remember { mutableStateOf(WatchLibraryManager.getBaseUrl(context)) }
    var watchLibraryApiKey by remember { mutableStateOf(WatchLibraryManager.getApiKey(context)) }
    var autoScrobbleEnabled by remember { mutableStateOf(WatchLibraryManager.isAutoScrobbleEnabled(context)) }
    var showWatchLibraryConfigDialog by remember { mutableStateOf(false) }

    val initialCacheSize = remember {
        val diskSize = Coil.imageLoader(context).diskCache?.size
        if (diskSize != null) IntentUtils.formatFileSize(diskSize) else null
    }
    var cacheSizeString by remember { mutableStateOf(initialCacheSize ?: "Calculating...") }
    LaunchedEffect(Unit) {
        if (initialCacheSize == null) {
            withContext(Dispatchers.IO) {
                val cacheDir = context.cacheDir.resolve("image_cache")
                val sizeBytes = if (cacheDir.exists()) {
                    cacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
                } else 0L
                cacheSizeString = IntentUtils.formatFileSize(sizeBytes)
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
                            text = "Settings",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Surface2)
                                .border(0.5.dp, HairlineBorder, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. SECTION: SERVER & CONNECTION
                SettingsSectionHeader("SERVER & CONNECTION")
                InsetGroupedGlassCard {
                    // Target Server Host
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToConnectionManager() }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentPrimary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Dns,
                                    contentDescription = null,
                                    tint = AccentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Target Server Host",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = resolvedServerUri.ifBlank { "No Server Connected" },
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Switch Server",
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Connection State
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(AccentEmerald.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AccentEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connection State",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AccentEmerald)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Connected & Active",
                                    color = AccentEmerald,
                                    fontSize = 11.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // 2. SECTION: SECURITY & TOKEN ENGINE
                SettingsSectionHeader("SECURITY & TOKEN ENGINE")
                InsetGroupedGlassCard {
                    // Master Token
                    val effectiveMasterToken = activeMasterToken ?: ""
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentAmber.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Master Token",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (effectiveMasterToken.isNotBlank()) {
                                        if (showMasterToken) effectiveMasterToken
                                        else "••••••••••••${effectiveMasterToken.takeLast(6)}"
                                    } else "Not available",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (effectiveMasterToken.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showMasterToken = !showMasterToken },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showMasterToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle Visibility",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(effectiveMasterToken))
                                        AaxionToast.show(context, "Master token copied to clipboard")
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Token",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Bearer Access Token
                    val effectiveBearerToken = if (activeAccessToken.isNullOrBlank()) token else activeAccessToken!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentPrimary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = AccentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Bearer Access Token",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (effectiveBearerToken.isNotBlank()) {
                                        if (showAccessToken) effectiveBearerToken
                                        else "••••••••••••${effectiveBearerToken.takeLast(6)}"
                                    } else "Active session",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (effectiveBearerToken.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showAccessToken = !showAccessToken },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showAccessToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle Visibility",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(effectiveBearerToken))
                                        AaxionToast.show(context, "Bearer access token copied")
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Token",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Last Refresh & Refresh Now
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Last Token Refresh",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (lastRefreshTs > 0) dateFormat.format(Date(lastRefreshTs)) else "Upon sign-in",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                        }

                        GlassButton(
                            text = "Refresh Now",
                            onClick = {
                                scope.launch {
                                    val success = tokenManager.refreshAccessToken(resolvedServerUri)
                                    val msg = if (success) "Access token refreshed (valid 4 hours)" else "Token refresh failed"
                                    AaxionToast.show(context, msg)
                                }
                            },
                            isLoading = isRefreshingToken,
                            enabled = !isRefreshingToken,
                            cornerRadius = CornerRadiusChip,
                            accentColor = AccentPrimary
                        )
                    }
                }

                // 3. SECTION: APPEARANCE & DISPLAY
                SettingsSectionHeader("APPEARANCE & DISPLAY")
                InsetGroupedGlassCard {
                    // Theme Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(Surface2),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DarkMode,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Theme Canvas",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "AMOLED True Black (#000000)",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(AccentEmerald.copy(alpha = 0.16f))
                                .border(0.5.dp, AccentEmerald.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusTiny))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                color = AccentEmerald,
                                fontSize = 8.5.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Accent Color Row
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Accent Color",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Interactive highlights, status indicators, and micro-badges",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(AccentTheme.values().size) { idx ->
                                val themeItem = AccentTheme.values()[idx]
                                val isSelected = currentAccent == themeItem
                                val color = Color(themeItem.colorHex)

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CornerRadiusPill))
                                        .clickable {
                                            scope.launch {
                                                dataStoreManager.setAccentTheme(themeItem.id)
                                                AaxionToast.show(context, "Accent set to ${themeItem.title}")
                                            }
                                        }
                                        .padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 0.5.dp,
                                                color = if (isSelected) Color.White else HairlineBorder,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = themeItem.title.substringBefore(" "),
                                        color = if (isSelected) Color.White else TextTertiary,
                                        fontSize = 10.sp,
                                        fontFamily = ModernSans,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    InsetGlassDivider(startIndent = 16.dp)

                    // Hide Status Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hide Status Bar",
                                color = TextPrimary,
                                fontSize = 13.5.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Maximize screen real estate by collapsing top system bar",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = ModernSans
                            )
                        }
                        Switch(
                            checked = hideStatusBar,
                            onCheckedChange = {
                                scope.launch { dataStoreManager.setHideStatusBar(it) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(currentAccent.colorHex),
                                checkedTrackColor = Color(currentAccent.colorHex).copy(alpha = 0.45f),
                                uncheckedThumbColor = TextTertiary,
                                uncheckedTrackColor = Surface2
                            )
                        )
                    }

                    InsetGlassDivider(startIndent = 16.dp)

                    // Hide Navigation Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hide Navigation Bar",
                                color = TextPrimary,
                                fontSize = 13.5.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Enable immersive full-bleed edge-to-edge gestures",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = ModernSans
                            )
                        }
                        Switch(
                            checked = hideNavBar,
                            onCheckedChange = {
                                scope.launch { dataStoreManager.setHideNavigationBar(it) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(currentAccent.colorHex),
                                checkedTrackColor = Color(currentAccent.colorHex).copy(alpha = 0.45f),
                                uncheckedThumbColor = TextTertiary,
                                uncheckedTrackColor = Surface2
                            )
                        )
                    }
                }

                // 4. SECTION: STORAGE, CACHE & METADATA
                SettingsSectionHeader("STORAGE, CACHE & METADATA")
                InsetGroupedGlassCard {
                    // Thumbnail & Image Cache
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentAmber.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storage,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Thumbnail & Image Cache",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$cacheSizeString used",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }

                        GlassButton(
                            text = "Clear",
                            onClick = {
                                val imageLoader = Coil.imageLoader(context)
                                imageLoader.memoryCache?.clear()
                                imageLoader.diskCache?.clear()
                                scope.launch(Dispatchers.IO) {
                                    val cacheDir = context.cacheDir.resolve("image_cache")
                                    if (cacheDir.exists()) {
                                        cacheDir.deleteRecursively()
                                    }
                                    withContext(Dispatchers.Main) {
                                        cacheSizeString = "0 B"
                                        AaxionToast.show(context, "Image cache cleared")
                                    }
                                }
                            },
                            cornerRadius = CornerRadiusChip,
                            accentColor = AccentAmber
                        )
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // OMDB Posters & Info Cache
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentViolet.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Movie,
                                    contentDescription = null,
                                    tint = AccentViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "OMDB Posters & Info Cache",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${cachedOmdbItems.size} titles cached in SQLite",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }

                        if (cachedOmdbItems.isNotEmpty()) {
                            GlassButton(
                                text = "Clear",
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        omdbDb.clear()
                                        withContext(Dispatchers.Main) {
                                            AaxionToast.show(context, "OMDB cache cleared")
                                        }
                                    }
                                },
                                cornerRadius = CornerRadiusChip,
                                accentColor = AccentViolet
                            )
                        }
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Offline Music Track Cache (/music)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentEmerald.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LibraryMusic,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Music Track Cache",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val trackCount = offlineMusicRecords.size
                                val trackLabel = if (trackCount == 1) "1 track" else "$trackCount tracks"
                                Text(
                                    text = "${IntentUtils.formatFileSize(musicCacheBytes)} used • $trackLabel",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }

                        if (offlineMusicRecords.isNotEmpty() || musicCacheBytes > 0L) {
                            GlassButton(
                                text = "Clear",
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        musicOfflineCacheManager.clearAll()
                                        withContext(Dispatchers.Main) {
                                            AaxionToast.show(context, "Music track cache cleared")
                                        }
                                    }
                                },
                                cornerRadius = CornerRadiusChip,
                                accentColor = AccentEmerald
                            )
                        }
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Designated Media Directories
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(AccentViolet.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderSpecial,
                                contentDescription = null,
                                tint = AccentViolet,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Designated Media Directories",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (designatedDirs.isEmpty()) "No directories designated" else "${designatedDirs.size} active designations",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = ModernSans
                            )
                        }
                    }
                }

                // 5. SECTION: API KEYS & INTEGRATIONS
                SettingsSectionHeader("API KEYS & INTEGRATIONS")
                InsetGroupedGlassCard {
                    // Watch Library Server URL
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWatchLibraryConfigDialog = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentPrimary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Dns,
                                    contentDescription = null,
                                    tint = AccentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Watch Library URL",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = watchLibraryUrl,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Watch Library URL",
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Watch Library API Key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWatchLibraryConfigDialog = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentPrimary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = AccentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Watch Library API Key",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (watchLibraryApiKey.isBlank()) {
                                        "Not Configured (Tap to set)"
                                    } else {
                                        "Configured (••••${watchLibraryApiKey.takeLast(4)})"
                                    },
                                    color = if (watchLibraryApiKey.isBlank()) AccentAmber else TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Watch Library API Key",
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // Auto-Scrobble at 50% Progress
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(accentColor.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.padding(end = 8.dp)) {
                                Text(
                                    text = "Auto-Scrobble at 50% Progress",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Automatically scrobble movie or episode once 50% played",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = ModernSans,
                                    lineHeight = 14.sp
                                )
                            }
                        }

                        Switch(
                            checked = autoScrobbleEnabled,
                            onCheckedChange = { checked ->
                                autoScrobbleEnabled = checked
                                WatchLibraryManager.setAutoScrobbleEnabled(context, checked)
                                AaxionToast.show(context, if (checked) "Auto-scrobble enabled (50%)" else "Auto-scrobble disabled")
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor,
                                uncheckedThumbColor = TextTertiary,
                                uncheckedTrackColor = Surface2
                            )
                        )
                    }

                    // Ignored Titles (Never Add to Watch Library)
                    var ignoredCount by remember { mutableIntStateOf(WatchLibraryManager.getIgnoredCount(context)) }
                    if (ignoredCount > 0) {
                        InsetGlassDivider(startIndent = 62.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                GlassPillIconButton(
                                    onClick = {},
                                    icon = Icons.Default.Block,
                                    contentDescription = null,
                                    size = 32.dp,
                                    iconSize = 16.dp,
                                    tint = AaxionDanger
                                )
                                Column {
                                    Text(
                                        text = "Excluded Titles",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = ModernSans
                                    )
                                    Text(
                                        text = "$ignoredCount title(s) set to never add",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = ModernSans
                                    )
                                }
                            }

                            GlassButton(
                                text = "Reset",
                                onClick = {
                                    WatchLibraryManager.clearAllIgnored(context)
                                    ignoredCount = 0
                                    AaxionToast.show(context, "Cleared excluded titles")
                                },
                                isPrimary = false,
                                accentColor = AaxionDanger,
                                cornerRadius = CornerRadiusSmall
                            )
                        }
                    }

                    InsetGlassDivider(startIndent = 62.dp)

                    // OMDB API Key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showApiKeyDialog = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(AccentAmber.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Movie,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "OMDB API Key",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (currentOmdbKey == OmdbClient.DEFAULT_OMDB_KEY) {
                                        "Default Community Key ($currentOmdbKey)"
                                    } else {
                                        "Custom Key (••••${currentOmdbKey.takeLast(4)})"
                                    },
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit OMDB Key",
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // 6. SECTION: ABOUT & UPDATES
                SettingsSectionHeader("ABOUT & UPDATES")
                InsetGroupedGlassCard(accentHighlight = accentColor) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAbout() }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "About ${com.codershubinc.aaxion_mob.core.AppConstants.APP_NAME}",
                                color = TextPrimary,
                                fontSize = 13.5.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "v${com.codershubinc.aaxion_mob.BuildConfig.VERSION_NAME} • Updates, repository & project info",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = ModernSans
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Open About",
                            tint = TextTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // 7. SECTION: ACCOUNT / TERMINATE
                SettingsSectionHeader("ACCOUNT")
                InsetGroupedGlassCard(accentHighlight = AaxionDanger) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLogout() }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = AaxionDanger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Sign Out & Terminate Session",
                                color = AaxionDanger,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Clears master token, access token, and local cache",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = ModernSans
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    if (wrapWithBackground) {
        AmoledGlassBackground(accentColor = accentColor) {
            content()
        }
    } else {
        content()
    }

    if (showApiKeyDialog) {
        var keyInput by remember { mutableStateOf(currentOmdbKey) }

        GlassDialog(
            onDismissRequest = { showApiKeyDialog = false },
            accentHighlight = AccentAmber
        ) {
            Text(
                "OMDB API Key",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                fontFamily = ModernSans
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Used to automatically fetch high-res posters, IMDb ratings, and movie synopsis. You can get a free personal key at omdbapi.com/apikey.aspx",
                color = TextTertiary,
                fontSize = 12.sp,
                fontFamily = ModernSans,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("API Key", fontFamily = ModernSans) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentAmber,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = AccentAmber,
                    unfocusedLabelColor = TextTertiary
                )
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassButton(
                    text = "USE DEFAULT",
                    onClick = {
                        keyInput = OmdbClient.DEFAULT_OMDB_KEY
                        OmdbClient.setApiKey(context, keyInput)
                        currentOmdbKey = keyInput
                        showApiKeyDialog = false
                        AaxionToast.show(context, "Reset to default OMDB key")
                    },
                    isPrimary = false,
                    accentColor = accentColor,
                    cornerRadius = CornerRadiusSmall
                )
                Spacer(modifier = Modifier.width(8.dp))
                GlassButton(
                    text = "Save",
                    onClick = {
                        val trimmed = keyInput.trim()
                        if (trimmed.isNotBlank()) {
                            OmdbClient.setApiKey(context, trimmed)
                            currentOmdbKey = trimmed
                            showApiKeyDialog = false
                            AaxionToast.show(context, "OMDB API Key updated")
                        } else {
                            AaxionToast.show(context, "Key cannot be empty")
                        }
                    },
                    accentColor = AccentAmber
                )
            }
        }
    }

    if (showWatchLibraryConfigDialog) {
        var urlInput by remember { mutableStateOf(watchLibraryUrl) }
        var keyInput by remember { mutableStateOf(watchLibraryApiKey) }

        GlassDialog(
            onDismissRequest = { showWatchLibraryConfigDialog = false },
            accentHighlight = accentColor
        ) {
            Text(
                "Watch Library Configuration",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                fontFamily = ModernSans
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Configure your external Watch Library service endpoint and API authentication key for auto-scrobbling.",
                color = TextTertiary,
                fontSize = 12.sp,
                fontFamily = ModernSans,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Endpoint input
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("Endpoint / Server URL", fontFamily = ModernSans) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = TextTertiary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // API key input next to endpoint
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("Watch Library API Key", fontFamily = ModernSans) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = TextTertiary
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassButton(
                        text = "DEFAULT URL",
                        onClick = {
                            urlInput = ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL
                        },
                        isPrimary = false,
                        accentColor = accentColor,
                        cornerRadius = CornerRadiusSmall
                    )
                    GlassButton(
                        text = "CLEAR KEY",
                        onClick = {
                            keyInput = ""
                        },
                        isPrimary = false,
                        accentColor = accentColor,
                        cornerRadius = CornerRadiusSmall
                    )
                }

                GlassButton(
                    text = "Save",
                    onClick = {
                        val trimmedUrl = urlInput.trim()
                        val trimmedKey = keyInput.trim()
                        if (trimmedUrl.isBlank()) {
                            AaxionToast.show(context, "Endpoint URL cannot be empty")
                            return@GlassButton
                        }
                        WatchLibraryManager.setBaseUrl(context, trimmedUrl)
                        WatchLibraryManager.setApiKey(context, trimmedKey)
                        watchLibraryUrl = trimmedUrl
                        watchLibraryApiKey = trimmedKey
                        showWatchLibraryConfigDialog = false
                        AaxionToast.show(context, "Watch Library settings saved")
                    },
                    accentColor = AccentPrimary
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        color = TextTertiary,
        fontSize = 12.sp,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
    )
}
