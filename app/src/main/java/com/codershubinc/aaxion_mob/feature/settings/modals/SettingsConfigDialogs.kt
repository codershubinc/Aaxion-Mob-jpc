package com.codershubinc.aaxion_mob.feature.settings.modals

import com.codershubinc.aaxion_mob.feature.settings.components.SettingsSpacing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun WatchLibraryConfigDialog(
    initialUrl: String,
    initialApiKey: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSaved: (url: String, apiKey: String) -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf(initialUrl) }
    var keyInput by remember { mutableStateOf(initialApiKey) }
    val fieldShape = RoundedCornerShape(CornerRadiusPill)

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        Text(
            text = "Watch Library Configuration",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            fontFamily = ModernSans
        )
        Spacer(modifier = Modifier.height(SettingsSpacing.CompactGap))
        Text(
            text = "Configure your Watch Library endpoint and API key for auto-scrobbling.",
            color = TextTertiary,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))

        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = { Text("Endpoint / Server URL", fontFamily = ModernSans) },
            singleLine = true,
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = HairlineBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = accentColor,
                unfocusedLabelColor = TextTertiary
            )
        )

        Spacer(modifier = Modifier.height(SettingsSpacing.ItemGap))

        OutlinedTextField(
            value = keyInput,
            onValueChange = { keyInput = it },
            label = { Text("Watch Library API Key", fontFamily = ModernSans) },
            singleLine = true,
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = HairlineBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = accentColor,
                unfocusedLabelColor = TextTertiary
            )
        )

        Spacer(modifier = Modifier.height(SettingsSpacing.ScreenHorizontal))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.CompactGap)) {
                AaxionButton(
                    text = "Default",
                    onClick = { urlInput = ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL },
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
                AaxionButton(
                    text = "Clear Key",
                    onClick = { keyInput = "" },
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }

            AaxionButton(
                text = "Save",
                onClick = {
                    val trimmedUrl = urlInput.trim()
                    val trimmedKey = keyInput.trim()
                    if (trimmedUrl.isBlank()) {
                        AaxionToast.show(context, "Endpoint URL cannot be empty")
                        return@AaxionButton
                    }
                    WatchLibraryManager.setBaseUrl(context, trimmedUrl)
                    WatchLibraryManager.setApiKey(context, trimmedKey)
                    onSaved(trimmedUrl, trimmedKey)
                    onDismiss()
                    AaxionToast.show(context, "Watch Library settings saved")
                },
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor
            )
        }
    }
}
