package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary

@Composable
fun AudioActionSection(
    file: FileItem,
    streamUrl: String,
    token: String,
    baseUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    // Card 1: Audio Playback
    ActionSectionCard {
        ModalActionItem(
            icon = Icons.Default.PlayArrow,
            title = "Play in Audio Island",
            subtitle = "Continuous background playback in Floating Island",
            accentColor = AccentEmerald,
            isPrimaryHighlight = true,
            onClick = {
                onDismiss()
                MusicPlayerHandler.getInstance(context).playAudioFile(
                    file = file,
                    streamUrl = streamUrl,
                    token = token,
                    baseUrl = baseUrl
                )
            }
        )

        ActionCardDivider(startIndent = 56.dp)
        ModalActionItem(
            icon = Icons.AutoMirrored.Filled.Launch,
            title = "Open in External Audio Player",
            subtitle = "Stream via external music app",
            accentColor = ActionNeutralIconTint,
            onClick = {
                onDismiss()
                IntentUtils.launchStreamIntent(
                    context = context,
                    streamUrl = streamUrl,
                    isVideo = false,
                    title = file.name
                )
            }
        )
    }
}
