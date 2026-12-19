package com.codershubinc.aaxion_mob.feature.music

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
fun MusicEmptyState(
    currentPath: String = "",
    onAddTrackFromYouTube: (() -> Unit)? = null,
    onNavigateToMusicFolder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            // Glowing custom music logo badge
            val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White

    Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(CornerRadiusSearchPill))
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accentColor.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSearchPill)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_music_logo),
                    contentDescription = "Aaxion Music",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(CornerRadiusSearchPill))
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Your Music Library is Empty",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Add YouTube songs or playlists directly to your server library, or stream audio files from your drive folders.",
                color = TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (onAddTrackFromYouTube != null) {
                // Primary Add Song Button
                val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White

    Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(accentColor)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(CornerRadiusPill))
                        .clickable(onClick = onAddTrackFromYouTube)
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = onAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add Song from YouTube",
                            color = onAccentColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (onNavigateToMusicFolder != null) {
                Spacer(modifier = Modifier.height(10.dp))
                // Secondary shortcut to browse drive folder
                val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White

    Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(GlassSurfaceMedium)
                        .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill))
                        .clickable(onClick = onNavigateToMusicFolder)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Browse Drive Files",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
