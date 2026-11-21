package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.content.Context
import android.content.SharedPreferences
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.AudioTrack
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.SubtitleTrack
import java.util.Locale

/**
 * Manages user track preferences (persisting preferred audio and subtitle languages).
 * Automatically remembers user choices across videos and episodes, and matches
 * the preferred language against available streams.
 */
object TrackPreferenceManager {

    private const val PREFS_NAME = "vlc_track_preferences"
    private const val KEY_AUDIO_LANG = "preferred_audio_lang"
    private const val KEY_AUDIO_RAW_NAME = "preferred_audio_raw_name"
    private const val KEY_SUBTITLE_LANG = "preferred_subtitle_lang"
    private const val KEY_SUBTITLE_RAW_NAME = "preferred_subtitle_raw_name"
    private const val KEY_SUBTITLES_ENABLED = "subtitles_enabled"

    // Canonical language to common language keywords / ISO 639-1 / 639-2 codes
    private val LANGUAGE_MAP: Map<String, List<String>> = mapOf(
        "english" to listOf("english", "eng", "en", "en-us", "en-gb"),
        "japanese" to listOf("japanese", "jpn", "ja", "jap"),
        "hindi" to listOf("hindi", "hin", "hi"),
        "spanish" to listOf("spanish", "español", "espanol", "spa", "es"),
        "french" to listOf("french", "français", "francais", "fra", "fre", "fr"),
        "german" to listOf("german", "deutsch", "ger", "deu", "de"),
        "italian" to listOf("italian", "italiano", "ita", "it"),
        "portuguese" to listOf("portuguese", "português", "por", "pt", "pt-br"),
        "korean" to listOf("korean", "kor", "ko"),
        "chinese" to listOf("chinese", "mandarin", "cantonese", "chi", "zho", "zh"),
        "russian" to listOf("russian", "rus", "ru"),
        "arabic" to listOf("arabic", "ara", "ar"),
        "telugu" to listOf("telugu", "tel", "te"),
        "tamil" to listOf("tamil", "tam", "ta"),
        "bengali" to listOf("bengali", "ben", "bn"),
        "turkish" to listOf("turkish", "tur", "tr"),
        "polish" to listOf("polish", "pol", "pl"),
        "dutch" to listOf("dutch", "nld", "dut", "nl"),
        "indonesian" to listOf("indonesian", "ind", "id"),
        "vietnamese" to listOf("vietnamese", "vie", "vi"),
        "thai" to listOf("thai", "tha", "th")
    )

    private fun getPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Extracts a normalized canonical language key from a track name string.
     * Examples:
     * - "Track 1 - [English]" -> "english"
     * - "Japanese [Original]" -> "japanese"
     * - "en" -> "english"
     */
    fun normalizeLanguage(trackName: String): String {
        val lower = trackName.lowercase(Locale.ROOT)

        for ((canonical, aliases) in LANGUAGE_MAP) {
            for (alias in aliases) {
                // Match word boundaries or enclosed in brackets/parentheses
                val regex = Regex("""(?:\b|\[|\()${Regex.escape(alias)}(?:\b|\]|\))""")
                if (regex.containsMatchIn(lower)) {
                    return canonical
                }
            }
        }

        // Fallback: extract alphabetic characters
        val clean = lower.replace(Regex("""[^a-z]"""), " ").trim()
        val firstWord = clean.split(Regex("""\s+""")).firstOrNull { it.length >= 3 && it != "track" && it != "audio" }
        return firstWord ?: lower
    }

    // --- Audio Preferences ---

    fun getPreferredAudioLanguage(context: Context): String? {
        return getPrefs(context).getString(KEY_AUDIO_LANG, null)
    }

    fun getPreferredAudioRawName(context: Context): String? {
        return getPrefs(context).getString(KEY_AUDIO_RAW_NAME, null)
    }

    fun setPreferredAudio(context: Context, rawTrackName: String) {
        val canonical = normalizeLanguage(rawTrackName)
        getPrefs(context).edit()
            .putString(KEY_AUDIO_LANG, canonical)
            .putString(KEY_AUDIO_RAW_NAME, rawTrackName)
            .apply()
    }

    fun setPreferredAudioLanguage(context: Context, rawTrackName: String) {
        setPreferredAudio(context, rawTrackName)
    }

    /**
     * Searches a list of audio tracks for the one best matching the user's preferred language or raw track name.
     */
    fun matchAudioTrack(
        tracks: List<AudioTrack>,
        preferredLang: String?,
        preferredRawName: String? = null
    ): AudioTrack? {
        if (tracks.isEmpty()) return null

        // 1. Try exact raw track name match first
        if (!preferredRawName.isNullOrBlank()) {
            val rawMatch = tracks.firstOrNull { it.name.equals(preferredRawName, ignoreCase = true) }
            if (rawMatch != null) return rawMatch
        }

        if (preferredLang.isNullOrBlank()) return null

        val canonicalPref = preferredLang.lowercase(Locale.ROOT)
        val aliases = LANGUAGE_MAP[canonicalPref] ?: listOf(canonicalPref)

        // 2. Try matching canonical normalization
        val canonicalMatch = tracks.firstOrNull { track ->
            val trackCanonical = normalizeLanguage(track.name)
            trackCanonical == canonicalPref
        }
        if (canonicalMatch != null) return canonicalMatch

        // 3. Try alias substring matching
        return tracks.firstOrNull { track ->
            val lower = track.name.lowercase(Locale.ROOT)
            aliases.any { alias ->
                Regex("""(?:\b|\[|\()${Regex.escape(alias)}(?:\b|\]|\))""").containsMatchIn(lower)
            }
        }
    }

    // --- Subtitle Preferences ---

    fun hasExplicitSubtitlePreference(context: Context): Boolean {
        return getPrefs(context).contains(KEY_SUBTITLES_ENABLED)
    }

    fun areSubtitlesEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_SUBTITLES_ENABLED, false)
    }

    fun setSubtitlesEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_SUBTITLES_ENABLED, enabled).apply()
    }

    fun disableSubtitles(context: Context) {
        getPrefs(context).edit().putBoolean(KEY_SUBTITLES_ENABLED, false).apply()
    }

    fun getPreferredSubtitleLanguage(context: Context): String? {
        return getPrefs(context).getString(KEY_SUBTITLE_LANG, null)
    }

    fun getPreferredSubtitleRawName(context: Context): String? {
        return getPrefs(context).getString(KEY_SUBTITLE_RAW_NAME, null)
    }

    fun setPreferredSubtitle(context: Context, rawTrackName: String) {
        val canonical = normalizeLanguage(rawTrackName)
        getPrefs(context).edit()
            .putBoolean(KEY_SUBTITLES_ENABLED, true)
            .putString(KEY_SUBTITLE_LANG, canonical)
            .putString(KEY_SUBTITLE_RAW_NAME, rawTrackName)
            .apply()
    }

    fun setPreferredSubtitleLanguage(context: Context, rawTrackName: String) {
        setPreferredSubtitle(context, rawTrackName)
    }

    /**
     * Searches a list of subtitle tracks for the one best matching the user's preferred language or raw track name.
     */
    fun matchSubtitleTrack(
        tracks: List<SubtitleTrack>,
        preferredLang: String?,
        preferredRawName: String? = null
    ): SubtitleTrack? {
        if (tracks.isEmpty()) return null

        // 1. Try exact raw track name match first
        if (!preferredRawName.isNullOrBlank()) {
            val rawMatch = tracks.firstOrNull { it.name.equals(preferredRawName, ignoreCase = true) }
            if (rawMatch != null) return rawMatch
        }

        if (preferredLang.isNullOrBlank()) return null

        val canonicalPref = preferredLang.lowercase(Locale.ROOT)
        val aliases = LANGUAGE_MAP[canonicalPref] ?: listOf(canonicalPref)

        // 2. Try matching canonical normalization
        val canonicalMatch = tracks.firstOrNull { track ->
            val trackCanonical = normalizeLanguage(track.name)
            trackCanonical == canonicalPref
        }
        if (canonicalMatch != null) return canonicalMatch

        // 3. Try alias substring matching
        return tracks.firstOrNull { track ->
            val lower = track.name.lowercase(Locale.ROOT)
            aliases.any { alias ->
                Regex("""(?:\b|\[|\()${Regex.escape(alias)}(?:\b|\]|\))""").containsMatchIn(lower)
            }
        }
    }
}
