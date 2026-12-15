package com.codershubinc.aaxion_mob.core.server

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Global Compose snapshot of [ServerHandler.state] provided at the app root so any composable
 * reacts automatically when the server URL, tunnel, discovery list, or health changes anywhere.
 */
val LocalServerState = compositionLocalOf { ServerState() }

/**
 * Global Compose accessor to [ServerHandler] so nested composables can trigger server updates
 * (`switchServerManually`, `setTunnelUri`, `pingActiveServer`, `scanAndFailover`) directly.
 */
val LocalServerHandler = staticCompositionLocalOf<ServerHandler?> { null }
