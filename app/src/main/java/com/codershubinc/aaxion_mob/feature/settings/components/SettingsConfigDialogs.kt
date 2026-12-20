package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun OmdbApiKeyDialog(
    initialKey: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    var keyInput by remember { mutableStateOf(initialKey) }

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        Text(
            "OMDB API Key",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            fontFamily = ModernSans
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Used to automatically fetch high-res posters, IMDb ratings, and movie synopsis. You can get a free personal key at omdbapi.com/apikey.aspx",
            color = TextTertiary,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = keyInput,
            onValueChange = { keyInput = it },
            label = { Text("API Key", fontFamily = ModernSans) },
            singleLine = true,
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
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(
                text = "USE DEFAULT",
                onClick = {
                    val defKey = OmdbClient.DEFAULT_OMDB_KEY
                    OmdbClient.setApiKey(context, defKey)
                    onSaved(defKey)
                    onDismiss()
                    AaxionToast.show(context, "Reset to default OMDB key")
                },
                isPrimary = false,
                accentColor = accentColor,
                cornerRadius = CornerRadiusSmall
            )
            Spacer(modifier = Modifier.width(8.dp))
            GlassButton(
                text = "Save",
                onClick = {
                    val trimmed = keyInput.trim()
                    if (trimmed.isNotBlank()) {
                        OmdbClient.setApiKey(context, trimmed)
                        onSaved(trimmed)
                        onDismiss()
                        AaxionToast.show(context, "OMDB API Key updated")
                    } else {
                        AaxionToast.show(context, "Key cannot be empty")
                    }
                },
                accentColor = accentColor
            )
        }
    }
}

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

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        Text(
            "Watch Library Configuration",
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            fontFamily = ModernSans
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Configure your external Watch Library service endpoint and API authentication key for auto-scrobbling.",
            color = TextTertiary,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = { Text("Endpoint / Server URL", fontFamily = ModernSans) },
            singleLine = true,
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

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = keyInput,
            onValueChange = { keyInput = it },
            label = { Text("Watch Library API Key", fontFamily = ModernSans) },
            singleLine = true,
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

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassButton(
                    text = "DEFAULT URL",
                    onClick = { urlInput = ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL },
                    isPrimary = false,
                    accentColor = accentColor,
                    cornerRadius = CornerRadiusSmall
                )
                GlassButton(
                    text = "CLEAR KEY",
                    onClick = { keyInput = "" },
                    isPrimary = false,
                    accentColor = accentColor,
                    cornerRadius = CornerRadiusSmall
                )
            }

            GlassButton(
                text = "Save",
                onClick = {
                    val trimmedUrl = urlInput.trim()
                    val trimmedKey = keyInput.trim()
                    if (trimmedUrl.isBlank()) {
                        AaxionToast.show(context, "Endpoint URL cannot be empty")
                        return@GlassButton
                    }
                    WatchLibraryManager.setBaseUrl(context, trimmedUrl)
                    WatchLibraryManager.setApiKey(context, trimmedKey)
                    onSaved(trimmedUrl, trimmedKey)
                    onDismiss()
                    AaxionToast.show(context, "Watch Library settings saved")
                },
                accentColor = accentColor
            )
        }
    }
}
