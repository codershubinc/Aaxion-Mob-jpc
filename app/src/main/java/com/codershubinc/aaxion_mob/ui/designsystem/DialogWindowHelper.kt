package com.codershubinc.aaxion_mob.ui.designsystem

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.ViewParent
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.codershubinc.aaxion_mob.MainActivity
import com.codershubinc.aaxion_mob.core.data.AppPreferencesStore
import com.codershubinc.aaxion_mob.core.data.LocalAppPreferences

/**
 * Traverses view hierarchy to locate the host window provider.
 */
fun findDialogWindow(view: View): Window? {
    var parent: ViewParent? = view.parent
    while (parent != null) {
        if (parent is DialogWindowProvider) {
            return parent.window
        }
        parent = parent.parent
    }
    var ctx: Context? = view.context
    while (ctx is ContextWrapper) {
        if (ctx is Dialog) {
            return ctx.window
        }
        if (ctx is Activity) {
            return null
        }
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Applies user-configured status bar and navigation bar visibility cleanly onto [window].
 */
fun applyConfiguredSystemBars(
    window: Window,
    hideStatusBar: Boolean,
    hideNavBar: Boolean
) {
    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
    insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

    var hideTypes = 0
    var showTypes = 0
    if (hideStatusBar) {
        hideTypes = hideTypes or WindowInsetsCompat.Type.statusBars()
    } else {
        showTypes = showTypes or WindowInsetsCompat.Type.statusBars()
    }
    if (hideNavBar) {
        hideTypes = hideTypes or WindowInsetsCompat.Type.navigationBars()
    } else {
        showTypes = showTypes or WindowInsetsCompat.Type.navigationBars()
    }

    if (hideTypes != 0) insetsController.hide(hideTypes)
    if (showTypes != 0) insetsController.show(showTypes)
}

/**
 * Synchronizes modal window insets and system bars with application preferences,
 * ensuring status bar and navigation bar stay hidden across every dialog and bottom sheet.
 */
@Composable
fun SyncDialogWindow(
    clearDimBehind: Boolean = false,
    preserveWindowFlags: Boolean = false
) {
    val view = LocalView.current
    val context = LocalContext.current
    val prefsStore = LocalAppPreferences.current ?: remember(context) { AppPreferencesStore.getInstance(context) }
    val prefsState by prefsStore.state.collectAsState()
    val hideStatusBar = if (prefsState.isLoaded) prefsState.hideStatusBar else MainActivity.isStatusBarHiddenCached
    val hideNavBar = if (prefsState.isLoaded) prefsState.hideNavigationBar else MainActivity.isNavBarHiddenCached

    val dialogWindow = remember(view) { findDialogWindow(view) }

    fun syncWindow() {
        dialogWindow?.let { win ->
            if (!preserveWindowFlags) {
                if (clearDimBehind) {
                    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                } else {
                    win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    win.setDimAmount(0.75f)
                }
            }
            WindowCompat.setDecorFitsSystemWindows(win, false)
            applyConfiguredSystemBars(win, hideStatusBar, hideNavBar)
        }
    }

    SideEffect {
        syncWindow()
    }

    LaunchedEffect(dialogWindow, hideStatusBar, hideNavBar) {
        syncWindow()
    }
}
