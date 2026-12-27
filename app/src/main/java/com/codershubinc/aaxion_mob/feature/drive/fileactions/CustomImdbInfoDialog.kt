package com.codershubinc.aaxion_mob.feature.drive.fileactions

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.network.ServerImdbResult
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBadge
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.ImdbGold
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
 * Obsidian-themed modal form for authoring custom IMDb metadata and previewing the poster URL
 * live before saving via POST /api/v1/imdb/cache/custom.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomImdbInfoDialog(
    file: FileItem,
    cachedOmdb: OmdbMediaItem?,
    parsedMedia: ParsedMediaInfo?,
    isSeriesDefault: Boolean,
    onSaved: (OmdbMediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current

    val initialItem = cachedOmdb?.takeIf { !it.isNotFound }
    var titleInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.title ?: parsedMedia?.cleanTitle ?: file.name.substringBeforeLast('.'))
    }
    var yearInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.year ?: parsedMedia?.year.orEmpty())
    }
    var typeInput by remember(file.rawPath) {
        mutableStateOf(
            OmdbClient.normalizeServerType(initialItem?.type)
                ?: if (isSeriesDefault || parsedMedia?.isSeries == true) "series" else "movie"
        )
    }
    var posterUrlInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.posterUrl?.takeIf { it.isNotBlank() && it != "N/A" && it != "NOT_FOUND" }.orEmpty())
    }
    var imdbIdInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }.orEmpty())
    }
    var ratingInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.rating?.takeIf { it != "N/A" }.orEmpty())
    }
    var runtimeInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.runtime?.takeIf { it != "N/A" }.orEmpty())
    }
    var genreInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.genre?.takeIf { it != "N/A" }.orEmpty())
    }
    var directorInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.director?.takeIf { it != "N/A" }.orEmpty())
    }
    var actorsInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.actors?.takeIf { it != "N/A" }.orEmpty())
    }
    var plotInput by remember(file.rawPath) {
        mutableStateOf(initialItem?.plot?.takeIf { it != "N/A" }.orEmpty())
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val trimmedPoster = posterUrlInput.trim()
    val isPosterSchemeValid = OmdbClient.isValidPosterUrlInput(trimmedPoster)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        unfocusedBorderColor = GlassHairline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = accentColor
    )

    GlassDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = "Custom IMDb Info",
        accentHighlight = accentColor,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 16.dp),
        dismissButton = {
            AaxionButton(
                text = "Cancel",
                variant = AaxionButtonVariant.GHOST,
                size = AaxionButtonSize.SM,
                enabled = !isSaving,
                onClick = onDismiss
            )
        },
        confirmButton = {
            AaxionButton(
                text = if (isSaving) "Saving..." else "Save Info",
                icon = Icons.Default.BookmarkAdded,
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                isLoading = isSaving,
                enabled = titleInput.isNotBlank() && isPosterSchemeValid && !isSaving,
                accentColor = accentColor,
                onClick = {
                    isSaving = true
                    errorMessage = null
                    scope.launch {
                        val res = OmdbClient.saveCustomManualMetadataResult(
                            context = context,
                            fileName = file.name,
                            rawPath = file.rawPath,
                            title = titleInput,
                            year = yearInput,
                            type = typeInput,
                            posterUrl = posterUrlInput,
                            imdbId = imdbIdInput,
                            rating = ratingInput,
                            runtime = runtimeInput,
                            genre = genreInput,
                            director = directorInput,
                            actors = actorsInput,
                            plot = plotInput
                        )
                        isSaving = false
                        when (res) {
                            is ServerImdbResult.Success -> {
                                onSaved(res.item)
                                AaxionToast.show(context, "Saved custom info: ${res.item.title}")
                                onDismiss()
                            }
                            else -> {
                                errorMessage = res.errorMessageOrNull ?: "Failed to save custom IMDb info"
                            }
                        }
                    }
                }
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = file.name,
                color = TextTertiary,
                fontSize = 10.5.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Live Poster URL Image Preview + Metadata Snapshot Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CornerRadiusMedium))
                    .background(Surface2.copy(alpha = 0.72f))
                    .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusMedium))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 78.dp, height = 114.dp)
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(Surface1)
                        .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusChip)),
                    contentAlignment = Alignment.Center
                ) {
                    if (trimmedPoster.isBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(22.dp))
                            Text("NO POSTER", color = TextTertiary, fontSize = 8.5.sp, fontFamily = JetBrainsMono)
                        }
                    } else if (!isPosterSchemeValid) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.BrokenImage, contentDescription = null, tint = AaxionDanger, modifier = Modifier.size(22.dp))
                            Text("BAD URL", color = AaxionDanger, fontSize = 8.5.sp, fontFamily = JetBrainsMono)
                        }
                    } else {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(trimmedPoster)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Poster Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when (painter.state) {
                                is AsyncImagePainter.State.Loading -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            color = accentColor,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                is AsyncImagePainter.State.Error -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Default.BrokenImage, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(20.dp))
                                        Text("LOAD ERR", color = AccentAmber, fontSize = 8.5.sp, fontFamily = JetBrainsMono)
                                    }
                                }
                                else -> SubcomposeAsyncImageContent()
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = titleInput.trim().ifBlank { "Untitled Media" },
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaSummary = listOfNotNull(
                        yearInput.trim().takeIf { it.isNotBlank() },
                        typeInput.uppercase(),
                        runtimeInput.trim().takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    Text(
                        text = metaSummary,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (ratingInput.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusBadge))
                                    .background(ImdbGold.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "★ ${ratingInput.trim()}",
                                    color = ImdbGold,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (imdbIdInput.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusBadge))
                                    .background(AccentEmerald.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = imdbIdInput.trim().lowercase(),
                                    color = AccentEmerald,
                                    fontSize = 9.5.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }
                    }
                    if (genreInput.isNotBlank()) {
                        Text(
                            text = genreInput.trim(),
                            color = TextTertiary,
                            fontSize = 10.5.sp,
                            fontFamily = ModernSans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Poster URL Input with live preview & paste/clear actions
            OutlinedTextField(
                value = posterUrlInput,
                onValueChange = {
                    posterUrlInput = it
                    errorMessage = null
                },
                label = { Text("Poster Image URL", fontSize = 11.sp) },
                placeholder = { Text("https://.../poster.jpg", color = TextTertiary, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = accentColor, modifier = Modifier.size(17.dp)) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (posterUrlInput.isBlank()) {
                            IconButton(onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotBlank()) posterUrlInput = pasted
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste Poster URL", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            IconButton(onClick = { posterUrlInput = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear Poster URL", tint = TextTertiary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                },
                isError = !isPosterSchemeValid,
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusChip),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            if (!isPosterSchemeValid) {
                Text(
                    text = "Enter a valid http:// or https:// image URL",
                    color = AaxionDanger,
                    fontSize = 10.5.sp,
                    fontFamily = ModernSans
                )
            }

            // Title (required)
            OutlinedTextField(
                value = titleInput,
                onValueChange = {
                    titleInput = it
                    errorMessage = null
                },
                label = { Text("Title *", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusChip),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Type selector chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("movie" to "Movie", "series" to "Series", "episode" to "Episode").forEach { (key, label) ->
                    val selected = typeInput == key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(if (selected) accentColor.copy(alpha = 0.2f) else Surface2)
                            .border(
                                0.8.dp,
                                if (selected) accentColor.copy(alpha = 0.6f) else HairlineBorder,
                                RoundedCornerShape(CornerRadiusPill)
                            )
                            .clickable { typeInput = key }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) accentColor else TextSecondary,
                            fontSize = 11.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Year + Rating
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { v -> yearInput = v.filter { it.isDigit() }.take(4) },
                    label = { Text("Year", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(CornerRadiusChip),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = ratingInput,
                    onValueChange = { v -> if (v.length <= 4) ratingInput = v },
                    label = { Text("IMDb Rating", fontSize = 11.sp) },
                    placeholder = { Text("8.5", color = TextTertiary, fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(CornerRadiusChip),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            // Runtime + IMDb ID
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = runtimeInput,
                    onValueChange = { runtimeInput = it },
                    label = { Text("Runtime", fontSize = 11.sp) },
                    placeholder = { Text("148 min", color = TextTertiary, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadiusChip),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = imdbIdInput,
                    onValueChange = { imdbIdInput = it },
                    label = { Text("IMDb ID (optional)", fontSize = 11.sp) },
                    placeholder = { Text("tt0816692", color = TextTertiary, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadiusChip),
                    colors = fieldColors,
                    textStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp),
                    modifier = Modifier.weight(1.2f)
                )
            }

            OutlinedTextField(
                value = genreInput,
                onValueChange = { genreInput = it },
                label = { Text("Genre", fontSize = 11.sp) },
                placeholder = { Text("Action, Drama, Sci-Fi", color = TextTertiary, fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusChip),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = directorInput,
                onValueChange = { directorInput = it },
                label = { Text("Director", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusChip),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = actorsInput,
                onValueChange = { actorsInput = it },
                label = { Text("Cast / Actors", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusChip),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = plotInput,
                onValueChange = { plotInput = it },
                label = { Text("Plot / Synopsis", fontSize = 11.sp) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(CornerRadiusChip),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = AaxionDanger,
                    fontSize = 11.sp,
                    fontFamily = ModernSans
                )
            }
        }
    }
}
