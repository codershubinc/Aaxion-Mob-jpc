package com.codershubinc.aaxion_mob.feature.music.immersive

import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.codershubinc.aaxion_mob.core.model.ParsedEditorialTitle
import com.codershubinc.aaxion_mob.feature.music.ArtworkColorExtractor
import com.codershubinc.aaxion_mob.feature.music.ArtworkPaletteColors
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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
    val requestPx = remember(artSize, density) { with(density) { artSize.roundToPx().coerceIn(180, 512) } }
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
                color = Color(0xFF0A0C10),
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

        // Foreground Rounded-Square Cover Artwork
        val coverShape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier
                .size(artSize)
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
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(artworkUrl)
                        .size(requestPx)
                        .allowHardware(false)
                        .crossfade(false)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    onSuccess = { state ->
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
 * Editorial title, artist/tag accent subtitle, secondary album line, and tabular timestamp.
 */
@Composable
internal fun EditorialTrackTypographyStack(
    editorial: ParsedEditorialTitle,
    primaryAccent: Color,
    durationMs: Long,
    manager: MusicPlayerHandler,
    isCentered: Boolean,
    modifier: Modifier = Modifier
) {
    val alignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start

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

        Text(
            text = editorial.secondaryLine,
            color = MusicTextMuted,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )

        Spacer(modifier = Modifier.height(2.dp))

        LeafTimestampCounter(
            manager = manager,
            durationMs = durationMs
        )
    }
}

/**
 * Leaf composable collecting position ticks so surrounding UI stays un-recomposed.
 */
@Composable
private fun LeafTimestampCounter(
    manager: MusicPlayerHandler,
    durationMs: Long
) {
    val positionMs by remember(manager) {
        manager.state.map { it.currentPositionMs }.distinctUntilChanged()
    }.collectAsState(initial = 0L)

    Text(
        text = "${formatTimeMs(positionMs)} / ${formatTimeMs(durationMs)}",
        color = MusicTextSecondary,
        fontSize = 12.sp,
        fontFamily = JetBrainsMono,
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}
