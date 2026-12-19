package com.codershubinc.aaxion_mob.feature.mediahub

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaEntry
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Full-bleed glassmorphic popup modal matching the expanded card style:
 * 20dp rounded corners, warm amber glow border, 1.04x spring-scaled poster,
 * 78% gradient scrim, and frosted tag chips.
 */
@Composable
fun MediaHubDetailsModal(
    entry: WatchLibraryMediaEntry,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600
    val isSeries = entry.mediaType == DirectoryMediaType.SERIES

    val posterSource = remember(entry.posterUrl) {
        if (entry.hasPoster) {
            PosterCacheManager.getInstance(context).resolvePosterSource(entry.posterUrl)
        } else null
    }

    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val modalScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "modal_scale"
    )
    val posterScale by animateFloatAsState(
        targetValue = if (appeared) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "modal_poster_scale"
    )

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
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            val cardShape = RoundedCornerShape(CornerRadiusCard)
            Surface(
                modifier = Modifier
                    .widthIn(min = 290.dp, max = if (isTablet) 440.dp else 360.dp)
                    .fillMaxWidth(0.90f)
                    .heightIn(min = 430.dp, max = 560.dp)
                    .graphicsLayer {
                        scaleX = modalScale
                        scaleY = modalScale
                    }
                    .clip(cardShape)
                    .border(1.dp, AccentAmber.copy(alpha = 0.45f), cardShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                color = MediaPosterBg,
                shadowElevation = 24.dp,
                shape = cardShape
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 1. Full-Bleed Artwork scaled subtly (1.04x)
                    if (posterSource != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(posterSource)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .crossfade(true)
                                .size(480)
                                .build(),
                            contentDescription = entry.title,
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    scaleX = posterScale
                                    scaleY = posterScale
                                },
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = if (isSeries) Icons.Default.LiveTv else Icons.Default.Movie,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.Center)
                        )
                    }

                    // 2. Top-Left Close (✕) Button (10dp inset)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // 3. Top-Right Type Badge (12dp inset)
                    val badgeShape = RoundedCornerShape(CornerRadiusCompact)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(badgeShape)
                            .then(
                                if (isSeries) {
                                    Modifier.background(AccentAmber)
                                } else {
                                    Modifier
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), badgeShape)
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 3.5.dp)
                    ) {
                        Text(
                            text = if (isSeries) "SERIES" else "MOVIE",
                            color = if (isSeries) Color.Black else Color.White,
                            fontSize = 10.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        )
                    }

                    // 4. Bottom Dark Frosted Scrim (~78% height, transparent to #080A0F)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.78f)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MediaScrimBase.copy(alpha = 0.75f),
                                        MediaScrimBase.copy(alpha = 0.95f),
                                        MediaScrimBase
                                    )
                                )
                            )
                    )

                    // 5. Revealed Content Overlay (14dp inset)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Amber metadata row
                        val metaText = buildString {
                            if (isSeries) {
                                if (entry.season != null) append("S${entry.season}")
                                if (entry.episode != null) {
                                    if (isNotEmpty()) append(" • ")
                                    val epStr = "E%02d".format(entry.episode)
                                    if (entry.totalEpisodes != null) append("$epStr/${entry.totalEpisodes}") else append(epStr)
                                }
                                if (isEmpty()) {
                                    if (entry.year.isNotBlank()) append(entry.year) else append("Series")
                                }
                            } else {
                                append(entry.year.ifBlank { "Movie" })
                            }
                        }
                        val hasRating = entry.rating != null && entry.rating > 0.0

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MediaRatingGold)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = metaText,
                                color = MediaRatingGold,
                                fontSize = 11.5.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (hasRating) {
                                Text(
                                    text = " • ★ %.1f".format(entry.rating),
                                    color = TextSlateLight,
                                    fontSize = 11.5.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Full untruncated title
                        Text(
                            text = entry.title,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 18.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.85f),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 4f
                                )
                            )
                        )

                        // Concise 2-3 line synopsis
                        if (entry.overview.isNotBlank() && !entry.overview.equals("N/A", ignoreCase = true)) {
                            Text(
                                text = entry.overview,
                                color = TextSlateLight,
                                fontSize = 12.sp,
                                fontFamily = ModernSans,
                                lineHeight = 17.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Small dark frosted genre / runtime tag chips
                        val tags = buildList {
                            if (entry.runtime.isNotBlank() && !entry.runtime.equals("N/A", ignoreCase = true)) {
                                add(entry.runtime)
                            }
                            addAll(entry.genres.take(4))
                        }
                        if (tags.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tags.forEach { tag ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(CornerRadiusSmall))
                                            .background(Color.Black.copy(alpha = 0.55f))
                                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(CornerRadiusSmall))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            color = TextSlateLight,
                                            fontSize = 10.5.sp,
                                            fontFamily = ModernSans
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
}
