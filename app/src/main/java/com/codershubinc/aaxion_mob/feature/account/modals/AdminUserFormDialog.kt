package com.codershubinc.aaxion_mob.feature.account.modals

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.core.model.AdminCreateUserRequest
import com.codershubinc.aaxion_mob.core.model.AdminUpdateUserRequest
import com.codershubinc.aaxion_mob.core.model.AdminUserSummaryDto
import com.codershubinc.aaxion_mob.core.model.PermissionRequestDto
import com.codershubinc.aaxion_mob.core.model.ScopeInfoDto
import com.codershubinc.aaxion_mob.core.model.UpdateMeRequest
import com.codershubinc.aaxion_mob.core.model.UserProfileDto
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import com.codershubinc.aaxion_mob.feature.account.AccountSpacing
import com.codershubinc.aaxion_mob.feature.account.AccountTextField
import com.codershubinc.aaxion_mob.feature.account.SelectablePill

@Composable
internal fun AdminUserFormDialog(
    editingUser: AdminUserSummaryDto?,
    catalog: List<ScopeInfoDto>,
    accentColor: Color,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onEditAvatar: ((AdminUserSummaryDto) -> Unit)? = null,
    onCreate: (AdminCreateUserRequest) -> Unit,
    onUpdate: (Long, AdminUpdateUserRequest) -> Unit
) {
    val isCreate = editingUser == null
    var username by remember(editingUser) { mutableStateOf(editingUser?.username.orEmpty()) }
    var displayName by remember(editingUser) { mutableStateOf(editingUser?.displayName.orEmpty()) }
    var email by remember(editingUser) { mutableStateOf(editingUser?.email.orEmpty()) }
    var bio by remember(editingUser) { mutableStateOf(editingUser?.bio.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var role by remember(editingUser) { mutableStateOf(editingUser?.role ?: "user") }
    var status by remember(editingUser) { mutableStateOf(editingUser?.status ?: "active") }
    var maxDevices by remember(editingUser) { mutableStateOf((editingUser?.maxDevices ?: 10).toString()) }
    var rootPath by remember(editingUser) { mutableStateOf(editingUser?.rootPath.orEmpty()) }
    var allowedPathsText by remember(editingUser) { mutableStateOf(editingUser?.allowedPaths?.joinToString("\n").orEmpty()) }
    var selectedScopes by remember(editingUser) {
        mutableStateOf(
            if (editingUser != null) editingUser.scopes.toSet()
            else setOf("READ_MEDIA", "READ_FILES", "READ_SHARE", "READ_STATS", "WRITE_STATS")
        )
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        Text(
            text = if (isCreate) "Create User" else "Edit @${editingUser?.username}",
            color = TextPrimary,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(AccountSpacing.CompactGap))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)
        ) {
            if (isCreate) {
                AccountTextField(username, { username = it }, "Username", accentColor, isMono = true)
            }
            AccountTextField(displayName, { displayName = it }, "Display Name", accentColor)
            AccountTextField(email, { email = it }, "Email", accentColor)
            AccountTextField(bio, { bio = it }, "Bio", accentColor)
            AccountTextField(
                value = password,
                onValueChange = { password = it },
                label = if (isCreate) "Password" else "Reset Password (optional)",
                accentColor = accentColor,
                isPassword = true
            )
            AccountTextField(rootPath, { rootPath = it }, "Root Path (blank = default)", accentColor, isMono = true)
            if (role != "admin") {
                AccountTextField(
                    value = allowedPathsText,
                    onValueChange = { allowedPathsText = it },
                    label = if (role == "guest") "Allowed Directories (required for guests)" else "Allowed Directories (one absolute path per line)",
                    accentColor = accentColor,
                    isMono = true,
                    singleLine = false
                )
                if (role == "guest") {
                    Text(
                        text = "Guests can only access directories listed above (no default system roots).",
                        color = TextTertiary,
                        fontSize = 10.5.sp,
                        fontFamily = ModernSans
                    )
                }
            }
            AccountTextField(maxDevices, { maxDevices = it.filter(Char::isDigit) }, "Max Devices (0 = unlimited)", accentColor, isMono = true)

            Text("ROLE", color = TextTertiary, fontSize = 10.5.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)) {
                listOf("user" to "USER", "guest" to "GUEST", "admin" to "ADMIN").forEach { (value, label) ->
                    val selected = role == value
                    val pillColor = when (value) {
                        "admin" -> AccentAmber
                        "guest" -> TextSecondary
                        else -> accentColor
                    }
                    SelectablePill(
                        label = label,
                        selected = selected,
                        color = pillColor,
                        onClick = {
                            role = value
                            if (isCreate && value == "guest") {
                                selectedScopes = setOf("READ_MEDIA", "READ_FILES")
                                if (maxDevices == "10") maxDevices = "3"
                            }
                        }
                    )
                }
            }

            Text("STATUS", color = TextTertiary, fontSize = 10.5.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)) {
                listOf("active" to AccentEmerald, "pending" to AccentAmber, "suspended" to AaxionDanger).forEach { (st, color) ->
                    SelectablePill(
                        label = st.uppercase(),
                        selected = status == st,
                        color = color,
                        onClick = { status = st }
                    )
                }
            }

            if (role != "admin") {
                Text("SCOPES", color = TextTertiary, fontSize = 10.5.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                catalog.filter { !it.adminOnly }.forEach { sc ->
                    val checked = sc.scope in selectedScopes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .clickable {
                                selectedScopes = if (checked) selectedScopes - sc.scope else selectedScopes + sc.scope
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on ->
                                selectedScopes = if (on) selectedScopes + sc.scope else selectedScopes - sc.scope
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = accentColor,
                                uncheckedColor = TextTertiary
                            )
                        )
                        Column {
                            Text(sc.scope, color = TextPrimary, fontSize = 12.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold)
                            Text(sc.description, color = TextTertiary, fontSize = 10.5.sp, fontFamily = ModernSans, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(AccountSpacing.ItemGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (editingUser != null && onEditAvatar != null) {
                AaxionButton(
                    text = "Avatar",
                    icon = Icons.Default.Image,
                    onClick = { onEditAvatar(editingUser) },
                    variant = AaxionButtonVariant.TONAL,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            } else {
                Spacer(modifier = Modifier.size(1.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)) {
                AaxionButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
                AaxionButton(
                    text = if (isCreate) "Create" else "Save",
                    onClick = {
                        val md = maxDevices.toIntOrNull() ?: when (role) {
                            "admin" -> 0
                            "guest" -> 3
                            else -> 10
                        }
                        val scopeList = if (role == "admin") listOf("*") else selectedScopes.toList()
                        val allowedPathsList = if (role == "admin") {
                            emptyList()
                        } else {
                            allowedPathsText.lines().map { it.trim() }.filter { it.isNotBlank() }
                        }
                        if (isCreate) {
                            onCreate(
                                AdminCreateUserRequest(
                                    username = username.trim(),
                                    password = password,
                                    displayName = displayName.trim(),
                                    email = email.trim(),
                                    bio = bio.trim(),
                                    role = role,
                                    status = status,
                                    scopes = scopeList,
                                    rootPath = rootPath.trim(),
                                    allowedPaths = allowedPathsList,
                                    maxDevices = md
                                )
                            )
                        } else {
                            onUpdate(
                                editingUser!!.id,
                                AdminUpdateUserRequest(
                                    displayName = displayName.trim(),
                                    email = email.trim(),
                                    bio = bio.trim(),
                                    role = role,
                                    status = status,
                                    isActive = status == "active",
                                    scopes = scopeList,
                                    rootPath = rootPath.trim(),
                                    allowedPaths = allowedPathsList,
                                    maxDevices = md,
                                    newPassword = password.takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    },
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.SM,
                    isLoading = isSaving,
                    enabled = !isSaving && (!isCreate || (username.trim().isNotBlank() && password.isNotBlank())),
                    accentColor = accentColor
                )
            }
        }
    }
}

