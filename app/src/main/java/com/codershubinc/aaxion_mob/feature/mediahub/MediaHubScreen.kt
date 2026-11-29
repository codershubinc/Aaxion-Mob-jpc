package com.codershubinc.aaxion_mob.feature.mediahub

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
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
    val omdbDb = remember(context) { OmdbMetadataCacheDb.getInstance(context) }
    val omdbMap by omdbDb.cachedItems.collectAsState()
    val dirManager = remember(context) { MediaDirectoryManager.getInstance(context) }
    val dirTypesMap by dirManager.directoryTypes.collectAsState()
    val vlcManager = remember(context) { VlcPlayerManager.getInstance(context) }

    var selectedFilter by remember { mutableStateOf(MediaHubFilter.ALL) }
    var selectedSort by remember { mutableStateOf(MediaHubSort.RATING) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    val allEntries = remember(omdbMap, dirTypesMap) {
        MediaHubAggregator.buildEntries(
            omdbItems = omdbMap.values,
            resolveDirType = { path -> dirManager.resolveDirectoryType(path) },
            getProgress = { path ->
                vlcManager.getProgress(path)?.let { it.positionMs to it.durationMs }
            }
        )
    }

    val availableGenres = remember(allEntries) {
        MediaHubAggregator.extractAvailableGenres(allEntries)
    }

    val displayedEntries = remember(allEntries, selectedFilter, selectedGenre, searchQuery, selectedSort) {
        MediaHubAggregator.filterAndSort(
            entries = allEntries,
            filter = selectedFilter,
            selectedGenre = selectedGenre,
            query = searchQuery,
            sort = selectedSort
        )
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
                    text = "${displayedEntries.size} indexed titles",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono
                )
            }

            // Sort cycle pill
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
                Text("Search titles, genres, or year...", color = TextTertiary, fontSize = 12.5.sp)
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

        // Filter & Genre Pills Row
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(if (isSelected) chipColor.copy(alpha = 0.22f) else Surface2)
                        .border(0.8.dp, if (isSelected) chipColor.copy(alpha = 0.7f) else GlassHairline, RoundedCornerShape(CornerRadiusPill))
                        .clickable { selectedFilter = filter }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = filter.label,
                        color = if (isSelected) chipColor else TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            if (availableGenres.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(GlassHairline)
                )
                availableGenres.forEach { genre ->
                    val isSelected = selectedGenre == genre
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(if (isSelected) AccentPrimary.copy(alpha = 0.20f) else Surface1)
                            .border(0.7.dp, if (isSelected) AccentPrimary.copy(alpha = 0.65f) else GlassHairline, RoundedCornerShape(CornerRadiusPill))
                            .clickable {
                                selectedGenre = if (isSelected) null else genre
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = genre,
                            color = if (isSelected) AccentPrimary else TextTertiary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (displayedEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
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
                        text = if (allEntries.isEmpty()) {
                            "No Movies or Series indexed yet"
                        } else {
                            "No titles match your filters"
                        },
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (allEntries.isEmpty()) {
                            "Mark folders as Movies or TV Series in Drive and browse them to populate posters & IMDb ratings here."
                        } else {
                            "Try clearing your search query or genre filter."
                        },
                        color = TextTertiary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    if (allEntries.isEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigateToDrive(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Open Drive", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = if (isTablet) GridCells.Adaptive(minSize = 136.dp) else GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(displayedEntries, key = { it.rawPath }) { entry ->
                    MediaHubPosterCard(
                        entry = entry,
                        onClick = {
                            val fileName = entry.rawPath.substringAfterLast('/')
                            val isVideoFile = FileItem(
                                name = fileName,
                                isDir = false,
                                size = 0L,
                                path = entry.rawPath,
                                rawPath = entry.rawPath
                            ).isVideo

                            if (isVideoFile) {
                                val fileItem = FileItem(
                                    name = fileName,
                                    isDir = false,
                                    size = 0L,
                                    path = entry.rawPath,
                                    rawPath = entry.rawPath
                                )
                                val streamUrl = fileItem.buildStreamUrl(serverUri, token)
                                val shouldResume = entry.progressMs >= 5000L
                                vlcManager.launchVlc(
                                    context = context,
                                    file = fileItem,
                                    streamUrl = streamUrl,
                                    resume = shouldResume,
                                    token = token,
                                    customTitle = entry.title,
                                    posterUrl = entry.omdb.posterUrl.takeIf { entry.omdb.hasPoster },
                                    serverUri = serverUri
                                )
                            } else {
                                onNavigateToDrive(entry.rawPath)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaHubPosterCard(
    entry: MediaHubEntry,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val posterSource = remember(entry.omdb.posterUrl) {
        if (entry.omdb.hasPoster) {
            PosterCacheManager.getInstance(context).resolvePosterSource(entry.omdb.posterUrl)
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

            // Rating badge top-left
            if (entry.omdb.hasRating) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "★ ${entry.omdb.rating}",
                        color = Color(0xFFFFD700),
                        fontSize = 9.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Type badge bottom-right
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

            // Progress bar at bottom if partially watched
            if (entry.progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(entry.progressFraction)
                            .fillMaxHeight()
                            .background(typeColor)
                    )
                }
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

        if (entry.year.isNotBlank()) {
            Text(
                text = entry.year,
                color = TextTertiary,
                fontSize = 10.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1
            )
        }
    }
}
