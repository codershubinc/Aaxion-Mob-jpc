package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.network.ServerImdbResult
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBadge
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * Expandable submenu in FileActionModal wired to Aaxion Server's IMDb/OMDb cache endpoints:
 * - GET /api/v1/imdb/cache (auto-match, refresh, custom title + year + type)
 * - POST /api/v1/imdb/cache/custom (per-filename custom override by IMDb ID)
 */
@OptIn(ExperimentalLayoutApi::class)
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
    val accentColor = LocalAccentColor.current
    var isExpanded by remember { mutableStateOf(false) }

    var queryInput by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var selectedType by remember(isSeriesDefault) { mutableStateOf(if (isSeriesDefault) "series" else "all") }
    var isSubmitting by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showCustomInfoDialog by remember { mutableStateOf(false) }
    var requestError by remember { mutableStateOf<String?>(null) }

    if (showCustomInfoDialog) {
        CustomImdbInfoDialog(
            file = file,
            cachedOmdb = cachedOmdb,
            parsedMedia = parsedMedia,
            isSeriesDefault = isSeriesDefault,
            onSaved = { updated ->
                requestError = null
                onOmdbUpdated(updated)
            },
            onDismiss = { showCustomInfoDialog = false }
        )
    }

    val detectedImdbId = remember(queryInput) {
        OmdbClient.extractImdbId(queryInput)
    }

    ModalActionItem(
        icon = Icons.Default.MovieFilter,
        title = if (cachedOmdb != null) "IMDb Metadata (${cachedOmdb.title})" else "IMDb Metadata",
        subtitle = if (cachedOmdb != null) {
            buildString {
                if (cachedOmdb.year.isNotBlank()) append("${cachedOmdb.year} • ")
                append(cachedOmdb.imdbId.ifBlank { "Matched" })
                if (cachedOmdb.isCustom) append(" • Custom")
                append(" • Tap to refresh or override")
            }
        } else {
            "Server IMDb lookup or custom ID (tt...) override"
        },
        accentColor = if (cachedOmdb?.isCustom == true) AccentEmerald else ActionNeutralIconTint,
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Current Server Cache Status Strip
            if (cachedOmdb != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(Surface1)
                        .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusChip))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cachedOmdb.isCustom) "Custom filename override" else "Matched via server cache",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans
                        )
                        if (cachedOmdb.isCustom) {
                            Text(
                                text = "Applies only to ${file.name}",
                                color = TextTertiary,
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMono,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusBadge))
                            .background(
                                (if (cachedOmdb.isCustom) AccentEmerald else accentColor).copy(alpha = 0.16f)
                            )
                            .border(
                                width = 0.7.dp,
                                color = (if (cachedOmdb.isCustom) AccentEmerald else accentColor).copy(alpha = 0.45f),
                                shape = RoundedCornerShape(CornerRadiusBadge)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when {
                                cachedOmdb.isCustom && cachedOmdb.imdbId.isNotBlank() -> "CUSTOM • ${cachedOmdb.imdbId}"
                                cachedOmdb.isCustom -> "CUSTOM"
                                else -> cachedOmdb.imdbId
                            },
                            color = if (cachedOmdb.isCustom) AccentEmerald else accentColor,
                            fontSize = 9.5.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 1. Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AaxionButton(
                    text = when {
                        isRefreshing -> "Fetching..."
                        cachedOmdb != null -> "Refresh"
                        else -> "Auto-Match"
                    },
                    icon = if (cachedOmdb != null) Icons.Default.Refresh else Icons.Default.AutoFixHigh,
                    onClick = {
                        if (!isRefreshing && !isSubmitting) {
                            isRefreshing = true
                            requestError = null
                            scope.launch {
                                val res = if (cachedOmdb?.isCustom == true && cachedOmdb.imdbId.isNotBlank()) {
                                    OmdbClient.fetchByImdbIdResult(
                                        context = context,
                                        imdbId = cachedOmdb.imdbId,
                                        rawPath = file.rawPath,
                                        fileName = file.name,
                                        titleHint = parsedMedia?.cleanTitle
                                    )
                                } else {
                                    OmdbClient.fetchMovieMetadataResult(
                                        context = context,
                                        fileName = file.name,
                                        rawPath = file.rawPath,
                                        isSeries = isSeriesDefault,
                                        forceRefresh = true
                                    )
                                }
                                isRefreshing = false
                                handleServerOutcome(
                                    result = res,
                                    onMatched = { item ->
                                        onOmdbUpdated(item)
                                        AaxionToast.show(context, "Matched: ${item.title} (${item.year})")
                                    },
                                    onError = { msg -> requestError = msg }
                                )
                            }
                        }
                    },
                    variant = if (cachedOmdb == null) AaxionButtonVariant.PRIMARY else AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    isLoading = isRefreshing,
                    enabled = !isRefreshing && !isSubmitting,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                )

                if (cachedOmdb?.isCustom == true) {
                    AaxionButton(
                        text = "Auto-Match",
                        icon = Icons.Default.AutoFixHigh,
                        onClick = {
                            if (!isRefreshing && !isSubmitting) {
                                isRefreshing = true
                                requestError = null
                                scope.launch {
                                    val res = OmdbClient.fetchMovieMetadataResult(
                                        context = context,
                                        fileName = file.name,
                                        rawPath = file.rawPath,
                                        isSeries = isSeriesDefault,
                                        forceRefresh = true
                                    )
                                    isRefreshing = false
                                    handleServerOutcome(
                                        result = res,
                                        onMatched = { item ->
                                            onOmdbUpdated(item)
                                            AaxionToast.show(context, "Reset to auto-match: ${item.title}")
                                        },
                                        onError = { msg -> requestError = msg }
                                    )
                                }
                            }
                        },
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        enabled = !isRefreshing && !isSubmitting,
                        accentColor = accentColor
                    )
                }

                if (cachedOmdb != null) {
                    AaxionButton(
                        text = "Clear",
                        icon = Icons.Default.LinkOff,
                        onClick = {
                            scope.launch {
                                OmdbClient.unlinkMetadata(context, file.rawPath, parsedMedia?.queryKey)
                                onOmdbUpdated(null)
                                requestError = null
                                AaxionToast.show(context, "Local IMDb cache cleared")
                            }
                        },
                        variant = AaxionButtonVariant.DANGER,
                        size = AaxionButtonSize.SM,
                        enabled = !isRefreshing && !isSubmitting,
                        accentColor = accentColor
                    )
                }
            }

            AaxionButton(
                text = if (cachedOmdb != null) "Edit Custom IMDb Info & Poster" else "Custom IMDb Info & Poster",
                icon = Icons.Default.EditNote,
                onClick = { showCustomInfoDialog = true },
                variant = AaxionButtonVariant.TONAL,
                size = AaxionButtonSize.SM,
                enabled = !isRefreshing && !isSubmitting,
                accentColor = accentColor,
                modifier = Modifier.fillMaxWidth()
            )

            InsetGlassDivider(startIndent = 0.dp)

            // 2. Title Match or Custom IMDb ID Override Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TITLE MATCH OR CUSTOM IMDb ID",
                    color = accentColor,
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

            OutlinedTextField(
                value = queryInput,
                onValueChange = {
                    queryInput = it
                    requestError = null
                },
                placeholder = {
                    Text(
                        text = "Title or IMDb ID (e.g. Interstellar or tt0816692)",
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
                        IconButton(onClick = { queryInput = ""; requestError = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusPill),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (detectedImdbId != null) AccentEmerald else accentColor,
                    unfocusedBorderColor = GlassHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = if (detectedImdbId != null) AccentEmerald else accentColor
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (queryInput.isNotBlank() && !isSubmitting && !isRefreshing) {
                        executeServerMatchOrOverride(
                            context = context,
                            scope = scope,
                            query = queryInput,
                            detectedId = detectedImdbId,
                            year = yearInput,
                            type = selectedType,
                            rawPath = file.rawPath,
                            fileName = file.name,
                            queryKey = parsedMedia?.queryKey ?: "",
                            titleHint = parsedMedia?.cleanTitle,
                            onBusy = { isSubmitting = it },
                            onError = { requestError = it },
                            onSuccess = { item ->
                                onOmdbUpdated(item)
                                queryInput = ""
                            }
                        )
                    }
                }),
                modifier = Modifier.fillMaxWidth()
            )

            // Type & Year filters (relevant for /api/v1/imdb/cache title lookup; hidden for direct IMDb ID)
            AnimatedVisibility(visible = detectedImdbId == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("all" to "All", "movie" to "Movie", "series" to "Series", "episode" to "Episode").forEach { (typeKey, label) ->
                            val isSelected = selectedType == typeKey
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusPill))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.2f) else Surface1)
                                    .border(
                                        0.7.dp,
                                        if (isSelected) accentColor.copy(alpha = 0.6f) else HairlineBorder,
                                        RoundedCornerShape(CornerRadiusPill)
                                    )
                                    .clickable { selectedType = typeKey }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) accentColor else TextTertiary,
                                    fontSize = 11.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = yearInput,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }
                            if (digits.length <= 4) yearInput = digits
                        },
                        placeholder = { Text("Year", color = TextTertiary, fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        shape = RoundedCornerShape(CornerRadiusChip),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = GlassHairline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = accentColor
                        ),
                        modifier = Modifier.width(76.dp)
                    )
                }
            }

            if (detectedImdbId != null) {
                Text(
                    text = "Locks IMDb ID $detectedImdbId specifically to ${file.name} via server custom override.",
                    color = AccentEmerald,
                    fontSize = 10.5.sp,
                    fontFamily = ModernSans
                )
            }

            AaxionButton(
                text = if (detectedImdbId != null) "Save Custom IMDb ID" else "Fetch Server Match",
                icon = if (detectedImdbId != null) Icons.Default.BookmarkAdded else Icons.Default.CloudDownload,
                onClick = {
                    executeServerMatchOrOverride(
                        context = context,
                        scope = scope,
                        query = queryInput,
                        detectedId = detectedImdbId,
                        year = yearInput,
                        type = selectedType,
                        rawPath = file.rawPath,
                        fileName = file.name,
                        queryKey = parsedMedia?.queryKey ?: "",
                        titleHint = parsedMedia?.cleanTitle,
                        onBusy = { isSubmitting = it },
                        onError = { requestError = it },
                        onSuccess = { item ->
                            onOmdbUpdated(item)
                            queryInput = ""
                        }
                    )
                },
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                isLoading = isSubmitting,
                enabled = queryInput.isNotBlank() && !isSubmitting && !isRefreshing,
                accentColor = if (detectedImdbId != null) AccentEmerald else accentColor,
                modifier = Modifier.fillMaxWidth()
            )

            if (requestError != null) {
                Text(
                    text = requestError!!,
                    color = if (requestError!!.contains("OMDB_API_KEY", ignoreCase = true)) AccentAmber else AaxionDanger,
                    fontSize = 11.sp,
                    fontFamily = ModernSans
                )
            }
        }
    }
}

private fun executeServerMatchOrOverride(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    query: String,
    detectedId: String?,
    year: String?,
    type: String,
    rawPath: String,
    fileName: String,
    queryKey: String,
    titleHint: String?,
    onBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onSuccess: (OmdbMediaItem) -> Unit
) {
    val trimmed = query.trim()
    if (trimmed.isBlank()) return

    onBusy(true)
    onError(null)

    scope.launch {
        val result = if (detectedId != null) {
            OmdbClient.fetchByImdbIdResult(
                context = context,
                imdbId = detectedId,
                rawPath = rawPath,
                fileName = fileName,
                titleHint = titleHint
            )
        } else {
            OmdbClient.fetchByCustomQueryResult(
                context = context,
                query = trimmed,
                year = year?.takeIf { it.isNotBlank() },
                isSeries = type == "series",
                rawPath = rawPath,
                queryKey = queryKey,
                fileName = fileName,
                explicitType = type
            )
        }
        onBusy(false)
        handleServerOutcome(
            result = result,
            onMatched = { item ->
                onSuccess(item)
                val label = if (item.isCustom) "Custom ID saved" else "Matched"
                AaxionToast.show(context, "$label: ${item.title} (${item.year})")
            },
            onError = onError
        )
    }
}

private fun handleServerOutcome(
    result: ServerImdbResult,
    onMatched: (OmdbMediaItem) -> Unit,
    onError: (String) -> Unit
) {
    when (result) {
        is ServerImdbResult.Success -> onMatched(result.item)
        is ServerImdbResult.NotFound -> onError("No match found on server — try refining title or enter an IMDb ID (tt...) override.")
        is ServerImdbResult.NotConfigured -> onError(result.message)
        is ServerImdbResult.AuthError -> onError(result.message)
        is ServerImdbResult.Failure -> onError(result.message)
    }
}
