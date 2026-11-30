package com.codershubinc.aaxion_mob.feature.mediahub

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryResult
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.ui.designsystem.CloudLoadingIcon
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
fun MediaHubScreen(
    serverUri: String,
    token: String,
    isTablet: Boolean,
    onBack: () -> Unit,
    onNavigateToDrive: (path: String?) -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val scope = rememberCoroutineScope()

    var allEntries by remember { mutableStateOf<List<WatchLibraryMediaEntry>>(emptyList()) }
    var totalCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var reachedEnd by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var selectedFilter by remember { mutableStateOf(MediaHubFilter.ALL) }
    var selectedStatus by remember { mutableStateOf<String?>(null) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedSort by remember { mutableStateOf(MediaHubSort.MODIFIED) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedEntryForDetails by remember { mutableStateOf<WatchLibraryMediaEntry?>(null) }

    val gridState = rememberLazyGridState()
    val hasMore = !reachedEnd && allEntries.size < totalCount

    BackHandler(enabled = selectedEntryForDetails == null, onBack = onBack)

    LaunchedEffect(refreshTrigger, selectedSort) {
        isLoading = true
        isLoadingMore = false
        reachedEnd = false
        errorMessage = null
        currentPage = 1
        when (val result = WatchLibraryApi.fetchLibraryPage(context, page = 1, limit = WatchLibraryApi.DEFAULT_PAGE_SIZE, sort = selectedSort)) {
            is WatchLibraryResult.Success -> {
                allEntries = result.data.items
                totalCount = result.data.total
                if (result.data.items.isEmpty() || result.data.items.size >= result.data.total) {
                    reachedEnd = true
                }
            }
            is WatchLibraryResult.Error -> {
                errorMessage = result.message
            }
        }
        isLoading = false
    }

    fun loadNextPage() {
        if (isLoading || isLoadingMore || reachedEnd || allEntries.size >= totalCount) return
        isLoadingMore = true
        val nextPage = currentPage + 1
        scope.launch {
            try {
                when (val result = WatchLibraryApi.fetchLibraryPage(context, page = nextPage, limit = WatchLibraryApi.DEFAULT_PAGE_SIZE, sort = selectedSort)) {
                    is WatchLibraryResult.Success -> {
                        val existingIds = allEntries.map { it.id }.toHashSet()
                        val newItems = result.data.items.filter { existingIds.add(it.id) }
                        if (result.data.items.isEmpty() || newItems.isEmpty()) {
                            reachedEnd = true
                        } else {
                            allEntries = allEntries + newItems
                            totalCount = result.data.total
                            currentPage = nextPage
                        }
                    }
                    is WatchLibraryResult.Error -> {
                        com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.error(result.message)
                    }
                }
            } finally {
                isLoadingMore = false
            }
        }
    }

    val availableStatuses = remember(allEntries) {
        WatchLibraryApi.extractAvailableStatuses(allEntries)
    }

    val availableGenres = remember(allEntries) {
        WatchLibraryApi.extractAvailableGenres(allEntries)
    }

    val displayedEntries = remember(
        allEntries,
        selectedFilter,
        selectedStatus,
        selectedGenre,
        searchQuery,
        selectedSort
    ) {
        WatchLibraryApi.filterAndSort(
            entries = allEntries,
            filter = selectedFilter,
            selectedStatus = selectedStatus,
            selectedGenre = selectedGenre,
            query = searchQuery,
            sort = selectedSort
        )
    }

    // Auto-paginate when scrolling near the end without cancelling on isLoadingMore state changes
    LaunchedEffect(gridState, displayedEntries.size, hasMore) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }.collect { lastVisible ->
            if (hasMore && !isLoading && !isLoadingMore && lastVisible >= (displayedEntries.size - 6).coerceAtLeast(0)) {
                loadNextPage()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Surface2)
                    .border(0.8.dp, GlassHairline, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Movies & Series Hub",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (totalCount > 0) {
                        "by Watch Library • ${displayedEntries.size} / $totalCount"
                    } else {
                        "by Watch Library • ${displayedEntries.size} titles"
                    },
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono
                )
            }

            // Refresh button
            IconButton(
                onClick = { refreshTrigger++ },
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Surface2)
                    .border(0.8.dp, GlassHairline, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh Library",
                    tint = TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Sort cycle pill (defaults to Recent / Last Modified)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(Surface2)
                    .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill))
                    .clickable {
                        val values = MediaHubSort.entries
                        selectedSort = values[(selectedSort.ordinal + 1) % values.size]
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = "Sort",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = selectedSort.label,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text("Search titles, IMDb ID, genres, or year...", color = TextTertiary, fontSize = 12.5.sp)
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextTertiary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = GlassHairline,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = accentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Categorization Pills Row: Type + Status + Genre
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaHubFilter.entries.forEach { filter ->
                val isSelected = selectedFilter == filter
                val chipColor = when (filter) {
                    MediaHubFilter.ALL -> accentColor
                    MediaHubFilter.MOVIES -> AccentAmber
                    MediaHubFilter.SERIES -> AccentViolet
                }
                HubFilterChip(
                    label = filter.label,
                    isSelected = isSelected,
                    accent = chipColor,
                    onClick = { selectedFilter = filter }
                )
            }

            if (availableStatuses.isNotEmpty()) {
                Box(modifier = Modifier.width(1.dp).height(18.dp).background(GlassHairline))
                availableStatuses.forEach { statusLabel ->
                    val isSelected = selectedStatus == statusLabel
                    val statusColor = when {
                        statusLabel.equals("Completed", ignoreCase = true) -> AccentEmerald
                        statusLabel.equals("Watching", ignoreCase = true) -> AccentPrimary
                        else -> accentColor
                    }
                    HubFilterChip(
                        label = statusLabel,
                        isSelected = isSelected,
                        accent = statusColor,
                        onClick = { selectedStatus = if (isSelected) null else statusLabel }
                    )
                }
            }

            if (availableGenres.isNotEmpty()) {
                Box(modifier = Modifier.width(1.dp).height(18.dp).background(GlassHairline))
                availableGenres.forEach { genre ->
                    val isSelected = selectedGenre == genre
                    HubFilterChip(
                        label = genre,
                        isSelected = isSelected,
                        accent = AccentPrimary,
                        onClick = { selectedGenre = if (isSelected) null else genre }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            isLoading && allEntries.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CloudLoadingIcon(color = accentColor)
                }
            }
            errorMessage != null && allEntries.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = AaxionDanger,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Unable to load Watch Library",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage ?: "Check Watch Library URL & API key in Settings",
                            color = TextTertiary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { refreshTrigger++ },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
            displayedEntries.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.MovieFilter,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (allEntries.isEmpty()) "Your Watch Library is empty" else "No titles match your filters",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (allEntries.isEmpty()) {
                                "Movies and series you watch or scrobble will appear here."
                            } else {
                                "Try clearing your search query or category filters."
                            },
                            color = TextTertiary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = if (isTablet) GridCells.Adaptive(minSize = 136.dp) else GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(displayedEntries, key = { "${it.mediaType}:${it.id}:${it.title}" }) { entry ->
                        MediaHubPosterCard(
                            entry = entry,
                            onClick = { selectedEntryForDetails = entry }
                        )
                    }
                    if (isLoadingMore || hasMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = accentColor,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = "Tap to load more (${allEntries.size} / $totalCount)",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMono,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(CornerRadiusPill))
                                            .clickable { loadNextPage() }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedEntryForDetails?.let { entry ->
        MediaHubDetailsModal(
            entry = entry,
            onDismiss = { selectedEntryForDetails = null }
        )
    }
}

@Composable
private fun HubFilterChip(
    label: String,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(CornerRadiusPill))
            .background(if (isSelected) accent.copy(alpha = 0.22f) else Surface2)
            .border(0.8.dp, if (isSelected) accent.copy(alpha = 0.7f) else GlassHairline, RoundedCornerShape(CornerRadiusPill))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (isSelected) accent else TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun MediaHubPosterCard(
    entry: WatchLibraryMediaEntry,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val posterSource = remember(entry.posterUrl) {
        if (entry.hasPoster) {
            PosterCacheManager.getInstance(context).resolvePosterSource(entry.posterUrl)
        } else null
    }
    val typeColor = if (entry.mediaType == DirectoryMediaType.SERIES) AccentViolet else AccentAmber

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(12.dp))
                .background(Surface2)
                .border(0.8.dp, GlassHairline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (posterSource != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(posterSource)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .crossfade(true)
                        .size(280)
                        .build(),
                    contentDescription = entry.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = if (entry.mediaType == DirectoryMediaType.SERIES) Icons.Default.LiveTv else Icons.Default.Movie,
                    contentDescription = null,
                    tint = typeColor,
                    modifier = Modifier.size(32.dp)
                )
            }

            if (entry.rating != null && entry.rating > 0.0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "★ %.1f".format(entry.rating),
                        color = Color(0xFFFFD700),
                        fontSize = 9.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (entry.formattedStatus.isNotBlank()) {
                val statusColor = when {
                    entry.status.equals("completed", ignoreCase = true) -> AccentEmerald
                    entry.status.equals("watching", ignoreCase = true) -> AccentPrimary
                    else -> TextSecondary
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = entry.formattedStatus.uppercase(),
                        color = statusColor,
                        fontSize = 7.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.85f))
                    .border(0.6.dp, typeColor.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = if (entry.mediaType == DirectoryMediaType.SERIES) "SERIES" else "MOVIE",
                    color = typeColor,
                    fontSize = 7.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = entry.title,
            color = TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val subLine = buildString {
            if (entry.year.isNotBlank()) append(entry.year)
            if (entry.mediaType == DirectoryMediaType.SERIES && entry.season != null && entry.episode != null) {
                if (isNotEmpty()) append(" • ")
                append("S%02dE%02d".format(entry.season, entry.episode))
            }
        }
        if (subLine.isNotBlank()) {
            Text(
                text = subLine,
                color = TextTertiary,
                fontSize = 10.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1
            )
        }
    }
}
