package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.network.OmdbSearchResult
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Expandable submenu in file actions for IMDb / OMDB metadata lookup.
 * Supports auto-detection, custom text queries, year filtering, and direct IMDb ID (tt...) input.
 */
@Composable
fun ImdbMetadataSubmenu(
    file: FileItem,
    cachedOmdb: OmdbMediaItem?,
    parsedMedia: ParsedMediaInfo?,
    isSeriesDefault: Boolean = false,
    onOmdbUpdated: (OmdbMediaItem?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExpanded by remember { mutableStateOf(false) }

    // Search state
    var queryInput by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(if (isSeriesDefault) "series" else "movie") }
    var isSearching by remember { mutableStateOf(false) }
    var isAutoDetecting by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<OmdbSearchResult>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }

    val detectedImdbId = remember(queryInput) {
        OmdbClient.extractImdbId(queryInput)
    }

    // Submenu Header Row
    ModalActionItem(
        icon = Icons.Default.MovieFilter,
        title = if (cachedOmdb != null) "IMDb Metadata (${cachedOmdb.title})" else "IMDb / OMDB Metadata",
        subtitle = if (cachedOmdb != null) {
            "${if (cachedOmdb.year.isNotBlank()) "${cachedOmdb.year} • " else ""}${cachedOmdb.imdbId.ifBlank { "Matched" }} • Tap to edit / custom search"
        } else {
            "Auto-detect, custom query, or enter IMDb ID (tt...)"
        },
        accentColor = ActionNeutralIconTint,
        onClick = { isExpanded = !isExpanded },
        trailingContent = {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    )

    AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface2.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // 1. Quick Actions Row: Auto-Detect & Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModalCompactPillButton(
                    text = if (isAutoDetecting) "Detecting..." else "Auto-Detect",
                    icon = Icons.Default.AutoFixHigh,
                    accentColor = AccentAmber,
                    isPrimary = cachedOmdb == null,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!isAutoDetecting) {
                            isAutoDetecting = true
                            scope.launch {
                                val res = OmdbClient.fetchMovieMetadata(
                                    context = context,
                                    fileName = file.name,
                                    rawPath = file.rawPath,
                                    isSeries = isSeriesDefault,
                                    forceRefresh = true
                                )
                                isAutoDetecting = false
                                onOmdbUpdated(res)
                                if (res != null) {
                                    AaxionToast.show(context, "Matched: ${res.title} (${res.year})")
                                } else {
                                    AaxionToast.show(context, "No automatic match. Try custom search or IMDb ID below.")
                                }
                            }
                        }
                    }
                )

                if (cachedOmdb != null) {
                    ModalCompactPillButton(
                        text = "Unlink",
                        icon = Icons.Default.LinkOff,
                        accentColor = AaxionDanger,
                        modifier = Modifier.weight(0.6f),
                        onClick = {
                            scope.launch {
                                OmdbClient.unlinkMetadata(context, file.rawPath, parsedMedia?.queryKey)
                                onOmdbUpdated(null)
                                AaxionToast.show(context, "IMDb metadata unlinked")
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            InsetGlassDivider(startIndent = 0.dp)
            Spacer(modifier = Modifier.height(10.dp))

            // 2. Custom Match / IMDb ID Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CUSTOM QUERY OR IMDB ID",
                    color = AccentAmber,
                    fontSize = 10.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                if (detectedImdbId != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(AccentEmerald.copy(alpha = 0.15f))
                            .border(0.8.dp, AccentEmerald.copy(alpha = 0.5f), RoundedCornerShape(CornerRadiusPill))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ID: $detectedImdbId",
                            color = AccentEmerald,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Search / ID Input Field
            OutlinedTextField(
                value = queryInput,
                onValueChange = {
                    queryInput = it
                    searchError = null
                },
                placeholder = {
                    Text(
                        text = "Title or IMDb ID (e.g. Inception or tt1375666)",
                        color = TextTertiary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (detectedImdbId != null) Icons.Default.Tag else Icons.Default.Search,
                        contentDescription = null,
                        tint = if (detectedImdbId != null) AccentEmerald else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (queryInput.isNotBlank()) {
                        IconButton(onClick = { queryInput = ""; searchResults = emptyList(); searchError = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (detectedImdbId != null) AccentEmerald else AccentAmber,
                    unfocusedBorderColor = GlassHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = AccentAmber
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    executeSearch(
                        context = context,
                        scope = scope,
                        query = queryInput,
                        detectedId = detectedImdbId,
                        year = yearInput,
                        type = selectedType,
                        rawPath = file.rawPath,
                        queryKey = parsedMedia?.queryKey ?: "",
                        onSearching = { isSearching = it },
                        onResults = { searchResults = it },
                        onError = { searchError = it },
                        onSuccess = { item ->
                            onOmdbUpdated(item)
                            searchResults = emptyList()
                            queryInput = ""
                        }
                    )
                }),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 4. Filters & Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Type selector chips
                listOf("movie" to "Movie", "series" to "Series", "all" to "All").forEach { (typeKey, label) ->
                    val isSelected = selectedType == typeKey
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(if (isSelected) AccentAmber.copy(alpha = 0.2f) else Surface1)
                            .border(0.7.dp, if (isSelected) AccentAmber.copy(alpha = 0.6f) else HairlineBorder, RoundedCornerShape(CornerRadiusPill))
                            .clickable { selectedType = typeKey }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) AccentAmber else TextTertiary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Optional Year Box
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { if (it.length <= 4) yearInput = it },
                    placeholder = { Text("Year", color = TextTertiary, fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentAmber,
                        unfocusedBorderColor = GlassHairline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = AccentAmber
                    ),
                    modifier = Modifier.width(76.dp)
                )

                // Search / Fetch Button
                Button(
                    onClick = {
                        executeSearch(
                            context = context,
                            scope = scope,
                            query = queryInput,
                            detectedId = detectedImdbId,
                            year = yearInput,
                            type = selectedType,
                            rawPath = file.rawPath,
                            queryKey = parsedMedia?.queryKey ?: "",
                            onSearching = { isSearching = it },
                            onResults = { searchResults = it },
                            onError = { searchError = it },
                            onSuccess = { item ->
                                onOmdbUpdated(item)
                                searchResults = emptyList()
                                queryInput = ""
                            }
                        )
                    },
                    enabled = queryInput.isNotBlank() && !isSearching,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (detectedImdbId != null) AccentEmerald else AccentAmber,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (detectedImdbId != null) Icons.Default.CloudDownload else Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (detectedImdbId != null) "Fetch ID" else "Search",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 5. Search Results / Errors
            if (searchError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = searchError!!,
                    color = AaxionDanger,
                    fontSize = 11.sp,
                    fontFamily = ModernSans
                )
            }

            if (searchResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "SEARCH RESULTS (${searchResults.size}) • TAP TO LINK",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(searchResults) { result ->
                        SearchResultCard(
                            result = result,
                            onClick = {
                                isSearching = true
                                scope.launch {
                                    val item = OmdbClient.fetchByImdbId(
                                        context = context,
                                        imdbId = result.imdbId,
                                        rawPath = file.rawPath,
                                        queryKey = parsedMedia?.queryKey ?: ""
                                    )
                                    isSearching = false
                                    if (item != null) {
                                        onOmdbUpdated(item)
                                        searchResults = emptyList()
                                        queryInput = ""
                                        AaxionToast.show(context, "Linked: ${item.title} (${item.year})")
                                    } else {
                                        AaxionToast.show(context, "Failed to load details for ${result.imdbId}")
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun executeSearch(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    query: String,
    detectedId: String?,
    year: String?,
    type: String?,
    rawPath: String,
    queryKey: String,
    onSearching: (Boolean) -> Unit,
    onResults: (List<OmdbSearchResult>) -> Unit,
    onError: (String?) -> Unit,
    onSuccess: (OmdbMediaItem) -> Unit
) {
    val trimmed = query.trim()
    if (trimmed.isBlank()) return

    onSearching(true)
    onError(null)
    onResults(emptyList())

    scope.launch {
        if (detectedId != null) {
            // Direct IMDb ID Lookup
            val item = OmdbClient.fetchByImdbId(
                context = context,
                imdbId = detectedId,
                rawPath = rawPath,
                queryKey = queryKey
            )
            onSearching(false)
            if (item != null) {
                onSuccess(item)
                AaxionToast.show(context, "Matched: ${item.title} (${item.year})")
            } else {
                onError("No title found on IMDb for ID $detectedId")
            }
        } else {
            // Query OMDB search API
            val results = OmdbClient.search(
                context = context,
                query = trimmed,
                type = type,
                year = year?.takeIf { it.isNotBlank() }
            )
            onSearching(false)
            if (results.isNotEmpty()) {
                onResults(results)
            } else {
                // Try exact title lookup fallback
                val item = OmdbClient.fetchByCustomQuery(
                    context = context,
                    query = trimmed,
                    year = year,
                    isSeries = type == "series",
                    rawPath = rawPath,
                    queryKey = queryKey
                )
                if (item != null) {
                    onSuccess(item)
                    AaxionToast.show(context, "Matched: ${item.title} (${item.year})")
                } else {
                    onError("No OMDB matches found for '$trimmed'. Try entering the IMDb ID (tt...) directly.")
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    result: OmdbSearchResult,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(cardShape)
            .background(Surface1)
            .border(0.8.dp, GlassHairline, cardShape)
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(130.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Surface2),
            contentAlignment = Alignment.Center
        ) {
            if (result.hasPoster) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(result.posterUrl)
                        .crossfade(true)
                        .size(220)
                        .build(),
                    contentDescription = result.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = if (result.type.equals("series", ignoreCase = true)) Icons.Default.Tv else Icons.Default.Movie,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text(
                    text = result.type.uppercase(),
                    color = if (result.type.equals("series", ignoreCase = true)) AccentViolet else AccentAmber,
                    fontSize = 7.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = result.title,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = result.year,
                color = TextTertiary,
                fontSize = 10.sp,
                fontFamily = JetBrainsMono
            )
            Text(
                text = result.imdbId,
                color = TextTertiary,
                fontSize = 8.5.sp,
                fontFamily = JetBrainsMono
            )
        }
    }
}
