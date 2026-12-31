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
internal fun AdminReviewRequestDialog(
    req: PermissionRequestDto,
    approve: Boolean,
    accentColor: Color,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (approvedScopes: List<String>, reviewNote: String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = if (approve) AccentEmerald else AaxionDanger
    ) {
        Text(
            text = if (approve) "Approve Request" else "Reject Request",
            color = TextPrimary,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(AccountSpacing.MicroGap))
        Text(
            text = "${req.displayName.ifBlank { req.username }} • ${req.requestedScopes.joinToString(", ")}",
            color = TextSecondary,
            fontFamily = JetBrainsMono,
            fontSize = 11.5.sp
        )
        if (req.reason.isNotBlank()) {
            Spacer(modifier = Modifier.height(AccountSpacing.MicroGap))
            Text(
                text = "Reason: ${req.reason}",
                color = TextTertiary,
                fontFamily = ModernSans,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.height(AccountSpacing.ItemGap))
        AccountTextField(
            value = note,
            onValueChange = { note = it },
            label = "Review Note (optional)",
            accentColor = accentColor
        )
        Spacer(modifier = Modifier.height(AccountSpacing.SectionGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap, Alignment.End)
        ) {
            AaxionButton(
                text = "Cancel",
                onClick = onDismiss,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor
            )
            AaxionButton(
                text = if (approve) "Approve" else "Reject",
                onClick = { onConfirm(req.requestedScopes, note.trim()) },
                variant = if (approve) AaxionButtonVariant.PRIMARY else AaxionButtonVariant.DANGER,
                size = AaxionButtonSize.SM,
                isLoading = isSaving,
                enabled = !isSaving,
                accentColor = if (approve) AccentEmerald else AaxionDanger
            )
        }
    }
}

