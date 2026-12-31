package com.codershubinc.aaxion_mob.feature.drive.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.ShareLinkType
import com.codershubinc.aaxion_mob.core.model.ShareRouteMode
import com.codershubinc.aaxion_mob.core.model.TempShareResponse
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.server.LocalServerHandler
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.QrCodeMatrixEncoder
import com.codershubinc.aaxion_mob.core.util.QrMatrix
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionCardDivider
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.GlassTonalFill
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import kotlin.math.floor

internal object ShareModalSpacing {
    val ModalMaxWidth = 520.dp
    val OuterPadding = 16.dp
    val ContentPadding = 14.dp
    val CardPadding = 12.dp
    val SectionGap = 12.dp
    val ItemGap = 8.dp
    val MicroGap = 4.dp
    val PillHorizontal = 10.dp
    val PillVertical = 8.dp
    val HeaderBadgeSize = 40.dp
    val HeaderIconSize = 20.dp
    val PillBadgeSize = 28.dp
    val PillIconSize = 15.dp
    val CloseButtonSize = 34.dp
    val CloseIconSize = 16.dp
    val InputHeight = 38.dp
    val QrSize = 188.dp
    val QrPadding = 10.dp
    val EmptyIconSize = 42.dp
    val LoaderSize = 28.dp
    val BorderThin = 0.75.dp
    val BorderEmphasis = 1.dp
}

@Composable
internal fun ShareRoutePill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) tint.copy(alpha = 0.14f) else Surface2.copy(alpha = 0.7f))
            .border(
                width = ShareModalSpacing.BorderEmphasis,
                color = if (selected) tint.copy(alpha = 0.55f) else GlassHairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = ShareModalSpacing.PillHorizontal,
                vertical = ShareModalSpacing.PillVertical
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShareModalSpacing.ItemGap)
    ) {
        Box(
            modifier = Modifier
                .size(ShareModalSpacing.PillBadgeSize)
                .clip(CircleShape)
                .background(if (selected) tint.copy(alpha = 0.2f) else GlassTonalFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) tint else TextSecondary,
                modifier = Modifier.size(ShareModalSpacing.PillIconSize)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 12.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = if (selected) tint else TextTertiary,
                style = MonoSmall,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        }
    }
}

@Composable
internal fun ShareTypeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusSmall)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else Surface2.copy(alpha = 0.7f))
            .border(
                width = ShareModalSpacing.BorderThin,
                color = if (selected) accent.copy(alpha = 0.55f) else GlassHairline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = ShareModalSpacing.PillHorizontal,
                vertical = ShareModalSpacing.PillVertical
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 11.5.sp,
            fontFamily = ModernSans,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun QrCodeCard(
    matrix: QrMatrix,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusMedium)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White)
            .border(ShareModalSpacing.BorderEmphasis, Color.White.copy(alpha = 0.85f), shape)
            .padding(ShareModalSpacing.QrPadding)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val modulesCount = matrix.size
            if (modulesCount <= 0) return@Canvas
            val cellSize = minOf(size.width, size.height) / modulesCount.toFloat()
            val offsetX = (size.width - cellSize * modulesCount) / 2f
            val offsetY = (size.height - cellSize * modulesCount) / 2f
            for (y in 0 until modulesCount) {
                for (x in 0 until modulesCount) {
                    if (matrix.isDark(x, y)) {
                        val left = floor(offsetX + x * cellSize)
                        val top = floor(offsetY + y * cellSize)
                        val right = floor(offsetX + (x + 1) * cellSize)
                        val bottom = floor(offsetY + (y + 1) * cellSize)
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(left, top),
                            size = Size(
                                (right - left).coerceAtLeast(1f),
                                (bottom - top).coerceAtLeast(1f)
                            )
                        )
                    }
                }
            }
        }
    }
}
