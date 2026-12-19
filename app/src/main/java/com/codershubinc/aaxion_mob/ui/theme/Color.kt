package com.codershubinc.aaxion_mob.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =========================================================================
// Aaxion Obsidian Flagship Design System - AMOLED Palette
// =========================================================================

// AMOLED True Black Canvas
val AaxionBg = Color(0xFF000000)

// Elevated Surface Hierarchy
val Surface1 = Color(0xFF0A0D12) // Cards & Primary Containers
val Surface2 = Color(0xFF121721) // Interactive & Nested Pills
val Surface3 = Color(0xFF121721).copy(alpha = 0.88f) // Modals, Action Sheets, Floating Nav
val SurfaceSheetSolid = Color(0xFF0F141C) // Solid backdrop for sheets (92% opacity)
val SurfaceModalOled = Color(0xFF0D1017) // Deep OLED modal container surface
val MiniPlayerBg = Color(0xFF0E1014)     // Floating mini-player pill surface
val MusicSpotlightDark = Color(0xFF121417) // Music spotlight & filter pill dark fill
val MusicQuickCardBg = Color(0xFF0E1013)   // Quick Mix secondary dark glass card fill
val MusicCardContainerBg = Color(0xFF0B0D10) // Track card dark hybrid container
val MusicSplitTrayBg = Color(0xFF0C0E12)   // Dark metadata tray & split card background
val MediaPosterBg = Color(0xFF131722)      // Poster & artwork placeholder container
val MediaScrimBase = Color(0xFF080A0F)     // Deep vignette gradient base for media cards
val MediaCardScrim = Color(0xFF090912)     // Deep recent-media scrim tint
val ViewerSurfaceDark = Color(0xFF0D1117)  // Document & viewer sheet dark container
val VideoHudBg = Color(0xFF0E121B)         // Video player overlay HUD surface

// Backwards compatibility surface aliases
val GlassSurfaceLow = Surface1
val GlassSurfaceMedium = Surface2
val GlassSurfaceHigh = Color(0xFF181F2C)
val AaxionSurfaceLevel1 = Surface1
val AaxionSurfaceLevel2 = Surface2
val AaxionCardBg = Surface1
val AaxionCardBgHover = Surface2
val AaxionSurface = AaxionBg
val AaxionSurfaceVariant = Surface1
val AaxionSurfaceHigh = Surface2

// Hairline Borders & Overlays
val GlassHairline = Color.White.copy(alpha = 0.07f) // Subtle 1px hairline border
val HairlineBorder = GlassHairline
val AaxionBorder = Color.White.copy(alpha = 0.07f)
val AaxionBorderLight = Color.White.copy(alpha = 0.14f)
val GlassSurfaceTint = Color.White.copy(alpha = 0.04f) // Inset glass section card fill
val GlassTonalFill = Color.White.copy(alpha = 0.07f) // Tonal button & neutral icon badge fill
val GlassTonalBorder = Color.White.copy(alpha = 0.10f) // Tonal button border
val GlassDividerSubtle = Color.White.copy(alpha = 0.06f) // Subtle internal card divider
val MusicSearchFill = Color.White.copy(alpha = 0.06f) // Music search bar translucent fill
val MusicCardBorder = Color.White.copy(alpha = 0.08f) // Music card & inactive chip hairline
val MusicBorderSubtle = Color.White.copy(alpha = 0.10f) // Music search & focus outline
val MiniPlayerBorder = Color.White.copy(alpha = 0.12f) // Mini-player pill crisp outline
val MusicTextMuted = Color.White.copy(alpha = 0.55f)
val MusicTextSecondary = Color.White.copy(alpha = 0.60f)
val AaxionBorderNeon = Color(0xFF3B82F6).copy(alpha = 0.35f)
val ScrimDark = Color(0xFF000000).copy(alpha = 0.75f) // Dark scrim overlay

// Semantic Accent Colors
val AccentPrimary = Color(0xFF3B82F6) // Electric Blue (Primary / System / Files)
val AccentEmerald = Color(0xFF10B981) // Emerald (Audio / Music / Healthy State)
val AccentAmber = Color(0xFFF59E0B)   // Amber Orange (External USB / Movies / Warning)
val AccentViolet = Color(0xFF8B5CF6)  // Violet (Series / Metadata / System Volumes)

// Aliases for Existing Callers
val AaxionPrimary = AccentPrimary
val AaxionAccentDesaturated = AccentPrimary.copy(alpha = 0.15f)
val StreamerOrange = AccentAmber
val StreamerGreen = AccentEmerald
val StreamerPurple = AccentViolet
val StreamerPink = Color(0xFFEC4899)

// System Feedback Tokens
val AaxionSuccess = AccentEmerald
val AaxionWarning = AccentAmber
val AaxionDanger = Color(0xFFEF4444)
val ImdbGold = Color(0xFFF5C518)
val MediaRatingGold = Color(0xFFFBBF24)
val BadgePurpleText = Color(0xFFD4BFFF)
val InfoBlueSoft = Color(0xFF90CAF9)
val SuccessGreenSoft = Color(0xFF81C784)
val ToastWarmCoral = Color(0xFFFF8A65)

// Text Hierarchy (Clean slate/cool gray high readability)
val TextPrimary = Color(0xFFFFFFFF)
val TextSlateLight = Color(0xFFCBD5E1) // Neutral metadata & utility icon tint
val TextSecondary = Color(0xFF94A3B8)
val TextTertiary = Color(0xFF64748B)
val TextMuted = Color(0xFF334155)

// Backward-compatibility aliases
val AaxionCyan = AccentPrimary
val AaxionPrimaryDark = AccentPrimary
val AaxionElectricBlue = AccentPrimary
val AaxionIndigo = AccentPrimary
val AaxionViolet = AccentViolet

/**
 * Flagship Refined Brushes for surface fills and specular hairline borders
 */
object GlassBrushes {
    fun glassSurface(accent: Color = Color.Transparent, isHighlighted: Boolean = false): Brush {
        val startColor = if (isHighlighted && accent != Color.Transparent) {
            accent.copy(alpha = 0.12f)
        } else {
            Surface1
        }
        val endColor = Color(0xFF06080B)
        return Brush.verticalGradient(
            colors = listOf(startColor, endColor)
        )
    }

    fun elevatedPopupSurface(accent: Color = Color.Transparent): Brush {
        val startColor = if (accent != Color.Transparent) {
            accent.copy(alpha = 0.10f)
        } else {
            Surface2
        }
        val endColor = Surface1
        return Brush.verticalGradient(
            colors = listOf(startColor, endColor)
        )
    }

    fun specularBorder(accent: Color? = null): Brush {
        val topHighlight = if (accent != null && accent != Color.Transparent) {
            accent.copy(alpha = 0.40f)
        } else {
            Color.White.copy(alpha = 0.12f)
        }
        val bottomEdge = Color.White.copy(alpha = 0.04f)
        return Brush.verticalGradient(
            colors = listOf(topHighlight, bottomEdge)
        )
    }

    fun modalTopLitBorder(): Brush {
        return Brush.verticalGradient(
            colors = listOf(AaxionBorderLight, Color.White.copy(alpha = 0.04f))
        )
    }
}
