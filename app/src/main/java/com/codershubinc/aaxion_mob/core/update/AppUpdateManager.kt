package com.codershubinc.aaxion_mob.core.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.codershubinc.aaxion_mob.BuildConfig
import com.codershubinc.aaxion_mob.core.AppConstants
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val changelog: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long = 0L,
    val publishedAt: String = ""
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateManager {

    private const val PREFS_NAME = "aaxion_app_updates"
    private const val KEY_AUTO_CHECK = "auto_check_enabled"
    private const val KEY_SKIPPED_TAG = "skipped_release_tag"
    private const val KEY_LAST_AUTO_CHECK_TS = "last_auto_check_ts"
    private const val AUTO_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L // 6 hours

    private val _latestResult = MutableStateFlow<UpdateCheckResult?>(null)
    val latestResult: StateFlow<UpdateCheckResult?> = _latestResult.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _autoCheckEnabled = MutableStateFlow(true)
    val autoCheckEnabled: StateFlow<Boolean> = _autoCheckEnabled.asStateFlow()

    private val _skippedReleaseTag = MutableStateFlow<String?>(null)
    val skippedReleaseTag: StateFlow<String?> = _skippedReleaseTag.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _autoCheckEnabled.value = prefs.getBoolean(KEY_AUTO_CHECK, true)
            _skippedReleaseTag.value = prefs.getString(KEY_SKIPPED_TAG, null)
            initialized = true
        }
    }

    // Dedicated unauthenticated client for GitHub API & release asset downloads (no Aaxion Bearer token)
    private val githubClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun isAutoCheckEnabled(context: Context): Boolean {
        ensureInitialized(context)
        return _autoCheckEnabled.value
    }

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _autoCheckEnabled.value = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_CHECK, enabled)
            .apply()
    }

    fun skipReleaseTag(context: Context, tag: String) {
        ensureInitialized(context)
        _skippedReleaseTag.value = tag
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SKIPPED_TAG, tag)
            .apply()
    }

    fun isReleaseSkipped(context: Context, tag: String): Boolean {
        ensureInitialized(context)
        return _skippedReleaseTag.value == tag
    }

    fun shouldRunAutoCheck(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isAutoCheckEnabled(context)) return false
        val lastTs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_AUTO_CHECK_TS, 0L)
        return (nowMs - lastTs) >= AUTO_CHECK_INTERVAL_MS
    }

    fun recordAutoCheckTimestamp(context: Context, nowMs: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_AUTO_CHECK_TS, nowMs)
            .apply()
    }

    fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .trim()
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = normalizeVersion(remoteVersion).split(".").map { it.toIntOrNull() ?: 0 }
        val currentParts = normalizeVersion(currentVersion).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun parseLatestReleaseJson(jsonString: String): AppReleaseInfo? {
        return try {
            val json = JsonParser.parseString(jsonString).asJsonObject
            val tagName = json.get("tag_name")?.takeIf { !it.isJsonNull }?.asString?.trim() ?: ""
            if (tagName.isBlank()) return null

            val versionName = normalizeVersion(tagName)
            val releaseName = json.get("name")?.takeIf { !it.isJsonNull }?.asString?.ifBlank { tagName } ?: tagName
            val changelog = json.get("body")?.takeIf { !it.isJsonNull }?.asString?.trim() ?: ""
            val htmlUrl = json.get("html_url")?.takeIf { !it.isJsonNull }?.asString ?: AppConstants.GITHUB_RELEASES_URL
            val publishedAt = json.get("published_at")?.takeIf { !it.isJsonNull }?.asString?.take(10) ?: ""

            var apkUrl: String? = null
            var apkSize = 0L
            val assets = json.getAsJsonArray("assets")
            if (assets != null) {
                for (el in assets) {
                    if (!el.isJsonObject) continue
                    val asset = el.asJsonObject
                    val name = asset.get("name")?.takeIf { !it.isJsonNull }?.asString ?: ""
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.get("browser_download_url")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
                        apkSize = asset.get("size")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
                        break
                    }
                }
            }

            AppReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                releaseName = releaseName,
                changelog = changelog,
                htmlUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize,
                publishedAt = publishedAt
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult {
        _isChecking.value = true
        val result = withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(AppConstants.GITHUB_LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "${AppConstants.APP_NAME}/${currentVersion}")
                .get()
                .build()

            try {
                githubClient.newCall(request).execute().use { response ->
                    if (response.code == 404) {
                        return@withContext UpdateCheckResult.UpToDate(currentVersion)
                    }
                    if (!response.isSuccessful) {
                        return@withContext UpdateCheckResult.Error("GitHub API returned ${response.code}")
                    }
                    val body = response.body?.string() ?: return@withContext UpdateCheckResult.Error("Empty response")
                    val release = parseLatestReleaseJson(body)
                        ?: return@withContext UpdateCheckResult.Error("Could not parse release metadata")

                    if (isNewerVersion(release.versionName, currentVersion)) {
                        UpdateCheckResult.UpdateAvailable(release)
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion)
                    }
                }
            } catch (e: Exception) {
                UpdateCheckResult.Error(e.localizedMessage ?: "Failed to check for updates")
            }
        }
        _latestResult.value = result
        _isChecking.value = false
        return result
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Int) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("No APK asset attached to ${release.tagName}"))
        }

        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "AaxionMob-${release.versionName}.apk")

            val request = Request.Builder().url(downloadUrl).get().build()
            githubClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download failed (${response.code})"))
                }
                val body = response.body ?: return@withContext Result.failure(IllegalStateException("Empty APK body"))
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
            }

            withContext(Dispatchers.Main) {
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(installIntent)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
