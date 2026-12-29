package com.codershubinc.aaxion_mob.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary

/**
 * Dynamic icon + page brand suffix for the active navigation destination.
 */
data class AaxionPageBranding(
    @get:DrawableRes val iconRes: Int,
    val suffix: String? = null,
    val suffixColor: Color = TextSecondary
)

/**
 * Resolves the custom Aaxion brand icon and page suffix (`drive`, `music`, `hub`, etc.)
 * from the active navigation tab index (`0` = Home renders plain `AAXION`).
 */
fun resolveAaxionPageBranding(
    currentTab: Int,
    accentColor: Color
): AaxionPageBranding = when (currentTab) {
    1 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = "drive",
        suffixColor = accentColor
    )
    2 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_music_logo,
        suffix = "music",
        suffixColor = AccentEmerald
    )
    3 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = "hub",
        suffixColor = AccentViolet
    )
    4 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = "prefs",
        suffixColor = accentColor
    )
    5 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = "watch",
        suffixColor = AccentAmber
    )
    6 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = "about",
        suffixColor = TextSecondary
    )
    7 -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = "account",
        suffixColor = accentColor
    )
    else -> AaxionPageBranding(
        iconRes = R.drawable.aaxion_logo,
        suffix = null,
        suffixColor = accentColor
    )
}

/**
 * Renders `"AAXION"` in heavy geometric sans followed by an optional page-specific
 * suffix rendered in an editorial contrasting serif-italic font.
 */
@Composable
fun AaxionDynamicBrandWordmark(
    suffix: String? = null,
    suffixColor: Color = TextSecondary,
    primaryFontSize: TextUnit = 14.sp,
    suffixFontSize: TextUnit = 13.sp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = "AAXION",
            color = TextPrimary,
            fontSize = primaryFontSize,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp,
            maxLines = 1
        )
        if (!suffix.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = suffix,
                color = suffixColor,
                fontSize = suffixFontSize,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
