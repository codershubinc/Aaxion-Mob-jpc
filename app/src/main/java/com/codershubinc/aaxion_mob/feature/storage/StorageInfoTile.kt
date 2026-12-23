package com.codershubinc.aaxion_mob.feature.storage

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusTiny
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import java.util.Locale

internal object StorageSpacing {
    val ScreenHorizontal = 16.dp
    val ScreenVertical = 12.dp
    val SectionGap = 14.dp
    val CardPadding = 16.dp
    val InnerPadding = 12.dp
    val ItemGap = 10.dp
    val CompactGap = 8.dp
    val MicroGap = 6.dp
    val TinyGap = 4.dp
    val BadgeSize = 36.dp
    val BadgeIconSize = 18.dp
    val ActionButtonSize = 32.dp
    val ActionIconSize = 16.dp
    val UsbBadgeSize = 32.dp
    val ProgressHeight = 6.dp
    val DotSize = 6.dp
    val BorderThin = 0.5.dp
    val BorderCard = 0.75.dp
    val BorderEmphasis = 1.dp
    val LoaderHeight = 88.dp
    val BottomSpacer = 80.dp
}

@Composable
fun StorageInfoTile(
    serverUri: String,
    token: String,
    modifier: Modifier = Modifier,
    onSelectStorageDevice: ((String) -> Unit)? = null
) {
    var storageInfo by remember { mutableStateOf<StorageInfoResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    val accentColor = LocalAccentColor.current
    val context = LocalContext.current
    val tokenManager = remember { TokenManager.getInstance(context) }
    val effectiveServerUri = ServerHandler.resolveForRequest(serverUri)

    LaunchedEffect(effectiveServerUri, token, refreshKey) {
        if (effectiveServerUri.isNotEmpty() && token.isNotEmpty()) {
            isLoading = true
            errorMessage = null
            try {
                val service = Fetcher.getInstance().getService(effectiveServerUri)
                val response = tokenManager.withAuthRetry(effectiveServerUri, token) { auth ->
                    service.getStorageInfo("Bearer $auth")
                }

                if (response.isSuccessful && response.body() != null) {
                    storageInfo = response.body()
                } else {
                    errorMessage = "Server returned error: ${response.code()}"
                }
            } catch (e: Exception) {
                errorMessage = "Connection error: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isLoading = false
            }
        } else {
            errorMessage = "Server connection is not established."
            isLoading = false
        }
    }

    val info = storageInfo
    val error = errorMessage

    InsetGroupedGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(StorageSpacing.CardPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val badgeShape = RoundedCornerShape(CornerRadiusPill)
                Box(
                    modifier = Modifier
                        .size(StorageSpacing.BadgeSize)
                        .clip(badgeShape)
                        .background(accentColor.copy(alpha = 0.12f))
                        .border(StorageSpacing.BorderEmphasis, accentColor.copy(alpha = 0.25f), badgeShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(StorageSpacing.BadgeIconSize)
                    )
                }
                Spacer(modifier = Modifier.width(StorageSpacing.InnerPadding))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aaxion Drive Storage",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            isLoading -> "Refreshing capacity..."
                            info != null -> "Host Filesystem Active"
                            else -> "Unavailable"
                        },
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans
                    )
                }
                AaxionIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Refresh storage info",
                    onClick = { refreshKey++ },
                    variant = AaxionButtonVariant.SECONDARY,
                    size = StorageSpacing.ActionButtonSize,
                    iconSize = StorageSpacing.ActionIconSize,
                    isLoading = isLoading,
                    enabled = !isLoading,
                    accentColor = accentColor,
                    tintOverride = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(StorageSpacing.SectionGap))

            if (isLoading && info == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(StorageSpacing.LoaderHeight),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else if (error != null && info == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = StorageSpacing.InnerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = AaxionDanger,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(StorageSpacing.CompactGap))
                    Text(
                        text = error,
                        color = AaxionDanger,
                        fontSize = 12.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = StorageSpacing.InnerPadding)
                    )
                }
            } else if (info != null) {
                val safeUsage = if (info.usagePercentage.isNaN()) 0.0 else info.usagePercentage
                val rawProgress = (safeUsage / 100f).toFloat().coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = rawProgress,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                    label = "main_storage_progress"
                )

                val statusTint = when {
                    rawProgress >= 0.90f -> AaxionDanger
                    rawProgress >= 0.75f -> AccentAmber
                    else -> AccentEmerald
                }

                val sysModifier = if (onSelectStorageDevice != null) {
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .clickable { onSelectStorageDevice("/") }
                } else {
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusPill))
                }

                Column(modifier = sysModifier) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = "System Volume",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(StorageSpacing.CompactGap))
                            val statusShape = RoundedCornerShape(CornerRadiusTiny)
                            Box(
                                modifier = Modifier
                                    .clip(statusShape)
                                    .background(statusTint.copy(alpha = 0.16f))
                                    .border(StorageSpacing.BorderThin, statusTint.copy(alpha = 0.35f), statusShape)
                                    .padding(horizontal = StorageSpacing.MicroGap, vertical = 2.dp)
                            ) {
                                Text(
                                    text = when {
                                        rawProgress >= 0.90f -> "CRITICAL"
                                        rawProgress >= 0.75f -> "WARNING"
                                        else -> "HEALTHY"
                                    },
                                    color = statusTint,
                                    fontSize = 8.5.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(StorageSpacing.CompactGap))
                        Text(
                            text = String.format(Locale.US, "%.1f%%", safeUsage),
                            color = statusTint,
                            fontSize = 14.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(StorageSpacing.ItemGap))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(StorageSpacing.ProgressHeight)
                            .clip(CircleShape)
                            .background(Surface2)
                    ) {
                        val progressFraction = animatedProgress.coerceIn(0f, 1f)
                        if (progressFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(statusTint.copy(alpha = 0.70f), statusTint)
                                        )
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(StorageSpacing.SectionGap))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StorageSpacing.CompactGap)
                ) {
                    val pillShape = RoundedCornerShape(CornerRadiusPill)
                    val metrics = listOf(
                        Triple("TOTAL", IntentUtils.formatFileSize(info.total), TextPrimary),
                        Triple("USED", IntentUtils.formatFileSize(info.used), statusTint),
                        Triple("AVAILABLE", IntentUtils.formatFileSize(info.available), if (rawProgress >= 0.90f) AaxionDanger else AccentEmerald)
                    )
                    metrics.forEach { (label, value, tint) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .background(Surface2)
                                .border(StorageSpacing.BorderThin, HairlineBorder, pillShape)
                                .padding(vertical = StorageSpacing.ItemGap, horizontal = StorageSpacing.MicroGap),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = label,
                                    color = TextTertiary,
                                    fontSize = 9.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = value,
                                    color = tint,
                                    fontSize = 12.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                val externalDevices = info.externalDevices ?: emptyList()
                if (externalDevices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(StorageSpacing.CardPadding))
                    InsetGlassDivider(startIndent = 0.dp)
                    Spacer(modifier = Modifier.height(StorageSpacing.SectionGap))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Usb,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(StorageSpacing.ActionIconSize)
                        )
                        Spacer(modifier = Modifier.width(StorageSpacing.MicroGap))
                        Text(
                            text = "EXTERNAL STORAGE (${externalDevices.size})",
                            color = AccentAmber,
                            fontSize = 11.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }

                    externalDevices.forEach { device ->
                        Spacer(modifier = Modifier.height(StorageSpacing.ItemGap))
                        val devSafeUsage = if (device.usagePercentage.isNaN()) 0.0 else device.usagePercentage
                        val devRawProgress = (devSafeUsage / 100f).toFloat().coerceIn(0f, 1f)
                        val devAnimatedProgress by animateFloatAsState(
                            targetValue = devRawProgress,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                            label = "ext_storage_progress_${device.device}"
                        )
                        val devStatusTint = if (devRawProgress >= 0.90f) AaxionDanger else AccentAmber
                        val devFreeBytes = (device.total - device.used).coerceAtLeast(0L)
                        val devShape = RoundedCornerShape(CornerRadiusPill)

                        val devModifier = Modifier
                            .fillMaxWidth()
                            .clip(devShape)
                            .background(Surface2)
                            .border(StorageSpacing.BorderCard, HairlineBorder, devShape)
                            .then(
                                if (onSelectStorageDevice != null) {
                                    Modifier.clickable { onSelectStorageDevice(device.mountPoint.ifBlank { "/" }) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(StorageSpacing.InnerPadding)

                        Column(
                            modifier = devModifier,
                            verticalArrangement = Arrangement.spacedBy(StorageSpacing.CompactGap)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val usbShape = RoundedCornerShape(CornerRadiusSmall)
                                Box(
                                    modifier = Modifier
                                        .size(StorageSpacing.UsbBadgeSize)
                                        .clip(usbShape)
                                        .background(AccentAmber.copy(alpha = 0.15f))
                                        .border(StorageSpacing.BorderThin, AccentAmber.copy(alpha = 0.35f), usbShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Usb,
                                        contentDescription = "USB Drive",
                                        tint = AccentAmber,
                                        modifier = Modifier.size(StorageSpacing.ActionIconSize)
                                    )
                                }
                                Spacer(modifier = Modifier.width(StorageSpacing.ItemGap))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = device.displayName,
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontFamily = ModernSans,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(StorageSpacing.MicroGap))
                                        val usbTagShape = RoundedCornerShape(CornerRadiusTiny)
                                        Box(
                                            modifier = Modifier
                                                .clip(usbTagShape)
                                                .background(AccentAmber.copy(alpha = 0.16f))
                                                .border(StorageSpacing.BorderThin, AccentAmber.copy(alpha = 0.35f), usbTagShape)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "USB",
                                                color = AccentAmber,
                                                fontSize = 8.sp,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = device.mountPoint,
                                        color = TextTertiary,
                                        fontSize = 10.sp,
                                        fontFamily = JetBrainsMono,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(StorageSpacing.CompactGap))
                                Text(
                                    text = String.format(Locale.US, "%.0f%%", devSafeUsage),
                                    color = devStatusTint,
                                    fontSize = 13.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(StorageSpacing.ProgressHeight)
                                    .clip(CircleShape)
                                    .background(Surface1)
                            ) {
                                val devProgressFraction = devAnimatedProgress.coerceIn(0f, 1f)
                                if (devProgressFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(devProgressFraction)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(AccentAmber.copy(alpha = 0.70f), AccentAmber)
                                                )
                                            )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${IntentUtils.formatFileSize(device.used)} used",
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${IntentUtils.formatFileSize(devFreeBytes)} free",
                                    color = TextTertiary,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
