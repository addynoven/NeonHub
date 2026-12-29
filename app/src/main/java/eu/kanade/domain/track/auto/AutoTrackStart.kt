package eu.kanade.domain.track.auto

/**
 * Whether reading or watching has really started, so auto-tracking does not have to wait for a finished chapter or
 * episode. A quick look must not put anything on someone's list.
 *
 * One instance lives as long as one reader or player, and each check answers `true` once per entry.
 */
class AutoTrackStart {

    private val started = mutableSetOf<Long>()
    private val pages = mutableMapOf<Long, MutableSet<Int>>()
    private var playedSeconds = 0
    private var playingId = -1L
    private var lastSecond = -1

    /** [MIN_PAGES] different pages of one chapter, or the last page of a shorter one. */
    fun page(entryId: Long, chapterId: Long, pageIndex: Int, pageCount: Int): Boolean {
        val seen = pages.getOrPut(chapterId) { mutableSetOf() }.apply { add(pageIndex) }
        val enough = if (pageCount < MIN_PAGES) pageIndex == pageCount - 1 else seen.size >= MIN_PAGES
        return enough && started.add(entryId)
    }

    /** A tenth of a novel chapter, past its first paragraph. */
    fun paragraph(entryId: Long, index: Int, total: Int): Boolean =
        index > 0 && total > 0 && (index + 1f) / total >= NOVEL_FRACTION && started.add(entryId)

    /**
     * Two minutes of an episode really played. Only small steps forward count: a resumed position and a seek are
     * jumps, and a pause does not move.
     */
    fun second(entryId: Long, episodeId: Long, second: Int): Boolean {
        if (episodeId != playingId) {
            playingId = episodeId
            playedSeconds = 0
            lastSecond = second
            return false
        }
        val step = second - lastSecond
        lastSecond = second
        if (step in 1..MAX_STEP) playedSeconds += step
        return playedSeconds >= MIN_PLAYED_SECONDS && started.add(entryId)
    }

    companion object {
        const val MIN_PAGES = 3
        const val NOVEL_FRACTION = 0.1f
        const val MIN_PLAYED_SECONDS = 120

        /** The most one position report moves while simply playing, also at a raised speed. */
        private const val MAX_STEP = 5
    }
}
