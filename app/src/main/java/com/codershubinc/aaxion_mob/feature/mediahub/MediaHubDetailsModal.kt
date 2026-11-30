package com.codershubinc.aaxion_mob.feature.mediahub

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Obsidian Glass details card modal displayed when tapping a movie or series in the Media Hub.
 */
@Composable
fun MediaHubDetailsModal(
    entry: WatchLibraryMediaEntry,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600
    val typeColor = if (entry.mediaType == DirectoryMediaType.SERIES) AccentViolet else AccentAmber

    val posterSource = remember(entry.posterUrl) {
        if (entry.hasPoster) {
            PosterCacheManager.getInstance(context).resolvePosterSource(entry.posterUrl)
        } else null
    }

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
                .background(Color.Black.copy(alpha = 0.85f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isTablet) 480.dp else 430.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InsetGroupedGlassCard(
                    accentHighlight = typeColor,
                    backgroundColor = Color(0xFF0D1117)
                ) {
                    // Header: Poster + Title + Badges
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(typeColor.copy(alpha = 0.14f), Color.Transparent)
                                )
                            )
                            .padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .width(86.dp)
                                .height(128.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Surface2)
                                .border(0.8.dp, typeColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (posterSource != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(posterSource)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .crossfade(true)
                                        .size(320)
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
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = entry.title,
                                    color = TextPrimary,
                                    fontSize = 17.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable(onClick = onDismiss),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val metaLine = buildString {
                                append(if (entry.mediaType == DirectoryMediaType.SERIES) "SERIES" else "MOVIE")
                                if (entry.year.isNotBlank()) append(" • ${entry.year}")
                                if (entry.runtime.isNotBlank() && !entry.runtime.equals("N/A", ignoreCase = true)) {
                                    append(" • ${entry.runtime}")
                                }
                            }
                            Text(
                                text = metaLine,
                                color = typeColor,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (entry.rating != null && entry.rating > 0.0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFFFFD700).copy(alpha = 0.16f))
                                            .border(0.6.dp, Color(0xFFFFD700).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "★ %.1f".format(entry.rating),
                                            color = Color(0xFFFFD700),
                                            fontSize = 10.5.sp,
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
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(statusColor.copy(alpha = 0.16f))
                                            .border(0.6.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = entry.formattedStatus,
                                            color = statusColor,
                                            fontSize = 10.5.sp,
                                            fontFamily = ModernSans,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            if (entry.mediaType == DirectoryMediaType.SERIES && (entry.season != null || entry.episode != null)) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val progText = buildString {
                                    append("Progress: ")
                                    entry.season?.let { append("S%02d".format(it)) }
                                    entry.episode?.let { append("E%02d".format(it)) }
                                    if (entry.totalSeasons != null) append(" • ${entry.totalSeasons} Seasons")
                                }
                                Text(
                                    text = progText,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }
                    }

                    // Genres row
                    if (entry.genres.isNotEmpty()) {
                        InsetGlassDivider(startIndent = 14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            entry.genres.forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CornerRadiusPill))
                                        .background(Surface2)
                                        .border(0.6.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        color = TextSecondary,
                                        fontSize = 10.5.sp,
                                        fontFamily = ModernSans
                                    )
                                }
                            }
                        }
                    }

                    // Overview / Synopsis
                    if (entry.overview.isNotBlank() && !entry.overview.equals("N/A", ignoreCase = true)) {
                        InsetGlassDivider(startIndent = 14.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "SYNOPSIS",
                                color = typeColor,
                                fontSize = 10.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = entry.overview,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = ModernSans,
                                lineHeight = 17.sp
                            )
                        }
                    }

                    // Metadata & Dates Footer
                    InsetGlassDivider(startIndent = 14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (entry.director.isNotBlank()) {
                            DetailMetaLine(label = "Director", value = entry.director)
                        }
                        if (entry.network.isNotBlank()) {
                            DetailMetaLine(label = "Network", value = entry.network)
                        }
                        if (entry.updatedAt.isNotBlank()) {
                            DetailMetaLine(label = "Last Modified", value = entry.updatedAt.take(19).replace("T", " "))
                        }
                        if (entry.createdAt.isNotBlank()) {
                            DetailMetaLine(label = "Added", value = entry.createdAt.take(19).replace("T", " "))
                        }
                        if (entry.imdbId.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        try {
                                            val url = "https://www.imdb.com/title/${entry.imdbId}/"
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        } catch (_: Exception) {
                                            AaxionToast.error("Unable to open IMDb")
                                        }
                                    }
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "IMDb: ${entry.imdbId}",
                                    color = AccentAmber,
                                    fontSize = 11.5.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Open IMDb", color = TextSecondary, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open IMDb",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                GlassButton(
                    text = "Close",
                    isPrimary = false,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DetailMetaLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = TextTertiary,
            fontSize = 11.sp,
            fontFamily = ModernSans
        )
        Text(
            text = value,
            color = TextSecondary,
            fontSize = 11.sp,
            fontFamily = JetBrainsMono
        )
    }
}
