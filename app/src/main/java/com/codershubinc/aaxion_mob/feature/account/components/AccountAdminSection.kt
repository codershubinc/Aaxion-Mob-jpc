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

@Composable
internal fun AccountAdminSection(
    currentUserId: Long,
    adminRequests: List<PermissionRequestDto>,
    adminUsers: List<AdminUserSummaryDto>,
    resolvedUri: String,
    effectiveToken: String,
    accentColor: Color,
    onReviewRequest: (PermissionRequestDto, Boolean) -> Unit,
    onCreateUser: () -> Unit,
    onEditUser: (AdminUserSummaryDto) -> Unit,
    onDeleteUser: (AdminUserSummaryDto) -> Unit
) {
    val pendingReqs = adminRequests.filter { it.status == "pending" }
    if (pendingReqs.isNotEmpty()) {
        SettingsSectionHeader("ADMIN · APPROVALS (${pendingReqs.size})")
        InsetGroupedGlassCard {
            pendingReqs.forEachIndexed { idx, r ->
                if (idx > 0) InsetGlassDivider(startIndent = 14.dp)
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)
                ) {
                    Text(
                        text = "${r.displayName.ifBlank { r.username }} (@${r.username})",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Requested: ${r.requestedScopes.joinToString(", ")}${if (r.reason.isNotBlank()) " — ${r.reason}" else ""}",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)) {
                        AaxionButton(
                            text = "Approve",
                            icon = Icons.Default.Check,
                            onClick = { onReviewRequest(r, true) },
                            variant = AaxionButtonVariant.PRIMARY,
                            size = AaxionButtonSize.SM,
                            accentColor = AccentEmerald
                        )
                        AaxionButton(
                            text = "Reject",
                            icon = Icons.Default.Close,
                            onClick = { onReviewRequest(r, false) },
                            variant = AaxionButtonVariant.DANGER,
                            size = AaxionButtonSize.SM,
                            accentColor = AaxionDanger
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsSectionHeader("USERS (${adminUsers.size})")
        AaxionButton(
            text = "New User",
            icon = Icons.Default.Add,
            onClick = onCreateUser,
            variant = AaxionButtonVariant.PRIMARY,
            size = AaxionButtonSize.SM,
            accentColor = accentColor
        )
    }
    InsetGroupedGlassCard {
        adminUsers.forEachIndexed { idx, u ->
            if (idx > 0) InsetGlassDivider(startIndent = AccountSpacing.DividerIndent)
            val uAvatarUrl = resolveUserMediaUrl(resolvedUri, u.avatarUrl, effectiveToken)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditUser(u) }
                    .padding(
                        horizontal = AccountSpacing.RowHorizontal,
                        vertical = AccountSpacing.RowVertical
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(AccountSpacing.AvatarListSize)
                            .clip(CircleShape)
                            .background(Surface2)
                            .border(0.75.dp, GlassHairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uAvatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = uAvatarUrl,
                                contentDescription = u.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.Person, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(AccountSpacing.ItemGap))
                    Column {
                        Text(
                            text = u.displayName.ifBlank { u.username },
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val dirNote = when {
                            u.role == "admin" -> "all dirs"
                            u.rootPath.isNotBlank() || u.allowedPaths.isNotEmpty() -> {
                                val cnt = u.allowedPaths.size + if (u.rootPath.isNotBlank()) 1 else 0
                                "$cnt dir(s)"
                            }
                            u.role == "guest" -> "no dirs"
                            else -> "default dirs"
                        }
                        Text(
                            text = "@${u.username} · ${u.deviceCount} dev · ${u.activeSessions} sess · $dirNote · ${u.playCount} plays",
                            color = TextTertiary,
                            fontSize = 10.5.sp,
                            fontFamily = JetBrainsMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SettingsStatusPill(
                        text = if (u.isActive) u.role.uppercase() else u.status.uppercase(),
                        color = when {
                            !u.isActive -> AaxionDanger
                            u.role == "admin" -> AccentAmber
                            u.role == "guest" -> TextSecondary
                            else -> accentColor
                        }
                    )
                    if (u.id != currentUserId) {
                        AaxionIconButton(
                            icon = Icons.Default.Delete,
                            contentDescription = "Delete user",
                            onClick = { onDeleteUser(u) },
                            variant = AaxionButtonVariant.GHOST,
                            size = 30.dp,
                            iconSize = 15.dp,
                            accentColor = AaxionDanger,
                            tintOverride = AaxionDanger
                        )
                    }
                }
            }
        }
    }
}
