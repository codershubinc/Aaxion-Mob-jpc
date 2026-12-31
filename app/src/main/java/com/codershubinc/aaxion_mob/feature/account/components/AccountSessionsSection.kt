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
internal fun AccountSessionsSection(
    sessions: List<UserSessionDto>,
    expanded: Boolean,
    accentColor: Color,
    onToggleExpanded: () -> Unit,
    onRevokeOtherSessions: () -> Unit,
    onRevokeSession: (UserSessionDto) -> Unit
) {
    val activeSessCount = sessions.count { it.isActive }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadiusSmall))
            .clickable { onToggleExpanded() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsSectionHeader("ACTIVE SESSIONS ($activeSessCount/${sessions.size})")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (expanded && sessions.any { it.isActive && !it.isCurrent }) {
                AaxionButton(
                    text = "Sign Out Others",
                    onClick = onRevokeOtherSessions,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse sessions" else "Expand sessions",
                tint = TextSecondary
            )
        }
    }
    AnimatedVisibility(visible = expanded) {
        InsetGroupedGlassCard {
            if (sessions.isEmpty()) {
                Text(
                    "No sessions found.",
                    color = TextTertiary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                sessions.forEachIndexed { idx, s ->
                    if (idx > 0) InsetGlassDivider(startIndent = AccountSpacing.DividerIndent)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                            SettingsIconBadge(
                                icon = Icons.Default.Security,
                                tint = if (s.isActive) AccentEmerald else AaxionDanger
                            )
                            Spacer(modifier = Modifier.width(AccountSpacing.ItemGap))
                            Column {
                                Text(
                                    text = "${s.deviceName.ifBlank { s.clientType.ifBlank { "Session" } }}${if (s.isCurrent) " (Current)" else ""}",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${s.ipAddress.ifBlank { "—" }} · ${s.platform.ifBlank { "client" }} · ${formatAccountTime(s.lastSeenMs)}",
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
                                text = if (s.isActive) "ACTIVE" else s.revokedReason.ifBlank { "REVOKED" }.uppercase(),
                                color = if (s.isActive) AccentEmerald else AaxionDanger
                            )
                            if (s.isActive && !s.isCurrent) {
                                AaxionIconButton(
                                    icon = Icons.Default.Close,
                                    contentDescription = "Revoke session",
                                    onClick = { onRevokeSession(s) },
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
    }
}
