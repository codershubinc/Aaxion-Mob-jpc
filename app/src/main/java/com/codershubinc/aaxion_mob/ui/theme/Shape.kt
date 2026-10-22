package com.codershubinc.aaxion_mob.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Strict flagship border-radius scale for uniform component corners
val CornerRadiusSmall = 8.dp
val CornerRadiusPill = 12.dp       // Inner Pills & Interactive Action Buttons (12px)
val CornerRadiusMedium = 16.dp
val CornerRadiusCard = 20.dp       // Outer Cards & Bento Containers (20px)
val CornerRadiusLarge = CornerRadiusCard
val CornerRadiusModal = 24.dp      // Modal & Bottom Sheet Surfaces

val Shapes = Shapes(
    small = RoundedCornerShape(CornerRadiusPill),
    medium = RoundedCornerShape(CornerRadiusMedium),
    large = RoundedCornerShape(CornerRadiusCard)
)
