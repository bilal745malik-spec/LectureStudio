package com.lecturestudio.app.core.subtitle

import android.text.Html
import com.lecturestudio.app.data.model.TranscriptCue

object SubtitleParser {
    private val TIMESTAMP_REGEX = Regex("""^(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{1,3})$""")
    private val TAG_REGEX = Regex("""<[^>]+>""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val HEADER_REGEX = Regex("""^(WEBVTT|NOTE|STYLE|REGION)\b""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): List<TranscriptCue> {
        val normalized = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val blocks = normalized.split(Regex("""\n{2,}"""))
        val rawList = ArrayList<TranscriptCue>(blocks.size)

        for (block in blocks) {
            val lines = block.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty() || HEADER_REGEX.containsMatchIn(lines[0])) continue

            val arrowIdx = lines.indexOfFirst { it.contains("-->") }
            if (arrowIdx == -1 || arrowIdx > 1) continue

            val parts = lines[arrowIdx].split("-->")
            if (parts.size < 2) continue

            val startMs = parseTimeMs(parts[0].trim().substringBefore(' ')) ?: continue
            val endMs = parseTimeMs(parts[1].trim().substringBefore(' ')) ?: continue

            val rawBody = lines.drop(arrowIdx + 1).joinToString(" ")
            val stripped = TAG_REGEX.replace(rawBody, "")
            val decoded = Html.fromHtml(stripped, Html.FROM_HTML_MODE_LEGACY).toString()
            val clean = WHITESPACE_REGEX.replace(decoded, " ").trim()
            if (clean.isEmpty()) continue

            rawList.add(TranscriptCue(0, startMs, maxOf(startMs, endMs), clean))
        }

        rawList.sortBy { it.startMs }

        // Merge consecutive duplicate YouTube auto-generated rolling captions when gap < 250ms
        val merged = ArrayList<TranscriptCue>(rawList.size)
        for (cue in rawList) {
            val prev = merged.lastOrNull()
            if (prev != null &&
                prev.text.equals(cue.text, ignoreCase = true) &&
                (cue.startMs - prev.endMs) < 250L
            ) {
                merged[merged.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, cue.endMs))
            } else {
                merged.add(cue.copy(index = merged.size))
            }
        }
        return merged
    }

    private fun parseTimeMs(token: String): Long? {
        val m = TIMESTAMP_REGEX.matchEntire(token) ?: return null
        val h = m.groupValues[1].toLongOrNull() ?: 0L
        val min = m.groupValues[2].toLongOrNull() ?: return null
        val sec = m.groupValues[3].toLongOrNull() ?: return null
        val ms = m.groupValues[4].padEnd(3, '0').toLongOrNull() ?: 0L
        return ((h * 3600L) + (min * 60L) + sec) * 1000L + ms
    }

    /**
     * O(log n) binary search to locate the active cue for a given playback position.
     * Returns -1 if position is before the first cue.
     */
    fun findActiveCueIndex(cues: List<TranscriptCue>, positionMs: Long): Int {
        if (cues.isEmpty() || positionMs < cues[0].startMs) return -1
        var lo = 0
        var hi = cues.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (cues[mid].startMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}
