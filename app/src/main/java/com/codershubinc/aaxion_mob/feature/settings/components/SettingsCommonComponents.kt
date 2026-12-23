package com.codershubinc.aaxion_mob.feature.settings.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Shared spacing and sizing tokens scoped to the Settings feature module.
 */
internal object SettingsSpacing {
    val ScreenHorizontal = 16.dp
    val ScreenVertical = 8.dp
    val SectionGap = 14.dp
    val RowHorizontal = 14.dp
    val RowVertical = 12.dp
    val RowCompactVertical = 10.dp
    val HeaderTopGap = 4.dp
    val HeaderBottomGap = 2.dp
    val ItemGap = 12.dp
    val CompactGap = 8.dp
    val MicroGap = 4.dp
    val BadgeSize = 34.dp
    val BadgeIconSize = 18.dp
    val SwatchSize = 34.dp
    val SmallActionSize = 30.dp
    val SmallActionIconSize = 15.dp
    val ChevronSize = 18.dp
    val HeaderButtonSize = 36.dp
    val HeaderIconSize = 18.dp
    val StatusDotSize = 6.dp
    val DividerIndent = 60.dp
    val DividerEdgeIndent = 14.dp
    val SwatchBorderThin = 0.75.dp
    val SwatchBorderSelected = 2.dp
    val BottomSpacer = 80.dp
}

internal fun copyTextToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
}

@Composable
internal fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        color = TextTertiary,
        fontSize = 11.5.sp,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(
            start = SettingsSpacing.MicroGap,
            top = SettingsSpacing.HeaderTopGap,
            bottom = SettingsSpacing.HeaderBottomGap
        )
    )
}

@Composable
internal fun SettingsStatusPill(
    text: String,
    color: Color,
    showDot: Boolean = false
) {
    val shape = RoundedCornerShape(CornerRadiusSmall)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.MicroGap + 1.dp),
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = SettingsSpacing.CompactGap, vertical = SettingsSpacing.MicroGap)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(SettingsSpacing.StatusDotSize)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = text,
            color = color,
            fontSize = 9.5.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    tint: Color,
    backgroundColor: Color = tint.copy(alpha = 0.12f)
) {
    Box(
        modifier = Modifier
            .size(SettingsSpacing.BadgeSize)
            .clip(RoundedCornerShape(CornerRadiusSmall))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(SettingsSpacing.BadgeIconSize)
        )
    }
}

@Composable
internal fun SettingsInfoActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    subtitleColor: Color = TextSecondary,
    subtitleFont: FontFamily = ModernSans,
    iconBackground: Color = iconTint.copy(alpha = 0.12f),
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val rowModifier = if (onClick != null) {
        Modifier.fillMaxWidth().clickable(onClick = onClick)
    } else {
        Modifier.fillMaxWidth()
    }

    Row(
        modifier = rowModifier.padding(
            horizontal = SettingsSpacing.RowHorizontal,
            vertical = SettingsSpacing.RowVertical
        ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            SettingsIconBadge(icon = icon, tint = iconTint, backgroundColor = iconBackground)
            Spacer(modifier = Modifier.width(SettingsSpacing.ItemGap))
            Column(verticalArrangement = Arrangement.spacedBy(SettingsSpacing.MicroGap / 2)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = subtitleColor,
                    fontSize = 11.sp,
                    fontFamily = subtitleFont,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(SettingsSpacing.CompactGap))
            trailing()
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: ImageVector? = null,
    iconTint: Color = accentColor
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SettingsSpacing.RowHorizontal,
                vertical = SettingsSpacing.RowCompactVertical
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (leadingIcon != null) {
                SettingsIconBadge(icon = leadingIcon, tint = iconTint)
                Spacer(modifier = Modifier.width(SettingsSpacing.ItemGap))
            }
            Column(
                modifier = Modifier.padding(end = SettingsSpacing.CompactGap),
                verticalArrangement = Arrangement.spacedBy(SettingsSpacing.MicroGap / 2)
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = ModernSans,
                    lineHeight = 14.sp
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = Surface2
            )
        )
    }
}
