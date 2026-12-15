package com.codershubinc.aaxion_mob.core.media

/**
 * A single timed subtitle or lyric cue parsed from WebVTT, SRT, LRC, or ASS/SSA content.
 */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * 3-line Apple Music-style lyric window centered around the active playback position.
 */
data class LyricsWindow(
    val previousCue: SubtitleCue? = null,
    val currentCue: SubtitleCue? = null,
    val nextCue: SubtitleCue? = null,
    val isInstrumentalBreak: Boolean = false
)

/**
 * Pure Kotlin parser and synchronization helpers for music subtitles and synced lyrics
 * supporting `.vtt`, `.srt`, `.lrc`, and `.ass`/`.ssa` streams.
 */
object MusicSubtitleParser {

    private val VTT_OR_SRT_TIMING_REGEX = Regex(
        """^(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{2,3})\s*-->\s*(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{2,3})(?:.*)?$"""
    )
    private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val LRC_OFFSET_REGEX = Regex("""^\[offset:([+-]?\d+)\]$""", RegexOption.IGNORE_CASE)
    private val LRC_META_REGEX = Regex("""^\[[a-zA-Z]{1,12}:.*\]$""")
    private val INLINE_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_OVERRIDE_REGEX = Regex("""\{[^\}]*\}""")
    private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")

    private val YT_URL_ID_REGEX = Regex(
        """(?:youtu\.be/|youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|embed/|live/))([A-Za-z0-9_-]{11})"""
    )
    private val BARE_YT_ID_REGEX = Regex("""^[A-Za-z0-9_-]{11}$""")
    private val BRACKET_YT_ID_REGEX = Regex("""\[([A-Za-z0-9_-]{11})\]""")

    /**
     * Parses raw subtitle content using an optional format hint (`vtt`, `srt`, `lrc`, `ass`).
     * Automatically detects the subtitle format when [formatHint] is blank or unaligned.
     */
    fun parse(rawContent: String, formatHint: String = ""): List<SubtitleCue> {
        val cleaned = rawContent.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n").trim()
        if (cleaned.isBlank()) return emptyList()

        val hint = formatHint.trim().lowercase().removePrefix(".")
        val cues = when {
            hint == "lrc" -> parseLrc(cleaned)
            hint == "ass" || hint == "ssa" -> parseAss(cleaned)
            hint == "srt" -> parseTimedBlocks(cleaned)
            hint == "vtt" -> parseTimedBlocks(cleaned)
            cleaned.startsWith("WEBVTT") || VTT_OR_SRT_TIMING_REGEX.containsMatchIn(cleaned) -> parseTimedBlocks(cleaned)
            cleaned.contains("[Script Info]", ignoreCase = true) ||
                cleaned.lines().any { it.trimStart().startsWith("Dialogue:", ignoreCase = true) } -> parseAss(cleaned)
            LRC_TAG_REGEX.containsMatchIn(cleaned) -> parseLrc(cleaned)
            else -> emptyList()
        }

        return cues
    }

    /**
     * Extracts an 11-character YouTube video ID from [ytUri] or filename brackets `[videoId]`.
     */
    fun extractYouTubeVideoId(ytUri: String, rawPath: String = ""): String? {
        val trimmedUri = ytUri.trim()
        if (trimmedUri.isNotBlank()) {
            if (BARE_YT_ID_REGEX.matches(trimmedUri)) return trimmedUri
            YT_URL_ID_REGEX.find(trimmedUri)?.groupValues?.getOrNull(1)?.let { return it }
        }
        val fileName = rawPath.substringAfterLast('/')
        if (fileName.isNotBlank()) {
            BRACKET_YT_ID_REGEX.findAll(fileName).lastOrNull()?.groupValues?.getOrNull(1)?.let { return it }
        }
        return null
    }

    /**
     * Binary-searches for the currently active subtitle cue at [positionMs], returning `-1` during silent gaps.
     */
    fun findActiveSubtitleCueIndex(cues: List<SubtitleCue>, positionMs: Long): Int {
        if (cues.isEmpty() || positionMs < 0L) return -1
        var low = 0
        var high = cues.lastIndex
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            if (cue.startMs <= positionMs) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidate < 0) return -1
        val cue = cues[candidate]
        if (positionMs <= cue.endMs) return candidate

        // Check immediately preceding cue in case of slight overlaps
        for (i in (candidate - 1) downTo maxOf(0, candidate - 3)) {
            val prev = cues[i]
            if (positionMs in prev.startMs..prev.endMs) return i
        }
        return -1
    }

    /**
     * Returns the active cue index if one is active, or the nearest passed cue index so auto-scroll
     * remains anchored cleanly across brief instrumental breaks.
     */
    fun findScrollAnchorCueIndex(cues: List<SubtitleCue>, positionMs: Long): Int {
        if (cues.isEmpty()) return -1
        val active = findActiveSubtitleCueIndex(cues, positionMs)
        if (active >= 0) return active

        var low = 0
        var high = cues.lastIndex
        var lastPassed = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startMs <= positionMs) {
                lastPassed = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return lastPassed
    }

    /**
     * Computes the Apple Music-style 3-line window (`previous 1`, `current active`, `next 1`)
     * for [positionMs], holding across tiny sub-second gaps without flickering and cleanly
     * representing longer instrumental pauses (`>= 1.8s`).
     */
    fun computeLyricsWindow(cues: List<SubtitleCue>, positionMs: Long): LyricsWindow {
        if (cues.isEmpty()) return LyricsWindow()

        val activeIdx = findActiveSubtitleCueIndex(cues, positionMs)
        if (activeIdx >= 0) {
            return LyricsWindow(
                previousCue = cues.getOrNull(activeIdx - 1),
                currentCue = cues[activeIdx],
                nextCue = cues.getOrNull(activeIdx + 1),
                isInstrumentalBreak = false
            )
        }

        // Before first cue starts
        if (positionMs < cues.first().startMs) {
            return LyricsWindow(
                previousCue = null,
                currentCue = null,
                nextCue = cues.firstOrNull(),
                isInstrumentalBreak = true
            )
        }

        // Find last cue that already started
        var low = 0
        var high = cues.lastIndex
        var lastIdx = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startMs <= positionMs) {
                lastIdx = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        val lastCue = cues[lastIdx]
        val upcomingCue = cues.getOrNull(lastIdx + 1)
        val gapDurationMs = if (upcomingCue != null) upcomingCue.startMs - lastCue.endMs else Long.MAX_VALUE
        val elapsedSinceEndMs = (positionMs - lastCue.endMs).coerceAtLeast(0L)

        // Hold short pauses (< 1.8s) or very brief overhang without flickering into instrumental dots
        return if (upcomingCue != null && (gapDurationMs < 1800L || elapsedSinceEndMs <= 650L)) {
            LyricsWindow(
                previousCue = cues.getOrNull(lastIdx - 1),
                currentCue = lastCue,
                nextCue = upcomingCue,
                isInstrumentalBreak = false
            )
        } else {
            LyricsWindow(
                previousCue = lastCue,
                currentCue = null,
                nextCue = upcomingCue,
                isInstrumentalBreak = true
            )
        }
    }

    private fun parseTimedBlocks(content: String): List<SubtitleCue> {
        val lines = content.lines()
        val rawCues = ArrayList<SubtitleCue>(lines.size / 3)
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty() ||
                line.startsWith("WEBVTT") ||
                line.startsWith("Kind:", ignoreCase = true) ||
                line.startsWith("Language:", ignoreCase = true)
            ) {
                i++
                continue
            }
            if (line.startsWith("NOTE") || line.startsWith("STYLE") || line.startsWith("REGION")) {
                i++
                while (i < lines.size && lines[i].isNotBlank()) i++
                continue
            }

            val timingMatch = VTT_OR_SRT_TIMING_REGEX.matchEntire(line)
            if (timingMatch == null) {
                // Skip optional SRT numeric cue index or VTT cue identifier
                i++
                continue
            }

            val startMs = parseTimestampGroups(
                hours = timingMatch.groupValues[1],
                minutes = timingMatch.groupValues[2],
                seconds = timingMatch.groupValues[3],
                millis = timingMatch.groupValues[4]
            )
            val endMs = parseTimestampGroups(
                hours = timingMatch.groupValues[5],
                minutes = timingMatch.groupValues[6],
                seconds = timingMatch.groupValues[7],
                millis = timingMatch.groupValues[8]
            ).coerceAtLeast(startMs + 100L)

            i++
            val textLines = ArrayList<String>(3)
            while (i < lines.size && lines[i].isNotBlank()) {
                val cleanLine = cleanCueText(lines[i])
                if (cleanLine.isNotEmpty()) {
                    textLines += cleanLine
                }
                i++
            }
            val joinedText = textLines.joinToString("\n").trim()
            if (joinedText.isNotEmpty()) {
                rawCues += SubtitleCue(startMs = startMs, endMs = endMs, text = joinedText)
            }
        }

        return normalizeRollingAutoCues(rawCues)
    }

    /**
     * YouTube auto-captions often emit rolling dual-line VTT cues and short <=150ms transition
     * snapshots where line 1 duplicates the preceding cue verbatim. Deduplicate those cleanly
     * without collapsing distinct chorus repeats.
     */
    private fun normalizeRollingAutoCues(cues: List<SubtitleCue>): List<SubtitleCue> {
        if (cues.size <= 1) return cues
        val out = ArrayList<SubtitleCue>(cues.size)
        var lastFullText = ""
        for (cue in cues) {
            val prev = out.lastOrNull()
            val lines = cue.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (prev != null && lines.isEmpty()) continue

            val cleanedText = if (
                prev != null &&
                lines.size >= 2 &&
                lines.first().equals(lastFullText, ignoreCase = false)
            ) {
                lines.drop(1).joinToString("\n")
            } else {
                cue.text
            }

            val updatedLastFull = cue.text.lines().lastOrNull { it.isNotBlank() }?.trim().orEmpty()
            lastFullText = updatedLastFull.ifEmpty { cue.text }

            if (prev != null &&
                cleanedText == prev.text &&
                (cue.startMs - prev.endMs) <= 250L
            ) {
                out[out.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, cue.endMs))
                continue
            }

            // Drop near-zero flash transition cue if next line will replace it cleanly
            if (prev != null &&
                (cue.endMs - cue.startMs) <= 120L &&
                cleanedText.isBlank()
            ) {
                continue
            }

            if (cleanedText.isNotBlank()) {
                out += cue.copy(text = cleanedText)
            }
        }
        return out
    }

    private fun parseLrc(content: String): List<SubtitleCue> {
        var offsetMs = 0L
        val entries = ArrayList<Pair<Long, String>>()

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val offsetMatch = LRC_OFFSET_REGEX.matchEntire(line)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }

            val tags = LRC_TAG_REGEX.findAll(line).toList()
            if (tags.isEmpty()) {
                if (LRC_META_REGEX.matches(line)) continue
                continue
            }

            val lastTagEnd = tags.last().range.last + 1
            val lyricText = cleanCueText(line.substring(lastTagEnd))
            for (tag in tags) {
                val mins = tag.groupValues[1].toLongOrNull() ?: 0L
                val secs = tag.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = tag.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val startMs = ((mins * 60_000L) + (secs * 1_000L) + millis - offsetMs).coerceAtLeast(0L)
                entries += startMs to lyricText
            }
        }

        if (entries.isEmpty()) return emptyList()
        val sorted = entries.sortedBy { it.first }
        val result = ArrayList<SubtitleCue>(sorted.size)
        for (i in sorted.indices) {
            val (startMs, text) = sorted[i]
            if (text.isBlank()) continue
            val nextStart = sorted.getOrNull(i + 1)?.first
            val endMs = if (nextStart != null && nextStart > startMs) {
                maxOf(startMs + 400L, nextStart - 40L)
            } else {
                startMs + 6_000L
            }
            result += SubtitleCue(startMs = startMs, endMs = endMs, text = text)
        }
        return result
    }

    private fun parseAss(content: String): List<SubtitleCue> {
        val cues = ArrayList<SubtitleCue>()
        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = line.substringAfter(':', "").trimStart()
            // Standard ASS has 9 commas before Text
            val parts = payload.split(',', limit = 10)
            if (parts.size < 10) continue
            val startMs = parseColonTimestamp(parts[1].trim()) ?: continue
            val endMs = (parseColonTimestamp(parts[2].trim()) ?: (startMs + 3_000L)).coerceAtLeast(startMs + 100L)
            val text = parts[9]
                .replace(ASS_OVERRIDE_REGEX, "")
                .replace("\\N", "\n")
                .replace("\\n", "\n")
                .lines()
                .map { cleanCueText(it) }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            if (text.isNotEmpty()) {
                cues += SubtitleCue(startMs = startMs, endMs = endMs, text = text)
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseColonTimestamp(raw: String): Long? {
        val normalized = raw.trim().replace(',', '.')
        val parts = normalized.split(':')
        if (parts.size != 3) return null
        val hours = parts[0].toLongOrNull() ?: return null
        val mins = parts[1].toLongOrNull() ?: return null
        val secParts = parts[2].split('.')
        val secs = secParts[0].toLongOrNull() ?: return null
        val fracRaw = secParts.getOrElse(1) { "0" }
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return (hours * 3_600_000L) + (mins * 60_000L) + (secs * 1_000L) + millis
    }

    private fun parseTimestampGroups(
        hours: String,
        minutes: String,
        seconds: String,
        millis: String
    ): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = when (millis.length) {
            0 -> 0L
            1 -> (millis.toLongOrNull() ?: 0L) * 100L
            2 -> (millis.toLongOrNull() ?: 0L) * 10L
            else -> millis.take(3).toLongOrNull() ?: 0L
        }
        return (h * 3_600_000L) + (m * 60_000L) + (s * 1_000L) + ms
    }

    private fun cleanCueText(raw: String): String {
        return raw
            .replace(INLINE_TAG_REGEX, "")
            .replace(ASS_OVERRIDE_REGEX, "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }
}
