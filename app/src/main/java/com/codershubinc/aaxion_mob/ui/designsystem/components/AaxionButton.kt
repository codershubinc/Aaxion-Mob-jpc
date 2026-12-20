package com.codershubinc.aaxion_mob.ui.designsystem.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AaxionSuccess
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.MediaScrimBase
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Unified button visual variants matching the Aaxion Obsidian Flagship Design System
 * (similar to shadcn / Next.js `<Button variant="..." />`).
 */
enum class AaxionButtonVariant {
    /** Solid vertical-gradient accent fill for primary CTAs (Save, Connect, Commit). */
    PRIMARY,

    /** Elevated glass dark surface (`Surface2` -> `Surface1`) with subtle specular rim. */
    SECONDARY,

    /** Translucent accent-tinted surface (`accent @ 0.16f`) for top-bar chips & active actions. */
    TONAL,

    /** Transparent button with subtle ripple for low-emphasis inline actions. */
    GHOST,

    /** Destructive action styled with [AaxionDanger]. */
    DANGER,

    /** Positive/confirmed action styled with [AaxionSuccess]. */
    SUCCESS
}

/**
 * Standardized button sizes keeping touch targets, radii, typography, and icons consistent.
 */
enum class AaxionButtonSize(
    val height: Dp,
    val cornerRadius: Dp,
    val fontSize: TextUnit,
    val iconSize: Dp,
    val horizontalPadding: Dp
) {
    SM(
        height = 34.dp,
        cornerRadius = CornerRadiusChip,
        fontSize = 12.sp,
        iconSize = 15.dp,
        horizontalPadding = 10.dp
    ),
    MD(
        height = 40.dp,
        cornerRadius = CornerRadiusPill,
        fontSize = 13.sp,
        iconSize = 17.dp,
        horizontalPadding = 16.dp
    ),
    LG(
        height = 46.dp,
        cornerRadius = CornerRadiusPill,
        fontSize = 14.sp,
        iconSize = 18.dp,
        horizontalPadding = 20.dp
    )
}

/**
 * Single reusable text/icon button component for the entire AaxionMob app.
 * Automatically tracks [LocalAccentColor.current] unless explicitly overridden (e.g., for semantic states).
 */
@Composable
fun AaxionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AaxionButtonVariant = AaxionButtonVariant.PRIMARY,
    size: AaxionButtonSize = AaxionButtonSize.MD,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    fullWidth: Boolean = false,
    cornerRadius: Dp = size.cornerRadius,
    contentPadding: PaddingValues = PaddingValues(horizontal = size.horizontalPadding),
    accentColor: Color = LocalAccentColor.current,
    contentColorOverride: Color? = null
) {
    val effectiveVariant = if (active && variant == AaxionButtonVariant.SECONDARY) {
        AaxionButtonVariant.TONAL
    } else {
        variant
    }
    val style = resolveButtonStyle(
        variant = effectiveVariant,
        enabled = enabled,
        accentColor = accentColor,
        contentColorOverride = contentColorOverride
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "aaxion_btn_press"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val baseMod = modifier
        .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
        .defaultMinSize(minHeight = size.height)
        .height(size.height)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .background(style.background)
        .then(
            if (style.border != null) {
                Modifier.border(width = 1.dp, brush = style.border, shape = shape)
            } else {
                Modifier
            }
        )
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = style.rippleColor),
            enabled = enabled && !isLoading,
            onClick = onClick
        )
        .padding(contentPadding)

    Box(
        modifier = baseMod,
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size((size.iconSize - 1.dp).coerceAtLeast(13.dp)),
                color = style.contentColor,
                strokeWidth = 2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = style.contentColor,
                        modifier = Modifier.size(size.iconSize)
                    )
                    if (text.isNotEmpty()) Spacer(modifier = Modifier.width(5.dp))
                }
                if (text.isNotEmpty()) {
                    Text(
                        text = text,
                        color = style.contentColor,
                        fontSize = size.fontSize,
                        fontFamily = ModernSans,
                        fontWeight = if (effectiveVariant == AaxionButtonVariant.PRIMARY || effectiveVariant == AaxionButtonVariant.TONAL) {
                            FontWeight.Bold
                        } else {
                            FontWeight.SemiBold
                        },
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailingIcon != null) {
                    if (text.isNotEmpty()) Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = style.contentColor,
                        modifier = Modifier.size(size.iconSize)
                    )
                }
            }
        }
    }
}

/**
 * Single reusable square/rounded-pill icon button matching [AaxionButton]'s variants and spring feedback.
 */
@Composable
fun AaxionIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AaxionButtonVariant = AaxionButtonVariant.SECONDARY,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    cornerRadius: Dp = if (size <= 34.dp) CornerRadiusChip else CornerRadiusPill,
    accentColor: Color = LocalAccentColor.current,
    tintOverride: Color? = null
) {
    val effectiveVariant = if (active && variant == AaxionButtonVariant.SECONDARY) {
        AaxionButtonVariant.TONAL
    } else {
        variant
    }
    val style = resolveButtonStyle(
        variant = effectiveVariant,
        enabled = enabled,
        accentColor = accentColor,
        contentColorOverride = tintOverride
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "aaxion_icon_btn_press"
    )

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(style.background)
            .then(
                if (style.border != null) {
                    Modifier.border(width = 1.dp, brush = style.border, shape = shape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = style.rippleColor),
                enabled = enabled && !isLoading,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size((iconSize - 2.dp).coerceAtLeast(13.dp)),
                color = if (effectiveVariant == AaxionButtonVariant.PRIMARY) Color.White else accentColor,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = style.contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private data class ResolvedButtonStyle(
    val background: Brush,
    val border: Brush?,
    val contentColor: Color,
    val rippleColor: Color
)

private fun resolveButtonStyle(
    variant: AaxionButtonVariant,
    enabled: Boolean,
    accentColor: Color,
    contentColorOverride: Color?
): ResolvedButtonStyle {
    val bg: Brush
    val border: Brush?
    val defaultContent: Color
    val ripple: Color

    when (variant) {
        AaxionButtonVariant.PRIMARY -> {
            bg = Brush.verticalGradient(
                if (enabled) listOf(accentColor, accentColor.copy(alpha = 0.85f))
                else listOf(accentColor.copy(alpha = 0.35f), accentColor.copy(alpha = 0.25f))
            )
            border = GlassBrushes.specularBorder(Color.White.copy(alpha = if (enabled) 0.35f else 0.15f))
            defaultContent = if (enabled) Color.White else Color.White.copy(alpha = 0.5f)
            ripple = Color.White
        }

        AaxionButtonVariant.SECONDARY -> {
            bg = Brush.verticalGradient(
                if (enabled) listOf(Surface2, Surface1)
                else listOf(Surface1.copy(alpha = 0.5f), MediaScrimBase.copy(alpha = 0.5f))
            )
            border = GlassBrushes.specularBorder(if (enabled) accentColor.copy(alpha = 0.30f) else null)
            defaultContent = if (enabled) TextPrimary else TextTertiary
            ripple = accentColor
        }

        AaxionButtonVariant.TONAL -> {
            val fillAlpha = if (enabled) 0.16f else 0.08f
            bg = Brush.verticalGradient(listOf(accentColor.copy(alpha = fillAlpha), accentColor.copy(alpha = fillAlpha)))
            border = GlassBrushes.specularBorder(accentColor.copy(alpha = if (enabled) 0.45f else 0.20f))
            defaultContent = if (enabled) accentColor else accentColor.copy(alpha = 0.45f)
            ripple = accentColor
        }

        AaxionButtonVariant.GHOST -> {
            bg = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            border = null
            defaultContent = if (enabled) TextSecondary else TextTertiary
            ripple = accentColor
        }

        AaxionButtonVariant.DANGER -> {
            val fillAlpha = if (enabled) 0.16f else 0.08f
            bg = Brush.verticalGradient(listOf(AaxionDanger.copy(alpha = fillAlpha), AaxionDanger.copy(alpha = fillAlpha)))
            border = GlassBrushes.specularBorder(AaxionDanger.copy(alpha = if (enabled) 0.45f else 0.20f))
            defaultContent = if (enabled) AaxionDanger else AaxionDanger.copy(alpha = 0.45f)
            ripple = AaxionDanger
        }

        AaxionButtonVariant.SUCCESS -> {
            val fillAlpha = if (enabled) 0.16f else 0.08f
            bg = Brush.verticalGradient(listOf(AaxionSuccess.copy(alpha = fillAlpha), AaxionSuccess.copy(alpha = fillAlpha)))
            border = GlassBrushes.specularBorder(AaxionSuccess.copy(alpha = if (enabled) 0.45f else 0.20f))
            defaultContent = if (enabled) AaxionSuccess else AaxionSuccess.copy(alpha = 0.45f)
            ripple = AaxionSuccess
        }
    }

    return ResolvedButtonStyle(
        background = bg,
        border = border,
        contentColor = contentColorOverride ?: defaultContent,
        rippleColor = ripple
    )
}
