package com.codershubinc.aaxion_mob.feature.account.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.core.model.AccessibleDirsResponse
import com.codershubinc.aaxion_mob.core.model.AdminUserSummaryDto
import com.codershubinc.aaxion_mob.core.model.NotificationDto
import com.codershubinc.aaxion_mob.core.model.PermissionRequestDto
import com.codershubinc.aaxion_mob.core.model.ScopeInfoDto
import com.codershubinc.aaxion_mob.core.model.UserDeviceDto
import com.codershubinc.aaxion_mob.core.model.UserProfileDto
import com.codershubinc.aaxion_mob.core.model.UserSessionDto
import com.codershubinc.aaxion_mob.feature.account.AccountSpacing
import com.codershubinc.aaxion_mob.feature.account.AccountTextField
import com.codershubinc.aaxion_mob.feature.account.formatAccountTime
import com.codershubinc.aaxion_mob.feature.account.resolveUserMediaUrl
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsIconBadge
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsSectionHeader
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsStatusPill
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountProfileSection(
    profile: UserProfileDto,
    avatarFullUrl: String,
    artworkFullUrl: String,
    isAdmin: Boolean,
    accentColor: Color,
    onEditProfile: () -> Unit,
    onEditAvatar: () -> Unit,
    onEditArtwork: () -> Unit
) {
    InsetGroupedGlassCard(cornerRadius = CornerRadiusCard) {
        if (artworkFullUrl.isNotBlank()) {
            AsyncImage(
                model = artworkFullUrl,
                contentDescription = "Cover artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AccountSpacing.BannerHeight)
            )
        }
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(AccountSpacing.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AccountSpacing.ItemGap)
            ) {
                Box(
                    modifier = Modifier
                        .size(AccountSpacing.AvatarHeroSize)
                        .clickable { onEditAvatar() }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Surface2)
                            .border(1.5.dp, accentColor.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarFullUrl.isNotBlank()) {
                            AsyncImage(
                                model = avatarFullUrl,
                                contentDescription = profile.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (profile.displayName.ifBlank { profile.username }).take(1).uppercase(),
                                color = TextPrimary,
                                fontSize = 24.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Change avatar",
                            tint = TextPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = profile.displayName.ifBlank { profile.username },
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${profile.username}${if (profile.email.isNotBlank()) " · ${profile.email}" else ""}",
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsStatusPill(
                            text = profile.role.uppercase(),
                            color = if (isAdmin) AccentAmber else accentColor
                        )
                        SettingsStatusPill(
                            text = profile.status.uppercase(),
                            color = if (profile.isActive) AccentEmerald else AaxionDanger
                        )
                    }
                }
            }

            if (profile.bio.isNotBlank()) {
                Text(
                    text = profile.bio,
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    fontFamily = ModernSans
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap),
                verticalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)
            ) {
                AaxionButton(
                    text = "Edit Profile",
                    icon = Icons.Default.Edit,
                    onClick = onEditProfile,
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
                AaxionButton(
                    text = "Avatar",
                    icon = Icons.Default.CameraAlt,
                    onClick = onEditAvatar,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
                AaxionButton(
                    text = "Cover Art",
                    icon = Icons.Default.Image,
                    onClick = onEditArtwork,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
        }
    }
}
