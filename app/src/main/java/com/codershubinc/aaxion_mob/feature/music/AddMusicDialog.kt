package com.codershubinc.aaxion_mob.feature.music

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

private val SHARED_URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

/**
 * Extracts the first HTTP(S) URL from shared text (e.g., YouTube Music share sheet payloads).
 */
internal fun extractSharedMusicUrl(rawText: String?): String? {
    val text = rawText?.trim().orEmpty()
    if (text.isEmpty()) return null
    val rawMatch = SHARED_URL_REGEX.find(text)?.value ?: return null
    return rawMatch.trimEnd('.', ',', ';', ')', ']', '"', '\'')
        .takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
}

@Composable
fun AddMusicDialog(
    isAdding: Boolean,
    statusMessage: String?,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    initialUrl: String = ""
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White
    var urlText by remember(initialUrl) { mutableStateOf(initialUrl) }

    GlassDialog(
        onDismissRequest = {
            if (!isAdding) onDismiss()
        },
        accentHighlight = accentColor,
        properties = DialogProperties(
            dismissOnBackPress = !isAdding,
            dismissOnClickOutside = !isAdding
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.aaxion_music_logo),
                            contentDescription = "Aaxion Music",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(CornerRadiusChip))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Add to Music Library",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "YouTube Video or Playlist",
                                color = TextTertiary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (!isAdding) {
                        AaxionIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Close",
                            onClick = onDismiss,
                            variant = AaxionButtonVariant.SECONDARY,
                            size = 28.dp,
                            iconSize = 14.dp,
                            cornerRadius = CornerRadiusSmall,
                            accentColor = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Paste a YouTube link below. The server will download high quality audio, embed official tags & album artwork, and add it to your library.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // URL Input Field with Paste & Clear actions
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    enabled = !isAdding,
                    placeholder = {
                        Text(
                            text = "https://www.youtube.com/watch?v=...",
                            color = TextTertiary,
                            fontSize = 12.5.sp
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (urlText.isNotEmpty() && !isAdding) {
                                IconButton(onClick = { urlText = "" }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                                    if (!clip.isNullOrBlank()) {
                                        urlText = clip.trim()
                                    }
                                },
                                enabled = !isAdding,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = "Paste",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                    },
                    shape = RoundedCornerShape(CornerRadiusCardCompact),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = GlassHairline,
                        focusedContainerColor = Surface2,
                        unfocusedContainerColor = Surface2,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = accentColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (statusMessage != null || isAdding) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .background(accentColor.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAdding) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = statusMessage ?: "Downloading track from YouTube...",
                            color = accentColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isAdding) {
                        AaxionButton(
                            text = "Cancel",
                            onClick = onDismiss,
                            variant = AaxionButtonVariant.SECONDARY,
                            size = AaxionButtonSize.SM,
                            accentColor = accentColor
                        )
                    }

                    AaxionButton(
                        text = if (isAdding) "Adding..." else "Download & Add",
                        onClick = {
                            val trimmed = urlText.trim()
                            if (trimmed.isNotEmpty()) {
                                onAdd(trimmed)
                            }
                        },
                        icon = Icons.Default.Download,
                        variant = AaxionButtonVariant.PRIMARY,
                        size = AaxionButtonSize.SM,
                        isLoading = isAdding,
                        enabled = urlText.isNotBlank() && !isAdding,
                        accentColor = accentColor
                    )
                }
            }
        }
    }
