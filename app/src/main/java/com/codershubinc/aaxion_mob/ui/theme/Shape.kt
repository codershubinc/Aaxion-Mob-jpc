package com.codershubinc.aaxion_mob.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Strict flagship border-radius scale for uniform component corners
val CornerRadiusMicro = 2.dp        // Handle bars, progress lines, active edge markers
val CornerRadiusBar = 3.dp          // Compact horizontal progress tracks & micro badges
val CornerRadiusTiny = 4.dp         // Inline tags & skeleton shimmer lines
val CornerRadiusBadge = 5.dp        // Minimal codec / indicator pills
val CornerRadiusCompact = 6.dp      // Compact status badges & small icon chips
val CornerRadiusSmall = 8.dp        // Small filter badges & nested tiles
val CornerRadiusBadgeMedium = 9.dp  // Medium pill counters & status chips
val CornerRadiusChip = 10.dp        // Filter & Codec Chips (10dp)
val CornerRadiusPill = 12.dp        // Inner Pills & Interactive Action Buttons (12dp)
val CornerRadiusCardCompact = 14.dp // 3:4 Media Cards & Quick Mix Tiles (14dp)
val CornerRadiusMedium = 16.dp      // Medium containers & dialogs
val CornerRadiusHero = 18.dp        // Hero cover art & spotlight feature thumbs
val CornerRadiusCard = 20.dp        // Outer Cards & Bento Containers (20dp)
val CornerRadiusSearchPill = 22.dp  // Full-width 44dp Search Pill (22dp)
val CornerRadiusLarge = CornerRadiusCard
val CornerRadiusModal = 24.dp       // Modal & Bottom Sheet Surfaces
val CornerRadiusIsland = 26.dp      // Floating island & toast pills
val CornerRadiusSheetLarge = 28.dp  // Large expanded media sheets

val Shapes = Shapes(
    small = RoundedCornerShape(CornerRadiusPill),
    medium = RoundedCornerShape(CornerRadiusMedium),
    large = RoundedCornerShape(CornerRadiusCard)
)
