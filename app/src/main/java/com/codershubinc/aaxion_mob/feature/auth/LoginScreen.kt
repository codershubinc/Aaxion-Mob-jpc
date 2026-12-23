package com.codershubinc.aaxion_mob.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.data.Auth
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionDynamicBrandWordmark
import com.codershubinc.aaxion_mob.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionBorder
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCardCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceLow
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextMuted
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch

private object LoginSpacing {
    val ScreenHorizontalPhone = 20.dp
    val ScreenHorizontalTablet = 64.dp
    val ScreenVertical = 20.dp
    val CardMaxWidth = 440.dp
    val CardPadding = 18.dp
    val BrandBoxSize = 64.dp
    val BrandIconSize = 48.dp
    val BrandGap = 16.dp
    val SectionGap = 24.dp
    val FieldGap = 14.dp
    val LabelGap = 6.dp
    val ChipGap = 8.dp
    val ChipHorizontal = 10.dp
    val ChipVertical = 5.dp
    val ErrorPadding = 12.dp
    val IconSize = 18.dp
    val VisibilitySize = 34.dp
    val BorderThin = 0.8.dp
    val BorderEmphasis = 1.dp
}

@Composable
fun LoginScreen(
    serverUri: String,
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val serverState by serverHandler.state.collectAsState()
    val accentColor = LocalAccentColor.current

    val initialResolved = remember(serverUri, serverState.activeServerUri) {
        serverUri.ifBlank { serverState.activeServerUri }
    }
    var customServerUri by remember { mutableStateOf(initialResolved) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600

    LaunchedEffect(Unit) {
        serverHandler.startDiscovery()
    }

    LaunchedEffect(serverUri, serverState.activeServerUri) {
        val candidate = serverUri.ifBlank { serverState.activeServerUri }
        if (customServerUri.isBlank() && candidate.isNotBlank()) {
            customServerUri = candidate
        }
    }

    val activeServer = if (customServerUri.isNotBlank()) customServerUri else initialResolved

    fun handleLogin() {
        if (username.isBlank() || password.isBlank()) {
            errorMessage = "Please enter both username and password"
            return
        }
        val normalizedTarget = ServerEndpointNormalizer.normalizeServerUri(activeServer)
        if (normalizedTarget.isBlank()) {
            errorMessage = "No valid server address provided"
            return
        }
        customServerUri = normalizedTarget

        focusManager.clearFocus()
        isLoading = true
        errorMessage = null

        scope.launch {
            val result = Auth().login(
                username = username.trim(),
                password = password,
                serverUri = normalizedTarget,
                context = context
            )

            isLoading = false
            if (result.success) {
                serverHandler.onLoginSucceeded(normalizedTarget)
                StatsSyncManager.getInstance(context)
                    .scheduleStartupOrLoginSync(forceProbe = true)
                onLoginSuccess()
            } else {
                errorMessage = result.errorMessage ?: "Authentication failed"
            }
        }
    }

    val quickDiscovered = remember(serverState.discoveredLanUris, serverState.tunnelUri) {
        (serverState.discoveredLanUris + listOfNotNull(serverState.tunnelUri.ifBlank { null })).distinct()
    }

    AmoledGlassBackground(accentColor = accentColor) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (isTablet) LoginSpacing.ScreenHorizontalTablet else LoginSpacing.ScreenHorizontalPhone,
                    vertical = LoginSpacing.ScreenVertical
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val brandShape = RoundedCornerShape(CornerRadiusCard)
            Box(
                modifier = Modifier
                    .size(LoginSpacing.BrandBoxSize)
                    .clip(brandShape)
                    .background(GlassSurfaceLow)
                    .border(LoginSpacing.BorderEmphasis, GlassBrushes.specularBorder(accentColor), brandShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_logo),
                    contentDescription = "Aaxion",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(LoginSpacing.BrandIconSize)
                        .clip(RoundedCornerShape(CornerRadiusCardCompact))
                )
            }

            Spacer(modifier = Modifier.height(LoginSpacing.BrandGap))

            AaxionDynamicBrandWordmark(
                suffix = "cloud",
                suffixColor = accentColor,
                primaryFontSize = 24.sp,
                suffixFontSize = 21.sp
            )

            Spacer(modifier = Modifier.height(LoginSpacing.LabelGap))

            Text(
                text = "Sign in to connect to your server",
                color = TextTertiary,
                fontFamily = ModernSans,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(LoginSpacing.SectionGap))

            GlassCard(
                modifier = Modifier.widthIn(max = LoginSpacing.CardMaxWidth),
                cornerRadius = CornerRadiusCard,
                accentHighlight = accentColor,
                contentPadding = PaddingValues(LoginSpacing.CardPadding)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(LoginSpacing.IconSize)
                    )
                    Spacer(modifier = Modifier.width(LoginSpacing.ChipGap))
                    Text(
                        text = "SERVER ADDRESS",
                        fontFamily = ModernSans,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = TextTertiary
                    )
                }

                Spacer(modifier = Modifier.height(LoginSpacing.LabelGap))

                OutlinedTextField(
                    value = customServerUri,
                    onValueChange = { customServerUri = it },
                    placeholder = { Text("http://192.168.1.x:8080", color = TextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = AaxionBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextSecondary,
                        cursorColor = accentColor
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = quickDiscovered.isNotEmpty(),
                    enter = expandVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(tween(180)),
                    exit = shrinkVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(tween(140))
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(LoginSpacing.ChipGap),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = LoginSpacing.ChipGap)
                    ) {
                        items(quickDiscovered) { discoveredUri ->
                            val isSelected = customServerUri.trimEnd('/') == discoveredUri.trimEnd('/')
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) accentColor.copy(alpha = 0.18f) else GlassSurfaceLow)
                                    .border(
                                        width = LoginSpacing.BorderThin,
                                        color = if (isSelected) accentColor else AaxionBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { customServerUri = discoveredUri }
                                    .padding(
                                        horizontal = LoginSpacing.ChipHorizontal,
                                        vertical = LoginSpacing.ChipVertical
                                    )
                            ) {
                                Text(
                                    text = ServerEndpointNormalizer.extractHost(discoveredUri),
                                    color = if (isSelected) accentColor else TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(LoginSpacing.FieldGap))

                Text(
                    text = "USERNAME",
                    fontFamily = ModernSans,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = TextTertiary
                )
                Spacer(modifier = Modifier.height(LoginSpacing.LabelGap))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(LoginSpacing.IconSize)
                        )
                    },
                    placeholder = { Text("username", color = TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = AaxionBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextSecondary,
                        cursorColor = accentColor
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(LoginSpacing.FieldGap))

                Text(
                    text = "PASSWORD",
                    fontFamily = ModernSans,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = TextTertiary
                )
                Spacer(modifier = Modifier.height(LoginSpacing.LabelGap))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(LoginSpacing.IconSize)
                        )
                    },
                    trailingIcon = {
                        AaxionIconButton(
                            icon = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            onClick = { passwordVisible = !passwordVisible },
                            variant = AaxionButtonVariant.GHOST,
                            size = LoginSpacing.VisibilitySize,
                            iconSize = LoginSpacing.IconSize,
                            accentColor = accentColor,
                            tintOverride = TextSecondary
                        )
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { handleLogin() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = AaxionBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextSecondary,
                        cursorColor = accentColor
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = errorMessage != null,
                    enter = expandVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(tween(180)),
                    exit = shrinkVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(tween(140))
                ) {
                    val errShape = RoundedCornerShape(CornerRadiusChip)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = LoginSpacing.FieldGap)
                            .clip(errShape)
                            .background(AaxionDanger.copy(alpha = 0.12f))
                            .border(LoginSpacing.BorderEmphasis, AaxionDanger.copy(alpha = 0.25f), errShape)
                            .padding(LoginSpacing.ErrorPadding)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = AaxionDanger,
                            fontFamily = ModernSans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(LoginSpacing.SectionGap))

                AaxionButton(
                    text = "Sign In",
                    onClick = { handleLogin() },
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.LG,
                    icon = Icons.Default.Key,
                    isLoading = isLoading,
                    enabled = !isLoading,
                    fullWidth = true,
                    accentColor = accentColor
                )
            }
        }
    }
}
