package com.codershubinc.aaxion_mob.feature.music

private val SHARED_URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

/**
 * Extracts the first HTTP(S) URL from shared text (e.g., YouTube Music share sheet payloads).
 */
internal fun extractSharedMusicUrl(rawText: String?): String? {
    val text = rawText?.trim().orEmpty()
    if (text.isEmpty()) return null
    val rawMatch = SHARED_URL_REGEX.find(text)?.value ?: return null
    return rawMatch.trimEnd('.', ',', ';', ')', ']', '"', '\'')
        .takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
}
