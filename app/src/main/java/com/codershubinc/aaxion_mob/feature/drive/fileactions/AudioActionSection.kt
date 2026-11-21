package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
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

    // 1. Primary Action: Play in Audio Island
    InsetGlassDivider(startIndent = 14.dp)
    ModalActionItem(
        icon = Icons.Default.PlayArrow,
        title = "Play in Audio Island",
        subtitle = "Continuous background playback in Floating Island",
        accentColor = AccentEmerald,
        onClick = {
            onDismiss()
            MediaPlayerManager.getInstance(context).play(
                file = file,
                streamUrl = streamUrl,
                token = token,
                baseUrl = baseUrl
            )
        }
    )

    // 2. Secondary Action: Open in External Audio Player
    InsetGlassDivider(startIndent = 56.dp)
    ModalActionItem(
        icon = Icons.AutoMirrored.Filled.Launch,
        title = "Open in External Audio Player",
        subtitle = "Stream via external music app",
        accentColor = TextSecondary,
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
