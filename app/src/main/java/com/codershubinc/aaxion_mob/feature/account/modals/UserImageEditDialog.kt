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
internal fun UserImageEditDialog(
    title: String,
    subtitle: String,
    currentImageUrl: String,
    isCircular: Boolean,
    accentColor: Color,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onUploadUri: (Uri) -> Unit,
    onSaveUrl: (String) -> Unit,
    onDelete: () -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri)
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(AccountSpacing.MicroGap))
        Text(
            text = subtitle,
            color = TextSecondary,
            fontFamily = ModernSans,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(AccountSpacing.ItemGap))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCircular) 116.dp else 120.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewShape = if (isCircular) CircleShape else RoundedCornerShape(CornerRadiusMedium)
            Box(
                modifier = Modifier
                    .then(
                        if (isCircular) Modifier.size(104.dp)
                        else Modifier.fillMaxWidth().height(110.dp)
                    )
                    .clip(previewShape)
                    .background(Surface2)
                    .border(1.dp, GlassHairline, previewShape),
                contentAlignment = Alignment.Center
            ) {
                if (currentImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = currentImageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(AccountSpacing.ItemGap))

        AaxionButton(
            text = "Choose from Device",
            icon = Icons.Default.Upload,
            onClick = { picker.launch("image/*") },
            variant = AaxionButtonVariant.TONAL,
            size = AaxionButtonSize.SM,
            isLoading = isBusy,
            enabled = !isBusy,
            accentColor = accentColor,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(AccountSpacing.CompactGap))

        AccountTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = "Or paste image URL (https://...)",
            accentColor = accentColor,
            isMono = true
        )

        Spacer(modifier = Modifier.height(AccountSpacing.SectionGap))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentImageUrl.isNotBlank()) {
                AaxionButton(
                    text = "Remove",
                    icon = Icons.Default.Delete,
                    onClick = onDelete,
                    variant = AaxionButtonVariant.DANGER,
                    size = AaxionButtonSize.SM,
                    enabled = !isBusy,
                    accentColor = accentColor
                )
            } else {
                Spacer(modifier = Modifier.size(1.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AccountSpacing.CompactGap)) {
                AaxionButton(
                    text = "Close",
                    onClick = onDismiss,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
                AaxionButton(
                    text = "Use URL",
                    onClick = { onSaveUrl(urlInput.trim()) },
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.SM,
                    enabled = !isBusy && urlInput.trim().isNotBlank(),
                    accentColor = accentColor
                )
            }
        }
    }
}

