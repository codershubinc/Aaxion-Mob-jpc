package com.codershubinc.aaxion_mob.feature.mediahub

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.external.watchlibrary.MediaHubFilter
import com.codershubinc.aaxion_mob.core.external.watchlibrary.MediaHubSort
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryApi
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaEntry
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentPrimary
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSearchPill
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextMuted
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch

private object MediaHubSpacing {
    val ScreenHorizontal = 16.dp
    val TopBarHorizontal = 14.dp
    val TopBarVertical = 10.dp
    val HeaderGap = 10.dp
    val ChipGap = 8.dp
    val SectionGap = 8.dp
    val GridGapPhone = 14.dp
    val GridGapTablet = 16.dp
    val GridMinCellTablet = 168.dp
    val GridTopPadding = 6.dp
    val GridBottomPadding = 104.dp
    val HeaderButtonSize = 36.dp
    val HeaderIconSize = 18.dp
    val SearchHeight = 40.dp
    val SearchIconSize = 16.dp
    val SearchHorizontal = 12.dp
    val ChipHorizontal = 11.dp
    val ChipVertical = 6.dp
    val StatePadding = 24.dp
    val EmptyIconSize = 48.dp
    val LoaderSize = 22.dp
    val BorderThin = 0.8.dp
}

@Suppress("UNUSED_PARAMETER")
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

    val hubState by WatchLibraryStore.hubState.collectAsState()
    val allEntries = hubState.entries
    val totalCount = hubState.totalCount
    val isLoading = hubState.isLoading
    val isLoadingMore = hubState.isLoadingMore
    val errorMessage = hubState.errorMessage
    val selectedFilter = hubState.selectedFilter
    val selectedStatus = hubState.selectedStatus
    val selectedGenre = hubState.selectedGenre
    val selectedSort = hubState.selectedSort
    val searchQuery = hubState.searchQuery
    val isSearchExpanded = hubState.isSearchExpanded

    var showSortMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var selectedEntryForDetails by remember { mutableStateOf<WatchLibraryMediaEntry?>(null) }

    val gridState = rememberLazyGridState()
    val hasMore = hubState.hasMore

    BackHandler(enabled = selectedEntryForDetails == null) {
        when {
            isSearchExpanded || searchQuery.isNotBlank() -> WatchLibraryStore.setSearchExpanded(false)
            else -> onBack()
        }
    }

    LaunchedEffect(Unit) {
        WatchLibraryStore.ensureLoaded(context)
    }

    val availableStatuses = remember(allEntries) { WatchLibraryApi.extractAvailableStatuses(allEntries) }
    val availableGenres = remember(allEntries) { WatchLibraryApi.extractAvailableGenres(allEntries) }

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

    LaunchedEffect(gridState, displayedEntries.size, hasMore) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }.collect { lastVisible ->
            if (hasMore && !isLoading && !isLoadingMore && lastVisible >= (displayedEntries.size - 6).coerceAtLeast(0)) {
                WatchLibraryStore.loadNextPage(context)
            }
        }
    }

    val hasActiveFacetFilters = selectedStatus != null || selectedGenre != null

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            MediaHubTopBar(
                displayedCount = displayedEntries.size,
                totalCount = totalCount,
                isLoading = isLoading,
                isSearchOpen = isSearchExpanded || searchQuery.isNotBlank(),
                selectedSort = selectedSort,
                showSortMenu = showSortMenu,
                accentColor = accentColor,
                onBack = onBack,
                onToggleSearch = {
                    WatchLibraryStore.setSearchExpanded(!isSearchExpanded)
                },
                onOpenSortMenu = { showSortMenu = true },
                onDismissSortMenu = { showSortMenu = false },
                onSelectSort = { sort ->
                    WatchLibraryStore.setSort(context, sort)
                    showSortMenu = false
                },
                onRefresh = { WatchLibraryStore.refresh(context) }
            )

            AnimatedVisibility(
                visible = isSearchExpanded || searchQuery.isNotBlank(),
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(tween(140))
            ) {
                MediaHubSearchBar(
                    query = searchQuery,
                    onQueryChange = { WatchLibraryStore.setSearchQuery(it) },
                    onClear = {
                        if (searchQuery.isNotBlank()) WatchLibraryStore.setSearchQuery("")
                        else WatchLibraryStore.setSearchExpanded(false)
                    },
                    accentColor = accentColor
                )
            }

            // Compact filter bar: All / Movies / Series + optional Status & Genre menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = MediaHubSpacing.ScreenHorizontal, vertical = MediaHubSpacing.SectionGap),
                horizontalArrangement = Arrangement.spacedBy(MediaHubSpacing.ChipGap),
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
                        onClick = { WatchLibraryStore.setFilter(filter) }
                    )
                }

                if (availableStatuses.isNotEmpty() || availableGenres.isNotEmpty()) {
                    Box {
                        val filterLabel = listOfNotNull(selectedStatus, selectedGenre)
                            .joinToString(" • ")
                            .ifBlank { "Filter" }
                        AaxionButton(
                            text = filterLabel,
                            icon = Icons.Default.FilterList,
                            onClick = { showFilterMenu = true },
                            variant = if (hasActiveFacetFilters) AaxionButtonVariant.TONAL else AaxionButtonVariant.SECONDARY,
                            size = AaxionButtonSize.SM,
                            accentColor = accentColor
                        )
                        MediaHubFacetMenu(
                            expanded = showFilterMenu,
                            statuses = availableStatuses,
                            genres = availableGenres,
                            selectedStatus = selectedStatus,
                            selectedGenre = selectedGenre,
                            accentColor = accentColor,
                            onDismiss = { showFilterMenu = false },
                            onSelectStatus = { WatchLibraryStore.setStatus(it) },
                            onSelectGenre = { WatchLibraryStore.setGenre(it) },
                            onClearAll = {
                                WatchLibraryStore.clearFacetFilters()
                                showFilterMenu = false
                            }
                        )
                    }
                }
            }

            val viewModeKey = when {
                isLoading -> 0
                errorMessage != null && allEntries.isEmpty() -> 1
                displayedEntries.isEmpty() -> 2
                else -> 3
            }

            AnimatedContent(
                targetState = viewModeKey,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "watch_library_content_state"
            ) { mode ->
                when (mode) {
                    0 -> MediaHubSkeletonGrid(
                        isTablet = isTablet,
                        accentColor = accentColor,
                        modifier = Modifier.fillMaxSize()
                    )
                    1 -> MediaHubErrorState(
                        message = errorMessage ?: "Check Watch Library URL & API key in Settings",
                        accentColor = accentColor,
                        onRetry = { WatchLibraryStore.refresh(context) }
                    )
                    2 -> MediaHubEmptyState(
                        isLibraryEmpty = allEntries.isEmpty(),
                        accentColor = accentColor,
                        onClearFilters = { WatchLibraryStore.clearAllFilters() }
                    )
                    else -> {
                        val gridSpacing = if (isTablet) MediaHubSpacing.GridGapTablet else MediaHubSpacing.GridGapPhone
                        LazyVerticalGrid(
                            state = gridState,
                            columns = if (isTablet) GridCells.Adaptive(minSize = MediaHubSpacing.GridMinCellTablet) else GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = MediaHubSpacing.ScreenHorizontal,
                                top = MediaHubSpacing.GridTopPadding,
                                end = MediaHubSpacing.ScreenHorizontal,
                                bottom = MediaHubSpacing.GridBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                            verticalArrangement = Arrangement.spacedBy(gridSpacing)
                        ) {
                            items(
                                items = displayedEntries,
                                key = { "${it.mediaType}:${it.id}:${it.title}" }
                            ) { entry ->
                                MediaHubPosterCard(
                                    entry = entry,
                                    onClick = { selectedEntryForDetails = entry },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(200),
                                        fadeOutSpec = tween(150),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                )
                            }
                            if (isLoadingMore || hasMore) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = MediaHubSpacing.GridTopPadding * 2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(MediaHubSpacing.LoaderSize),
                                                color = accentColor,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            AaxionButton(
                                                text = "Load More (${allEntries.size} / $totalCount)",
                                                onClick = { WatchLibraryStore.loadNextPage(context) },
                                                variant = AaxionButtonVariant.TONAL,
                                                size = AaxionButtonSize.SM,
                                                accentColor = accentColor
                                            )
                                        }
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
}

@Composable
private fun MediaHubTopBar(
    displayedCount: Int,
    totalCount: Int,
    isLoading: Boolean,
    isSearchOpen: Boolean,
    selectedSort: MediaHubSort,
    showSortMenu: Boolean,
    accentColor: Color,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenSortMenu: () -> Unit,
    onDismissSortMenu: () -> Unit,
    onSelectSort: (MediaHubSort) -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MediaHubSpacing.ChipGap),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = MediaHubSpacing.TopBarHorizontal,
                vertical = MediaHubSpacing.TopBarVertical
            )
    ) {
        GlassPillIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            size = MediaHubSpacing.HeaderButtonSize,
            iconSize = MediaHubSpacing.HeaderIconSize,
            tint = TextPrimary,
            accentHighlight = accentColor
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Movies & Series",
                color = TextPrimary,
                fontSize = 18.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    isLoading && totalCount == 0 -> "Loading catalog..."
                    totalCount > 0 -> "$displayedCount / $totalCount titles"
                    else -> "$displayedCount titles"
                },
                color = TextTertiary,
                fontSize = 11.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1
            )
        }

        AaxionIconButton(
            icon = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
            contentDescription = if (isSearchOpen) "Close Search" else "Search Catalog",
            onClick = onToggleSearch,
            variant = if (isSearchOpen) AaxionButtonVariant.TONAL else AaxionButtonVariant.SECONDARY,
            size = MediaHubSpacing.HeaderButtonSize,
            iconSize = MediaHubSpacing.HeaderIconSize,
            accentColor = accentColor,
            tintOverride = if (isSearchOpen) accentColor else TextPrimary
        )

        Box {
            AaxionButton(
                text = selectedSort.label,
                icon = Icons.AutoMirrored.Filled.Sort,
                onClick = onOpenSortMenu,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor
            )
            GlassContextMenu(
                expanded = showSortMenu,
                onDismissRequest = onDismissSortMenu,
                accentHighlight = accentColor
            ) {
                MediaHubSort.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = sort.label,
                                color = if (sort == selectedSort) accentColor else TextPrimary,
                                fontFamily = ModernSans,
                                fontSize = 13.sp,
                                fontWeight = if (sort == selectedSort) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        trailingIcon = if (sort == selectedSort) {
                            { Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = { onSelectSort(sort) }
                    )
                }
            }
        }

        AaxionIconButton(
            icon = Icons.Default.Refresh,
            contentDescription = "Refresh Library",
            onClick = onRefresh,
            variant = AaxionButtonVariant.SECONDARY,
            size = MediaHubSpacing.HeaderButtonSize,
            iconSize = MediaHubSpacing.HeaderIconSize,
            isLoading = isLoading && totalCount > 0,
            enabled = !isLoading,
            accentColor = accentColor,
            tintOverride = TextPrimary
        )
    }
}

@Composable
private fun MediaHubSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    accentColor: Color
) {
    val shape = RoundedCornerShape(CornerRadiusSearchPill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MediaHubSpacing.ScreenHorizontal, vertical = MediaHubSpacing.SectionGap / 2)
            .height(MediaHubSpacing.SearchHeight)
            .clip(shape)
            .background(Surface2)
            .border(MediaHubSpacing.BorderThin, if (query.isNotBlank()) accentColor.copy(alpha = 0.55f) else GlassHairline, shape)
            .padding(horizontal = MediaHubSpacing.SearchHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MediaHubSpacing.ChipGap)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = if (query.isNotBlank()) accentColor else TextSecondary,
            modifier = Modifier.size(MediaHubSpacing.SearchIconSize)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "Search titles, IMDb ID, genres, year...",
                    color = TextTertiary,
                    fontFamily = ModernSans,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Clear search",
            tint = TextSecondary,
            modifier = Modifier
                .size(MediaHubSpacing.SearchIconSize)
                .clickable(onClick = onClear)
        )
    }
}

@Composable
private fun MediaHubFacetMenu(
    expanded: Boolean,
    statuses: List<String>,
    genres: List<String>,
    selectedStatus: String?,
    selectedGenre: String?,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSelectStatus: (String) -> Unit,
    onSelectGenre: (String) -> Unit,
    onClearAll: () -> Unit
) {
    GlassContextMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        if (selectedStatus != null || selectedGenre != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Clear Active Filters",
                        color = AccentPrimary,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    )
                },
                onClick = onClearAll
            )
            GlassMenuDivider()
        }
        if (statuses.isNotEmpty()) {
            statuses.forEach { statusLabel ->
                val isSelected = selectedStatus == statusLabel
                DropdownMenuItem(
                    text = {
                        Text(
                            text = statusLabel,
                            color = if (isSelected) accentColor else TextPrimary,
                            fontFamily = ModernSans,
                            fontSize = 13.sp
                        )
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = { onSelectStatus(statusLabel) }
                )
            }
            if (genres.isNotEmpty()) GlassMenuDivider()
        }
        genres.take(12).forEach { genre ->
            val isSelected = selectedGenre == genre
            DropdownMenuItem(
                text = {
                    Text(
                        text = genre,
                        color = if (isSelected) accentColor else TextSecondary,
                        fontFamily = ModernSans,
                        fontSize = 12.5.sp
                    )
                },
                trailingIcon = if (isSelected) {
                    { Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp)) }
                } else null,
                onClick = { onSelectGenre(genre) }
            )
        }
    }
}

@Composable
private fun MediaHubErrorState(
    message: String,
    accentColor: Color,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(MediaHubSpacing.StatePadding),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                tint = AaxionDanger,
                modifier = Modifier.size(MediaHubSpacing.EmptyIconSize)
            )
            Spacer(modifier = Modifier.height(MediaHubSpacing.GridTopPadding * 2))
            Text(
                text = "Unable to load Watch Library",
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(MediaHubSpacing.GridTopPadding))
            Text(
                text = message,
                color = TextTertiary,
                fontFamily = ModernSans,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(MediaHubSpacing.GridGapPhone))
            AaxionButton(
                text = "Retry",
                icon = Icons.Default.Refresh,
                onClick = onRetry,
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.MD,
                accentColor = accentColor
            )
        }
    }
}

@Composable
private fun MediaHubEmptyState(
    isLibraryEmpty: Boolean,
    accentColor: Color,
    onClearFilters: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(MediaHubSpacing.StatePadding),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.MovieFilter,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(MediaHubSpacing.EmptyIconSize)
            )
            Spacer(modifier = Modifier.height(MediaHubSpacing.GridTopPadding * 2))
            Text(
                text = if (isLibraryEmpty) "Your Watch Library is empty" else "No titles match your filters",
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(MediaHubSpacing.GridTopPadding))
            Text(
                text = if (isLibraryEmpty) {
                    "Movies and series you watch or scrobble will appear here."
                } else {
                    "Try clearing your search query or category filters."
                },
                color = TextTertiary,
                fontFamily = ModernSans,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            if (!isLibraryEmpty) {
                Spacer(modifier = Modifier.height(MediaHubSpacing.GridGapPhone))
                AaxionButton(
                    text = "Clear Filters",
                    onClick = onClearFilters,
                    variant = AaxionButtonVariant.TONAL,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun HubFilterChip(
    label: String,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (isSelected) accent.copy(alpha = 0.22f) else Surface2)
            .border(
                width = MediaHubSpacing.BorderThin,
                color = if (isSelected) accent.copy(alpha = 0.7f) else GlassHairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = MediaHubSpacing.ChipHorizontal,
                vertical = MediaHubSpacing.ChipVertical
            )
    ) {
        Text(
            text = label,
            color = if (isSelected) accent else TextSecondary,
            fontFamily = ModernSans,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
