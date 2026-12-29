package com.codershubinc.aaxion_mob.feature.music.immersive

import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.media.stats.SongKeyHelper
import com.codershubinc.aaxion_mob.core.model.ParsedEditorialTitle
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.music.ArtworkColorExtractor
import com.codershubinc.aaxion_mob.feature.music.ArtworkPaletteColors
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusHero
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicCardContainerBg
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary

/**
 * Rounded-square bounded artwork paired with a peeking grooved vinyl disc and orbital ring.
 */
@Composable
internal fun OrbitalVinylArtwork(
    artworkUrl: String?,
    contentDescription: String,
    artSize: Dp,
    primaryAccent: Color,
    isPlaying: Boolean,
    onPaletteExtracted: (ArtworkPaletteColors) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val requestPx = remember(artSize, density) { with(density) { artSize.roundToPx().coerceIn(220, 768) } }
    var imageFailed by remember(artworkUrl) { mutableStateOf(false) }

    val vinylOffset = artSize * 0.24f
    val containerWidth = artSize + vinylOffset

    Box(
        modifier = Modifier
            .width(containerWidth)
            .height(artSize),
        contentAlignment = Alignment.CenterStart
    ) {
        // Concentric Orbital Ring & Peeking Vinyl Disc (zero infinite animations)
        Canvas(
            modifier = Modifier
                .size(artSize)
                .align(Alignment.CenterEnd)
        ) {
            val radius = size.minDimension * 0.47f
            val center = this.center

            // Outer faint orbital track
            drawCircle(
                color = primaryAccent.copy(alpha = if (isPlaying) 0.28f else 0.14f),
                radius = radius * 1.04f,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // Vinyl disc base
            drawCircle(
                color = MusicCardContainerBg,
                radius = radius,
                center = center
            )

            // Concentric vinyl grooves
            val grooveRadii = floatArrayOf(0.88f, 0.76f, 0.64f, 0.52f)
            grooveRadii.forEach { factor ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = 1f)
                )
            }

            // Specular highlight arc across upper-right quadrant
            drawArc(
                color = Color.White.copy(alpha = 0.18f),
                startAngle = -52f,
                sweepAngle = 56f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.90f, center.y - radius * 0.90f),
                size = Size(radius * 1.80f, radius * 1.80f),
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )

            // Center label & spindle
            drawCircle(
                color = primaryAccent.copy(alpha = 0.40f),
                radius = radius * 0.22f,
                center = center
            )
            drawCircle(
                color = AaxionBg,
                radius = radius * 0.06f,
                center = center
            )
        }

        // Foreground Cover Artwork framed at canonical Immersive ratio
        val coverShape = RoundedCornerShape(CornerRadiusHero)
        Box(
            modifier = Modifier
                .width(artSize)
                .aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
                .shadow(
                    elevation = 20.dp,
                    shape = coverShape,
                    ambientColor = primaryAccent.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.85f)
                )
                .clip(coverShape)
                .background(MusicSpotlightDark)
                .border(1.dp, primaryAccent.copy(alpha = 0.42f), coverShape),
            contentAlignment = Alignment.Center
        ) {
            if (!artworkUrl.isNullOrBlank() && !imageFailed) {
                val request = remember(artworkUrl, requestPx) {
                    MusicArtworkCache.buildImageRequest(
                        context = context,
                        artworkUrl = artworkUrl,
                        sizePx = requestPx,
                        allowHardware = false
                    )
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    onSuccess = { state ->
                        MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(artworkUrl)
                        val bmp = (state.result.drawable as? BitmapDrawable)?.bitmap
                        if (bmp != null) {
                            onPaletteExtracted(
                                ArtworkColorExtractor.extractPalette(
                                    bitmap = bmp,
                                    cacheKey = artworkUrl
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_music_logo),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * Vertically rotated monospace rail (-90 deg with proper rotated layout bounds).
 */
@Composable
internal fun VerticalTechnicalSpecRail(
    specLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = specLabel,
        color = accentColor.copy(alpha = 0.80f),
        fontSize = 10.sp,
        fontFamily = JetBrainsMono,
        style = TextStyle(fontFeatureSettings = "tnum"),
        letterSpacing = 1.0.sp,
        maxLines = 1,
        modifier = modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    constraints.copy(minWidth = 0, minHeight = 0)
                )
                layout(placeable.height, placeable.width) {
                    placeable.placeWithLayer(
                        x = (placeable.height - placeable.width) / 2,
                        y = (placeable.width - placeable.height) / 2
                    ) {
                        rotationZ = -90f
                    }
                }
            }
    )
}

/**
 * Editorial title, artist/tag accent subtitle, and secondary album line.
 */
@Composable
internal fun EditorialTrackTypographyStack(
    editorial: ParsedEditorialTitle,
    primaryAccent: Color,
    isCentered: Boolean,
    rawArtist: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val alignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
    val primaryArtist = remember(rawArtist) {
        SongKeyHelper.splitArtists(rawArtist).firstOrNull().orEmpty()
    }
    val artistImageUrl = remember(primaryArtist) {
        if (primaryArtist.isBlank()) {
            null
        } else {
            AaxionUrlBuilder.buildArtistImageUrl(
                baseUrl = ServerHandler.getServerUri(),
                artistName = primaryArtist
            ).takeIf { it.isNotBlank() }
        }
    }
    var artistLoadFailed by remember(artistImageUrl) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = editorial.headline,
            color = TextPrimary,
            fontSize = if (isCentered) 22.sp else 26.sp,
            lineHeight = if (isCentered) 27.sp else 32.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (artistImageUrl != null && !artistLoadFailed) {
                val avatarReq = remember(artistImageUrl) {
                    MusicArtworkCache.buildImageRequest(
                        context = context,
                        artworkUrl = artistImageUrl,
                        sizePx = 96,
                        allowHardware = true
                    )
                }
                AsyncImage(
                    model = avatarReq,
                    contentDescription = primaryArtist,
                    contentScale = ContentScale.Crop,
                    onError = { artistLoadFailed = true },
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MusicCardContainerBg)
                        .border(0.8.dp, primaryAccent.copy(alpha = 0.45f), CircleShape)
                )
            }
            Text(
                text = editorial.subtitle,
                color = primaryAccent,
                fontSize = 14.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign
            )
        }

        Text(
            text = editorial.secondaryLine,
            color = MusicTextMuted,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )
    }
}
