package com.codershubinc.aaxion_mob.feature.drive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.codershubinc.aaxion_mob.feature.drive.components.DriveFilesView
import com.codershubinc.aaxion_mob.feature.drive.state.DriveUiState

/**
 * Stateful DriveScreen composable that connects to [DriveViewModel] via [DriveUiState].
 */
@Composable
fun DriveScreen(
    serverUri: String,
    token: String,
    viewModel: DriveViewModel,
    modifier: Modifier = Modifier,
    isTablet: Boolean = false,
    isSidebarVisible: Boolean = false,
    isServerOnline: Boolean? = true,
    isLocalConnection: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenConnectionManager: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DriveFilesView(
        serverUri = serverUri,
        token = token,
        viewModel = viewModel,
        isGridView = uiState.isGridView,
        onToggleView = { viewModel.toggleViewMode() },
        isSidebarVisible = isSidebarVisible,
        onToggleSidebar = onToggleSidebar,
        onOpenSettings = onOpenSettings,
        isTablet = isTablet,
        isServerOnline = isServerOnline,
        isLocalConnection = isLocalConnection,
        onOpenConnectionManager = onOpenConnectionManager
    )
}
