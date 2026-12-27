package eu.kanade.tachiyomi.ui.player.subtitle

/**
 * Lines one subtitle file up against another that is already timed to the video: both become a
 * timeline of "someone is speaking", and the shift where they overlap most wins.
 *
 * The method is ffsubsync's (https://github.com/smacke/ffsubsync, MIT), against a reference subtitle
 * instead of the audio.
 */
object SubtitleSync {

    private const val BIN_MS = 100
    private const val MAX_SHIFT_MS = 90_000
    private const val MIN_LINES = 10

    /** Below this share of the shorter timeline overlapping, the two files don't belong together. */
    private const val MIN_OVERLAP = 0.6

    // SRT "00:01:02,500", VTT "01:02.500" and ASS "0:01:02.50", as a start and end pair
    private const val TIME = """(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{1,3})"""
    private val SRT_VTT_LINE = Regex("""$TIME\s*-->\s*$TIME""")
    private val ASS_LINE = Regex("""Dialogue:[^,]*,$TIME,$TIME,""")

    /** Start and end of every line in an SRT, VTT or ASS file, in milliseconds. */
    fun parse(text: String): List<LongRange> =
        (SRT_VTT_LINE.findAll(text) + ASS_LINE.findAll(text))
            .map { match ->
                val g = match.groupValues
                millis(g[1], g[2], g[3], g[4])..millis(g[5], g[6], g[7], g[8])
            }
            .filter { !it.isEmpty() }
            .toList()

    private fun millis(hours: String, minutes: String, seconds: String, fraction: String): Long =
        (hours.toLongOrNull() ?: 0) * 3_600_000 +
            minutes.toLong() * 60_000 +
            seconds.toLong() * 1_000 +
            fraction.padEnd(3, '0').toLong()

    /** How far to delay [subtitle] so it matches [reference], or null if they can't be matched. */
    fun delayMs(subtitle: List<LongRange>, reference: List<LongRange>): Int? {
        if (subtitle.size < MIN_LINES || reference.size < MIN_LINES) return null
        val own = timeline(subtitle)
        val ref = timeline(reference)
        val ownSpoken = own.indices.filter { own[it] }.toIntArray()
        val shorter = minOf(ownSpoken.size, ref.count { it })
        if (shorter == 0) return null

        var bestShift = 0
        var bestScore = 0
        val maxShift = MAX_SHIFT_MS / BIN_MS
        // Outwards from zero, so the smallest shift wins a tie
        for (step in 0..maxShift * 2) {
            val shift = if (step % 2 == 0) step / 2 else -(step + 1) / 2
            var score = 0
            for (bin in ownSpoken) {
                val moved = bin + shift
                if (moved >= 0 && moved < ref.size && ref[moved]) score++
            }
            if (score > bestScore) {
                bestScore = score
                bestShift = shift
            }
        }
        return (bestShift * BIN_MS).takeIf { bestScore >= shorter * MIN_OVERLAP }
    }

    private fun timeline(lines: List<LongRange>): BooleanArray {
        val timeline = BooleanArray((lines.maxOf { it.last } / BIN_MS).toInt() + 1)
        lines.forEach { line ->
            for (bin in (line.first / BIN_MS).toInt()..(line.last / BIN_MS).toInt()) timeline[bin] = true
        }
        return timeline
    }
}
