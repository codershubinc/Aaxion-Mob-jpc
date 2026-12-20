package com.codershubinc.aaxion_mob.feature.music.immersive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.media.LyricsWindow
import com.codershubinc.aaxion_mob.core.media.MusicSubtitleParser
import com.codershubinc.aaxion_mob.core.media.SubtitleCue
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicSubtitlesUiState
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Pure Apple Music-style 3-line typography lyrics view (`previous 1 (inactive)`,
 * `current (active)`, `next 1 (inactive)`) rendered directly over the stage background
 * with zero cards, boxes, or colored highlight containers.
 */
@Composable
internal fun ImmersiveInlineLyricsStrip(
    subsState: MusicSubtitlesUiState,
    manager: MusicPlayerHandler? = null,
    positionMsOverride: Long? = null,
    isCentered: Boolean,
    onRetry: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalAlign = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(86.dp),
        contentAlignment = if (isCentered) Alignment.Center else Alignment.CenterStart
    ) {
        when (subsState) {
            is MusicSubtitlesUiState.Idle,
            is MusicSubtitlesUiState.Loading -> {
                val tryingAuto = (subsState as? MusicSubtitlesUiState.Loading)?.tryingAutoCaptions == true
                Text(
                    text = if (tryingAuto) "Loading auto-captions..." else "Loading lyrics...",
                    color = Color.White.copy(alpha = 0.36f),
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is MusicSubtitlesUiState.NotFound -> {
                val label = if (subsState.canTryAutoCaptions) {
                    "No lyrics • Tap to try auto-captions"
                } else {
                    subsState.message
                }
                Text(
                    text = label,
                    color = Color.White.copy(alpha = if (subsState.canTryAutoCaptions) 0.48f else 0.32f),
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = textAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (subsState.canTryAutoCaptions) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onTryAutoCaptions
                                )
                            } else Modifier
                        )
                )
            }

            is MusicSubtitlesUiState.Error -> {
                Text(
                    text = "${subsState.message} • Tap to retry",
                    color = Color.White.copy(alpha = 0.44f),
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = textAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onRetry
                        )
                )
            }

            is MusicSubtitlesUiState.Ready -> {
                AppleMusicThreeLineLyricsText(
                    cues = subsState.cues,
                    manager = manager,
                    positionMsOverride = positionMsOverride,
                    horizontalAlign = horizontalAlign,
                    textAlign = textAlign
                )
            }
        }
    }
}

@Composable
private fun AppleMusicThreeLineLyricsText(
    cues: List<SubtitleCue>,
    manager: MusicPlayerHandler?,
    positionMsOverride: Long? = null,
    horizontalAlign: Alignment.Horizontal,
    textAlign: TextAlign
) {
    // Leaf-only subscription projecting only the 3 visible lines (prev, current, next).
    val window = if (manager != null) {
        val collected by remember(manager, cues) {
            manager.state
                .map { state -> MusicSubtitleParser.computeLyricsWindow(cues, state.currentPositionMs) }
                .distinctUntilChanged()
        }.collectAsState(initial = LyricsWindow())
        collected
    } else {
        val posMs = positionMsOverride ?: 0L
        remember(cues, posMs) {
            MusicSubtitleParser.computeLyricsWindow(cues, posMs)
        }
    }

    AnimatedContent(
        targetState = window,
        transitionSpec = {
            (slideInVertically(
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            ) { fullHeight -> (fullHeight * 0.42f).toInt() } +
                fadeIn(animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)))
                .togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                    ) { fullHeight -> -(fullHeight * 0.42f).toInt() } +
                        fadeOut(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing))
                )
                .using(SizeTransform(clip = false))
        },
        label = "apple_music_lyrics_glide"
    ) { currentWindow ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = horizontalAlign,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Previous 1 (inactive muted small text)
            val prevCue = currentWindow.previousCue
            Text(
                text = prevCue?.text?.replace('\n', ' ') ?: " ",
                color = Color.White.copy(alpha = if (prevCue != null) 0.36f else 0f),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (prevCue != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manager?.seekTo(prevCue.startMs) }
                        } else Modifier
                    )
            )

            // Current Active Line (larger bold bright text, zero container/div)
            val activeCue = currentWindow.currentCue
            val isBreak = currentWindow.isInstrumentalBreak || activeCue == null
            Text(
                text = activeCue?.text ?: "• • •",
                color = if (!isBreak) Color.White else Color.White.copy(alpha = 0.45f),
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp)
            )

            // Next 1 (inactive muted small text)
            val nextCue = currentWindow.nextCue
            Text(
                text = nextCue?.text?.replace('\n', ' ') ?: " ",
                color = Color.White.copy(alpha = if (nextCue != null) 0.40f else 0f),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (nextCue != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manager?.seekTo(nextCue.startMs) }
                        } else Modifier
                    )
            )
        }
    }
}
