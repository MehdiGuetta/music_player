package com.example.data.model

object LrcParser {

    // Matches [mm:ss], [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], [hh:mm:ss.xx]
    private val TIMESTAMP_REGEX = Regex("""\[(?:(\d{1,2}):)?(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""^\s*\[offset:([+-]?\d+)]\s*$""", RegexOption.IGNORE_CASE)

    fun parse(rawContent: String): List<LyricLine> {
        if (rawContent.isBlank()) return emptyList()

        val cleaned = rawContent.removePrefix("\uFEFF")
        var offsetMs = 0L
        val rawEntries = mutableListOf<LyricLine>()

        cleaned.lineSequence().forEach { line ->
            val offsetMatch = OFFSET_REGEX.matchEntire(line)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach

            val text = line.replace(TIMESTAMP_REGEX, "").trim()
            if (text.isEmpty()) return@forEach

            matches.forEach { match ->
                val hours = match.groupValues[1].toLongOrNull() ?: 0L
                val minutes = match.groupValues[2].toLongOrNull() ?: 0L
                val seconds = match.groupValues[3].toLongOrNull() ?: 0L
                val fractionRaw = match.groupValues[4]
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val baseMs = (hours * 3_600_000L) + (minutes * 60_000L) + (seconds * 1_000L) + millis
                rawEntries.add(
                    LyricLine(
                        timestampMs = (baseMs + offsetMs).coerceAtLeast(0L),
                        text = text,
                    ),
                )
            }
        }

        return rawEntries.sortedBy { it.timestampMs }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timestampMs) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
