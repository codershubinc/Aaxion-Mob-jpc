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
internal fun AccountScopesSection(
    effScopes: List<String>,
    isAdmin: Boolean,
    catalog: List<ScopeInfoDto>,
    selectedReqScopes: Set<String>,
    onSelectedReqScopesChange: (Set<String>) -> Unit,
    reqReason: String,
    onReqReasonChange: (String) -> Unit,
    myRequests: List<PermissionRequestDto>,
    isMutating: Boolean,
    accentColor: Color,
    onSubmitRequest: () -> Unit,
    onCancelRequest: (PermissionRequestDto) -> Unit
) {
    SettingsSectionHeader("PERMISSIONS & SCOPES")
    InsetGroupedGlassCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(AccountSpacing.ItemGap)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                effScopes.forEach { s ->
                    SettingsStatusPill(
                        text = if (s == "*") "ALL (*)" else s,
                        color = AccentEmerald
                    )
                }
            }

            if (!isAdmin) {
                val requestable = catalog.filter { !it.adminOnly && it.scope !in effScopes }
                if (requestable.isNotEmpty()) {
                    InsetGlassDivider(startIndent = 0.dp)
                    Text(
                        text = "Request Additional Scopes",
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                    requestable.forEach { sc ->
                        val checked = sc.scope in selectedReqScopes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .clickable {
                                    onSelectedReqScopesChange(
                                        if (checked) selectedReqScopes - sc.scope else selectedReqScopes + sc.scope
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    onSelectedReqScopesChange(
                                        if (on) selectedReqScopes + sc.scope else selectedReqScopes - sc.scope
                                    )
                                },
                                colors = CheckboxDefaults.colors(checkedColor = accentColor, uncheckedColor = TextTertiary)
                            )
                            Column {
                                Text(sc.scope, color = TextPrimary, fontSize = 12.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold)
                                Text(sc.description, color = TextTertiary, fontSize = 11.sp, fontFamily = ModernSans)
                            }
                        }
                    }
                    AccountTextField(
                        value = reqReason,
                        onValueChange = onReqReasonChange,
                        label = "Reason (optional)",
                        accentColor = accentColor
                    )
                    AaxionButton(
                        text = "Request Admin Approval",
                        icon = Icons.Default.Shield,
                        onClick = onSubmitRequest,
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        enabled = !isMutating,
                        accentColor = accentColor
                    )
                }

                if (myRequests.isNotEmpty()) {
                    InsetGlassDivider(startIndent = 0.dp)
                    myRequests.forEach { r ->
                        val color = when (r.status) {
                            "approved" -> AccentEmerald
                            "rejected" -> AaxionDanger
                            else -> AccentAmber
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.requestedScopes.joinToString(", "), color = TextPrimary, fontSize = 11.5.sp, fontFamily = JetBrainsMono)
                                Text(
                                    "${formatAccountTime(r.createdAtMs)}${if (r.reviewNote.isNotBlank()) " · ${r.reviewNote}" else ""}",
                                    color = TextTertiary,
                                    fontSize = 10.5.sp,
                                    fontFamily = ModernSans
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SettingsStatusPill(r.status.uppercase(), color)
                                if (r.status == "pending") {
                                    AaxionIconButton(
                                        icon = Icons.Default.Close,
                                        contentDescription = "Cancel request",
                                        onClick = { onCancelRequest(r) },
                                        variant = AaxionButtonVariant.GHOST,
                                        size = 28.dp,
                                        iconSize = 15.dp,
                                        accentColor = accentColor,
                                        tintOverride = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
