package neonmanga.feature.mascot

/*
 * When the monster may show. All of it is plain logic, so it can be tested without a screen.
 */

/** The moments that are events. The later one is the more important one. */
enum class MonsterMoment { DownloadDone, WhatsNew, FinishedSeries }

/** Lets one moment play at a time: only the most important of those asking, once. */
class MonsterStage {
    var current: MonsterMoment? = null
        private set

    /** Whether [moment] plays now. It takes over from a less important one and is dropped otherwise. */
    fun offer(moment: MonsterMoment): Boolean {
        val playing = current
        if (playing != null && playing >= moment) return false
        current = moment
        return true
    }

    fun finish(moment: MonsterMoment) {
        if (current == moment) current = null
    }
}

private const val RARE_CHANCE = 0.25f

/**
 * Whether this pull on More plays the rare one. A quarter of the pulls that may, which is one in five
 * overall because it never plays twice in a row. The first pull ever is always the usual one.
 *
 * @param roll a random number from 0 to 1.
 */
fun isRarePull(pullsBefore: Int, lastWasRare: Boolean, roll: Float): Boolean =
    pullsBefore > 0 && !lastWasRare && roll < RARE_CHANCE

enum class WhatsNewStep {
    /** Show the card and remember this version. */
    Show,

    /** A fresh install: remember the version, show nothing. */
    Remember,

    /** Nothing now; a later start may still show it. */
    Nothing,
}

/**
 * @param seenVersion the last version the card was shown or skipped for, 0 when never.
 * @param plainStart the app was opened from its icon, not from a link or a notification.
 */
fun whatsNewStep(
    seenVersion: Int,
    version: Int,
    freshInstall: Boolean,
    plainStart: Boolean,
    hasText: Boolean,
): WhatsNewStep = when {
    seenVersion >= version -> WhatsNewStep.Nothing
    freshInstall && seenVersion == 0 -> WhatsNewStep.Remember
    !plainStart || !hasText -> WhatsNewStep.Nothing
    else -> WhatsNewStep.Show
}

/**
 * The card waits behind the update page, and any other screen, until a main tab is in front.
 *
 * @param waiting [whatsNewStep] said [WhatsNewStep.Show] and the card has not come up yet.
 */
fun whatsNewMayShow(waiting: Boolean, onMainTab: Boolean): Boolean = waiting && onMainTab

/** The update page never opens over the card; it waits until the card is closed. */
fun updatePageMayOpen(playing: MonsterMoment?): Boolean = playing != MonsterMoment.WhatsNew

/**
 * Cheers once when the download queue empties because everything in it was downloaded. Anything that
 * failed stays in the queue, and anything taken out by hand spoils the cheer for that batch.
 */
class DownloadCheer {
    private var queued = emptyMap<String, () -> Boolean>()
    private var succeeded = false
    private var spoiled = false

    /** @param queue each queued download by a unique key, with whether it has been downloaded. */
    fun update(queue: Map<String, () -> Boolean>): Boolean {
        queued.filterKeys { it !in queue }.values.forEach { downloaded ->
            if (downloaded()) succeeded = true else spoiled = true
        }
        queued = queue
        if (queue.isNotEmpty()) return false
        val cheer = succeeded && !spoiled
        succeeded = false
        spoiled = false
        return cheer
    }
}

/**
 * Whether every chapter or episode is done. Several uploads of one number count as one; a number below
 * zero is unknown, so each of those counts for itself.
 */
fun allDone(numbersAndDone: List<Pair<Double, Boolean>>): Boolean {
    if (numbersAndDone.isEmpty()) return false
    val (numbered, unnumbered) = numbersAndDone.partition { it.first >= 0 }
    return unnumbered.all { it.second } &&
        numbered.groupBy { it.first }.values.all { uploads -> uploads.any { it.second } }
}

/** The big one: the last one was just done, the title is completed, and it has not played for it. */
fun justFinishedSeries(
    doneBeforeLeaving: Boolean,
    doneNow: Boolean,
    completed: Boolean,
    alreadyPlayed: Boolean,
    incognito: Boolean,
): Boolean = !doneBeforeLeaving && doneNow && completed && !alreadyPlayed && !incognito

/** How the paw leaves. */
enum class PawEnd {
    /** It pulls up a chapter. */
    Arrived,

    /** It shrugs and goes back with nothing. */
    Empty,

    /** The screen cannot know, or the refresh failed: it just leaves. */
    Neutral,
}

/**
 * @param before how many items the screen had when the pull was let go, null when it cannot tell.
 */
fun pawEnd(before: Int?, after: Int?, failed: Boolean): PawEnd = when {
    failed || before == null || after == null -> PawEnd.Neutral
    after > before -> PawEnd.Arrived
    else -> PawEnd.Empty
}

/** After this long the paw leaves and the plain circle takes over: waiting must not become a show. */
const val PAW_HANDOVER_SECONDS = 3f

/** Loading shows the plain circle this long first, so a quick load never flashes the monster. */
const val LOADER_DELAY_MS = 1_000L

private val QuietActivities = listOf("ReaderActivity", "NovelReaderActivity", "PlayerActivity")

/** Nothing ever shows inside the reader or the player. */
fun monsterAllowedIn(activityClass: String?): Boolean =
    activityClass == null || activityClass.substringAfterLast('.') !in QuietActivities

/**
 * Whether a search over several sources really found nothing: each one finished and had no result.
 *
 * @param resultCounts one entry per source, null while it is still searching or when it failed.
 */
fun searchFoundNothing(resultCounts: List<Int?>): Boolean =
    resultCounts.isNotEmpty() && resultCounts.all { it == 0 }

private const val POKES = 4
private const val POKE_RESET_MS = 4_000L

/** Pokes play four reactions in order, and start over after a few quiet seconds. */
class PokeCycle {
    private var count = 0
    private var last = 0L

    fun next(nowMs: Long): Int {
        if (nowMs - last > POKE_RESET_MS) count = 0
        last = nowMs
        return count++ % POKES
    }
}

/** The monster takes over from the circle only on a load this long, on a space large enough for it. */
fun loaderShowsMonster(elapsedMs: Long, widthDp: Float, heightDp: Float): Boolean =
    elapsedMs >= LOADER_DELAY_MS && widthDp >= LOADER_MIN_DP && heightDp >= LOADER_MIN_DP

private const val LOADER_MIN_DP = 220f

/** The offline monster and its text are for an error with no network at all, never for a slow or failing one. */
fun showsOffline(isError: Boolean, momentsOn: Boolean, online: Boolean): Boolean = isError && momentsOn && !online
