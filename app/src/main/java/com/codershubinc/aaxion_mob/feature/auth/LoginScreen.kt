package com.codershubinc.aaxion_mob.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionCard
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.launch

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
                com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager.getInstance(context)
                    .scheduleStartupOrLoginSync(forceProbe = true)
                onLoginSuccess()
            } else {
                errorMessage = result.errorMessage ?: "Authentication failed"
            }
        }
    }

    AmoledGlassBackground(accentColor = accentColor) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isTablet) 64.dp else 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // App Brand Badge
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(CornerRadiusCard))
                    .background(GlassSurfaceLow)
                    .border(
                        1.dp,
                        GlassBrushes.specularBorder(accentColor),
                        RoundedCornerShape(CornerRadiusCard)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_logo),
                    contentDescription = "Aaxion",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(CornerRadiusCardCompact))
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "AAXION",
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                color = TextPrimary
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "DRIVE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = accentColor
                )
                Text(
                    text = "  /  ",
                    fontSize = 12.sp,
                    color = TextTertiary
                )
                Text(
                    text = "STREAMER",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = StreamerOrange
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Main Login Card
            AaxionCard(
                modifier = Modifier.widthIn(max = 440.dp),
                backgroundColor = AaxionSurface,
                borderColor = AaxionBorder
            ) {
                // Server Info Header (online indicator removed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SERVER ADDRESS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = TextTertiary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = customServerUri,
                    onValueChange = { customServerUri = it },
                    placeholder = { Text("http://192.168.1.x:8080", color = TextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = AaxionBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextSecondary
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    modifier = Modifier.fillMaxWidth()
                )

                val quickDiscovered = remember(serverState.discoveredLanUris, serverState.tunnelUri) {
                    (serverState.discoveredLanUris + listOfNotNull(serverState.tunnelUri.ifBlank { null })).distinct()
                }
                if (quickDiscovered.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(quickDiscovered) { discoveredUri ->
                            val isSelected = customServerUri.trimEnd('/') == discoveredUri.trimEnd('/')
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.18f) else GlassSurfaceLow)
                                    .border(
                                        width = 0.8.dp,
                                        color = if (isSelected) accentColor else AaxionBorder,
                                        shape = RoundedCornerShape(50)
                                    )
                                    .clickable { customServerUri = discoveredUri }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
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

                Spacer(modifier = Modifier.height(20.dp))

                // Username Field
                Text(
                    text = "USERNAME",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = TextTertiary
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    placeholder = { Text("username", color = TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = AaxionBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextSecondary
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Password Field
                Text(
                    text = "PASSWORD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = TextTertiary
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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
                        unfocusedTextColor = TextSecondary
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CornerRadiusChip))
                            .background(AaxionDanger.copy(alpha = 0.12f))
                            .border(1.dp, AaxionDanger.copy(alpha = 0.25f), RoundedCornerShape(CornerRadiusChip))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = AaxionDanger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Sign In Button
                GlassButton(
                    text = "SIGN IN",
                    onClick = { handleLogin() },
                    isLoading = isLoading,
                    enabled = !isLoading,
                    icon = Icons.Default.Key,
                    isPrimary = true,
                    cornerRadius = CornerRadiusPill,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
