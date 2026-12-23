package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Shared layout spacing and sizing tokens scoped to Network Manager composables.
 */
internal object NetworkSpacing {
    val ScreenHorizontal = 16.dp
    val ScreenVertical = 12.dp
    val SectionGap = 12.dp
    val CardPadding = 14.dp
    val ItemGap = 8.dp
    val CompactGap = 6.dp
    val MicroGap = 4.dp
    val RowPaddingHorizontal = 10.dp
    val RowPaddingVertical = 9.dp
    val PillPaddingHorizontal = 8.dp
    val PillPaddingVertical = 5.dp
    val BadgePaddingHorizontal = 7.dp
    val BadgePaddingVertical = 3.dp
    val TopBarButtonSize = 36.dp
    val TopBarIconSize = 18.dp
    val CompactActionSize = 30.dp
    val CompactIconSize = 15.dp
    val StatusDotSize = 6.dp
    val InputHeight = 42.dp
    val BorderStandard = 0.75.dp
    val BorderEmphasis = 1.dp
}

internal fun formatRouteDisplayName(
    interfaceName: String,
    interfaceType: String,
    fallbackHost: String = ""
): String {
    val cleanType = interfaceType.trim().lowercase()
    val cleanIface = interfaceName.trim()
    if (cleanType == "tunnel") return "Fallback Tunnel"

    val formattedType = when {
        cleanType == "ethernet" -> "Ethernet"
        cleanType.startsWith("wifi:") -> {
            val band = cleanType.removePrefix("wifi:").uppercase()
                .replace("GHZ", "GHz")
            "Wi-Fi ($band)"
        }
        cleanType == "wifi" -> "Wi-Fi"
        cleanType.isNotBlank() -> interfaceType.trim().replaceFirstChar { it.uppercase() }
        else -> ""
    }

    return listOfNotNull(
        cleanIface.takeIf { it.isNotBlank() && it != "lan" },
        formattedType.takeIf { it.isNotBlank() }
    ).joinToString(" • ").ifBlank { fallbackHost.ifBlank { "LAN Endpoint" } }
}

internal fun routeDisplayIcon(interfaceType: String, isActive: Boolean): ImageVector {
    val cleanType = interfaceType.trim().lowercase()
    return when {
        isActive -> Icons.Default.Check
        cleanType == "tunnel" -> Icons.Default.Public
        cleanType == "ethernet" -> Icons.Default.Cable
        cleanType.startsWith("wifi") -> Icons.Default.Wifi
        else -> Icons.Default.Dns
    }
}

@Composable
internal fun NetworkTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Box(
        modifier = modifier
            .height(NetworkSpacing.InputHeight)
            .clip(shape)
            .background(Surface2)
            .border(NetworkSpacing.BorderEmphasis, GlassHairline, shape)
            .padding(horizontal = NetworkSpacing.CardPadding),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = TextTertiary,
                style = MonoSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = TextPrimary,
                fontSize = 12.sp,
                fontFamily = JetBrainsMono
            ),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun NetworkTagBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(CornerRadiusSmall)
    val base = modifier
        .clip(shape)
        .background(color.copy(alpha = 0.14f))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(
            horizontal = NetworkSpacing.BadgePaddingHorizontal,
            vertical = NetworkSpacing.BadgePaddingVertical
        )
    Row(
        modifier = base,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.MicroGap)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(NetworkSpacing.StatusDotSize)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = text,
            color = color,
            fontFamily = JetBrainsMono,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun MetadataPillColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusSmall)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Surface2.copy(alpha = 0.65f))
            .border(NetworkSpacing.BorderStandard, GlassHairline, shape)
            .padding(
                horizontal = NetworkSpacing.PillPaddingHorizontal,
                vertical = NetworkSpacing.PillPaddingVertical
            ),
        verticalArrangement = Arrangement.spacedBy(NetworkSpacing.MicroGap / 2)
    ) {
        Text(
            text = label,
            color = TextTertiary,
            fontFamily = ModernSans,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = TextPrimary,
            fontFamily = JetBrainsMono,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis
        )
    }
}

@Composable
internal fun EndpointItemRow(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    icon: ImageVector,
    isActive: Boolean,
    accent: Color,
    trailingSecondary: (@Composable () -> Unit)? = null,
    trailingPrimary: @Composable () -> Unit
) {
    val rowBg by animateColorAsState(
        targetValue = if (isActive) AccentEmerald.copy(alpha = 0.08f) else Surface2.copy(alpha = 0.7f),
        animationSpec = tween(200),
        label = "endpoint_row_bg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (isActive) AccentEmerald.copy(alpha = 0.45f) else GlassHairline,
        animationSpec = tween(200),
        label = "endpoint_row_border"
    )
    val shape = RoundedCornerShape(CornerRadiusPill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg)
            .border(
                width = if (isActive) NetworkSpacing.BorderEmphasis else NetworkSpacing.BorderStandard,
                color = rowBorder,
                shape = shape
            )
            .padding(
                horizontal = NetworkSpacing.RowPaddingHorizontal,
                vertical = NetworkSpacing.RowPaddingVertical
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) AccentEmerald else accent.copy(alpha = 0.85f).takeIf { icon == Icons.Default.Public } ?: TextSecondary,
            modifier = Modifier.size(NetworkSpacing.CompactIconSize)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(NetworkSpacing.MicroGap / 2)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                NetworkTagBadge(text = badge, color = badgeColor)
            }
            Text(
                text = subtitle,
                color = TextSecondary,
                style = MonoSmall,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        }
        if (trailingSecondary != null) {
            trailingSecondary()
        }
        trailingPrimary()
    }
}
