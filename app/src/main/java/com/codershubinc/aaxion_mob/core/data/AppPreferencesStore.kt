package com.codershubinc.aaxion_mob.core.data

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.model.IconPackTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Immutable snapshot of appearance and system-bar preferences cached eagerly in memory.
 */
data class AppPreferencesSnapshot(
    val accentTheme: AccentTheme = AccentTheme.SAPPHIRE_BLUE,
    val iconPackTheme: IconPackTheme = IconPackTheme.MINIMAL_ROUNDED,
    val hideStatusBar: Boolean = false,
    val hideNavigationBar: Boolean = false,
    val isLoaded: Boolean = false
)

/**
 * App-wide singleton cache for [DataStoreManager] appearance and system-bar preferences.
 * Eliminates repeated `DataStoreManager(context)` instantiations across screens and dialogs.
 */
class AppPreferencesStore private constructor(appContext: Context) {

    private val dataStoreManager = DataStoreManager(appContext)
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    private val _state = MutableStateFlow(AppPreferencesSnapshot())
    val state: StateFlow<AppPreferencesSnapshot> = _state.asStateFlow()

    init {
        scope.launch {
            combine(
                dataStoreManager.accentTheme,
                dataStoreManager.iconPackTheme,
                dataStoreManager.hideStatusBar,
                dataStoreManager.hideNavigationBar
            ) { accentId, iconPackId, hideStatus, hideNav ->
                AppPreferencesSnapshot(
                    accentTheme = AccentTheme.fromId(accentId),
                    iconPackTheme = IconPackTheme.fromId(iconPackId),
                    hideStatusBar = hideStatus,
                    hideNavigationBar = hideNav,
                    isLoaded = true
                )
            }.collectLatest { snapshot ->
                _state.value = snapshot
            }
        }
    }

    fun setAccentTheme(theme: AccentTheme) {
        _state.update { it.copy(accentTheme = theme) }
        scope.launch(Dispatchers.IO) {
            dataStoreManager.setAccentTheme(theme.id)
        }
    }

    fun setIconPackTheme(pack: IconPackTheme) {
        _state.update { it.copy(iconPackTheme = pack) }
        scope.launch(Dispatchers.IO) {
            dataStoreManager.setIconPack(pack.id)
        }
    }

    fun setHideStatusBar(hidden: Boolean) {
        _state.update { it.copy(hideStatusBar = hidden) }
        scope.launch(Dispatchers.IO) {
            dataStoreManager.setHideStatusBar(hidden)
        }
    }

    fun setHideNavigationBar(hidden: Boolean) {
        _state.update { it.copy(hideNavigationBar = hidden) }
        scope.launch(Dispatchers.IO) {
            dataStoreManager.setHideNavigationBar(hidden)
        }
    }

    companion object {
        @Volatile
        private var instance: AppPreferencesStore? = null

        fun getInstance(context: Context): AppPreferencesStore {
            return instance ?: synchronized(this) {
                instance ?: AppPreferencesStore(context.applicationContext).also { instance = it }
            }
        }
    }
}

val LocalAppPreferences = staticCompositionLocalOf<AppPreferencesStore?> { null }
