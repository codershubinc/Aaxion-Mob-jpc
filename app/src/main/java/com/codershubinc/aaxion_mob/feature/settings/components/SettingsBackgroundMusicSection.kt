package com.codershubinc.aaxion_mob.feature.settings.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codershubinc.aaxion_mob.feature.music.player.MusicBackgroundPrefs
import com.codershubinc.aaxion_mob.feature.music.player.MusicBackgroundScheduler
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsBackgroundMusicSection(
    accentColor: Color
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val bgConfig by MusicBackgroundPrefs.stateFlow(context).collectAsState()
    var isUnrestrictedBattery by remember {
        mutableStateOf(MusicBackgroundPrefs.isIgnoringBatteryOptimizations(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isUnrestrictedBattery = MusicBackgroundPrefs.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val workerSubtitle = remember(bgConfig.lastWorkerRunTs, bgConfig.lastWorkerStatus, bgConfig.backgroundWorkerEnabled) {
        if (!bgConfig.backgroundWorkerEnabled) {
            "Disabled — manual wake only"
        } else if (bgConfig.lastWorkerRunTs > 0L) {
            "${bgConfig.lastWorkerStatus} • ${timeFormat.format(Date(bgConfig.lastWorkerRunTs))}"
        } else {
            "Runs every 15 min to keep tokens & queue ready"
        }
    }

    SettingsSectionHeader("BACKGROUND MUSIC")
    InsetGroupedGlassCard {
        SettingsSwitchRow(
            title = "Keep Music Awake in Background",
            subtitle = "Hold CPU/Wi-Fi locks & wake anytime from lockscreen or Bluetooth",
            checked = bgConfig.keepAwakeEnabled,
            accentColor = accentColor,
            leadingIcon = Icons.Default.Headphones,
            iconTint = accentColor,
            onCheckedChange = { enabled ->
                MusicBackgroundPrefs.setKeepAwakeEnabled(context, enabled)
                AaxionToast.show(
                    context,
                    if (enabled) "Background music keep-awake enabled" else "Background music keep-awake disabled"
                )
            }
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        SettingsSwitchRow(
            title = "Background Music Worker",
            subtitle = workerSubtitle,
            checked = bgConfig.backgroundWorkerEnabled,
            accentColor = accentColor,
            leadingIcon = Icons.Default.Schedule,
            iconTint = accentColor,
            onCheckedChange = { enabled ->
                MusicBackgroundPrefs.setBackgroundWorkerEnabled(context, enabled)
                if (enabled) {
                    MusicBackgroundScheduler.triggerImmediateRun(context)
                }
                AaxionToast.show(
                    context,
                    if (enabled) "Background music worker scheduled" else "Background music worker paused"
                )
            }
        )

        if (bgConfig.backgroundWorkerEnabled) {
            InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)
            SettingsInfoActionRow(
                icon = Icons.Default.Schedule,
                iconTint = AccentEmerald,
                title = "Worker Warmup & Sync",
                subtitle = bgConfig.lastWorkerStatus,
                subtitleFont = JetBrainsMono,
                trailing = {
                    AaxionButton(
                        text = "Run Now",
                        onClick = {
                            MusicBackgroundScheduler.triggerImmediateRun(context)
                            AaxionToast.show(context, "Background music sync triggered")
                        },
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
            )
        }

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        SettingsInfoActionRow(
            icon = Icons.Default.BatteryChargingFull,
            iconTint = if (isUnrestrictedBattery) AccentEmerald else AccentAmber,
            title = "Battery Optimization",
            subtitle = if (isUnrestrictedBattery) {
                "Unrestricted — OS won't kill background audio"
            } else {
                "Optimized — tap to allow unrestricted background wake"
            },
            onClick = {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
            },
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.CompactGap)
                ) {
                    SettingsStatusPill(
                        text = if (isUnrestrictedBattery) "UNRESTRICTED" else "OPTIMIZED",
                        color = if (isUnrestrictedBattery) AccentEmerald else AccentAmber
                    )
                }
            }
        )
    }
}
