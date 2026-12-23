package com.codershubinc.aaxion_mob.feature.music.player

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Snapshot of background music keep-awake preferences and last background worker status.
 */
data class MusicBackgroundConfigState(
    val keepAwakeEnabled: Boolean = true,
    val backgroundWorkerEnabled: Boolean = true,
    val lastWorkerRunTs: Long = 0L,
    val lastWorkerStatus: String = "Idle"
)

/**
 * Persists and publishes settings for keeping music awake in the background and running
 * periodic background music maintenance.
 */
object MusicBackgroundPrefs {
    private const val PREFS_NAME = "aaxion_music_bg_prefs"
    private const val KEY_KEEP_AWAKE = "keep_awake_enabled"
    private const val KEY_BG_WORKER = "bg_worker_enabled"
    private const val KEY_LAST_RUN_TS = "last_worker_run_ts"
    private const val KEY_LAST_STATUS = "last_worker_status"
    private const val KEY_WAS_PLAYING_BEFORE_KILL = "was_playing_before_kill"

    private val _state = MutableStateFlow<MusicBackgroundConfigState?>(null)

    fun stateFlow(context: Context): StateFlow<MusicBackgroundConfigState> {
        if (_state.value == null) {
            _state.value = readState(context.applicationContext)
        }
        @Suppress("UNCHECKED_CAST")
        return _state as StateFlow<MusicBackgroundConfigState>
    }

    private fun readState(context: Context): MusicBackgroundConfigState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return MusicBackgroundConfigState(
            keepAwakeEnabled = prefs.getBoolean(KEY_KEEP_AWAKE, true),
            backgroundWorkerEnabled = prefs.getBoolean(KEY_BG_WORKER, true),
            lastWorkerRunTs = prefs.getLong(KEY_LAST_RUN_TS, 0L),
            lastWorkerStatus = prefs.getString(KEY_LAST_STATUS, "Idle") ?: "Idle"
        )
    }

    fun isKeepAwakeEnabled(context: Context): Boolean {
        return stateFlow(context).value.keepAwakeEnabled
    }

    fun setKeepAwakeEnabled(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_KEEP_AWAKE, enabled)
            .apply()
        _state.value = readState(appCtx)
        MusicPlaybackService.refreshKeepAwakeLocks(appCtx)
    }

    fun isBackgroundWorkerEnabled(context: Context): Boolean {
        return stateFlow(context).value.backgroundWorkerEnabled
    }

    fun setBackgroundWorkerEnabled(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BG_WORKER, enabled)
            .apply()
        _state.value = readState(appCtx)
        MusicBackgroundScheduler.syncSchedule(appCtx, enabled)
    }

    fun recordWorkerRun(context: Context, status: String, timestampMs: Long = System.currentTimeMillis()) {
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_RUN_TS, timestampMs)
            .putString(KEY_LAST_STATUS, status)
            .apply()
        _state.value = readState(appCtx)
    }

    fun setWasPlayingBeforeKill(context: Context, wasPlaying: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WAS_PLAYING_BEFORE_KILL, wasPlaying)
            .apply()
    }

    fun wasPlayingBeforeKill(context: Context): Boolean {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_WAS_PLAYING_BEFORE_KILL, false)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}

/**
 * Schedules periodic and on-demand background music maintenance using Android's native [JobScheduler].
 * Keeps auth tokens fresh, flushes stats/queue cursors, and warms library metadata so background
 * wake-ups from Bluetooth, lockscreen, or notification controls never stall.
 */
object MusicBackgroundScheduler {
    private const val TAG = "MusicBgScheduler"
    const val PERIODIC_JOB_ID = 4201
    const val IMMEDIATE_JOB_ID = 4202
    private const val PERIODIC_INTERVAL_MS = 15 * 60 * 1000L

    fun syncSchedule(context: Context, enabled: Boolean = MusicBackgroundPrefs.isBackgroundWorkerEnabled(context)) {
        val appCtx = context.applicationContext
        val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (!enabled) {
            scheduler.cancel(PERIODIC_JOB_ID)
            scheduler.cancel(IMMEDIATE_JOB_ID)
            return
        }

        val existing = scheduler.getPendingJob(PERIODIC_JOB_ID)
        if (existing != null) return

        val component = ComponentName(appCtx, MusicKeepAwakeJobService::class.java)
        val info = JobInfo.Builder(PERIODIC_JOB_ID, component)
            .setPeriodic(PERIODIC_INTERVAL_MS)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()

        runCatching { scheduler.schedule(info) }
            .onFailure { Log.w(TAG, "Failed to schedule periodic music job: ${it.message}") }
    }

    fun triggerImmediateRun(context: Context) {
        val appCtx = context.applicationContext
        val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val component = ComponentName(appCtx, MusicKeepAwakeJobService::class.java)
        val info = JobInfo.Builder(IMMEDIATE_JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setMinimumLatency(0L)
            .setOverrideDeadline(5_000L)
            .build()

        runCatching { scheduler.schedule(info) }
            .onFailure { Log.w(TAG, "Failed to schedule immediate music job: ${it.message}") }
    }
}

/**
 * Native [JobService] keeping music background state warm:
 * - Initializes network/server/token state if running in a background wake process
 * - Proactively refreshes access tokens before expiry so background wake playback works anytime
 * - Flushes playback progress and syncs stats/library metadata
 */
class MusicKeepAwakeJobService : JobService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!MusicBackgroundPrefs.isBackgroundWorkerEnabled(applicationContext) &&
            params?.jobId == MusicBackgroundScheduler.PERIODIC_JOB_ID
        ) {
            return false
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            var shouldReschedule = false
            try {
                val appCtx = applicationContext
                HttpClientFactory.initialize(appCtx)
                ServerHandler.initialize(appCtx)

                val tokenManager = TokenManager.getInstance(appCtx)
                if (!tokenManager.isInitialized.value) {
                    tokenManager.loadInitialTokens()
                }

                val hasSession = !tokenManager.masterTokenState.value.isNullOrBlank()
                if (!hasSession) {
                    MusicBackgroundPrefs.recordWorkerRun(appCtx, "Skipped (Signed Out)")
                    return@launch
                }

                val serverUri = ServerHandler.getServerUri(appCtx)
                if (serverUri.isNotBlank()) {
                    // Refresh access token proactively if older than 2 hours
                    val ageMs = System.currentTimeMillis() - tokenManager.lastRefreshTimestamp.value
                    if (tokenManager.accessTokenState.value.isNullOrBlank() || ageMs > 2 * 60 * 60 * 1000L) {
                        tokenManager.refreshAccessToken(serverUri)
                    }

                    // Keep music library metadata warm if empty
                    val libRepo = MusicLibraryRepository.getInstance()
                    if (libRepo.snapshot.value.tracks.isEmpty()) {
                        val token = tokenManager.accessTokenState.value.orEmpty()
                        if (token.isNotBlank()) {
                            libRepo.ensureTracksLoaded(
                                baseUrl = serverUri,
                                token = token,
                                tokenManager = tokenManager,
                                context = appCtx,
                                forceRefresh = false
                            )
                        }
                    }

                    // Flush pending stats & queue cursor
                    val syncManager = StatsSyncManager.getInstance(appCtx)
                    syncManager.pushPlaybackProgressThrottled(force = true)
                    syncManager.syncDirtyMusicSessions(forceProbe = false)
                    syncManager.syncDirtyPlaybackItems(force = false)
                }

                val savedQueue = RecentPlaybackManager.getInstance(appCtx).savedAudioQueue.value
                val musicActive = MusicPlayerHandler.getInstance(appCtx).state.value.isPlaying
                val statusLabel = when {
                    musicActive -> "Active • Playing"
                    savedQueue != null -> "Ready (${savedQueue.items.size} tracks)"
                    else -> "Ready"
                }
                MusicBackgroundPrefs.recordWorkerRun(appCtx, statusLabel)
            } catch (e: Exception) {
                Log.w(TAG, "Background music worker error: ${e.message}")
                MusicBackgroundPrefs.recordWorkerRun(applicationContext, "Retry pending")
                shouldReschedule = true
            } finally {
                jobFinished(params, shouldReschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        return true
    }

    companion object {
        private const val TAG = "MusicKeepAwakeJob"
    }
}
