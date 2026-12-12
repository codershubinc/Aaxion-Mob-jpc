package com.codershubinc.aaxion_mob.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Strict flagship border-radius scale for uniform component corners
val CornerRadiusSmall = 8.dp
val CornerRadiusChip = 10.dp        // Filter & Codec Chips (10dp)
val CornerRadiusPill = 12.dp       // Inner Pills & Interactive Action Buttons (12px)
val CornerRadiusCardCompact = 14.dp // 3:4 Media Cards & Quick Mix Tiles (14dp)
val CornerRadiusMedium = 16.dp
val CornerRadiusCard = 20.dp       // Outer Cards & Bento Containers (20px)
val CornerRadiusSearchPill = 22.dp // Full-width 44dp Search Pill (22dp)
val CornerRadiusLarge = CornerRadiusCard
val CornerRadiusModal = 24.dp      // Modal & Bottom Sheet Surfaces

val Shapes = Shapes(
    small = RoundedCornerShape(CornerRadiusPill),
    medium = RoundedCornerShape(CornerRadiusMedium),
    large = RoundedCornerShape(CornerRadiusCard)
)
