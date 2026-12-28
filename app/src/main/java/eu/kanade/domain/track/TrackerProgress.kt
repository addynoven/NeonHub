package eu.kanade.domain.track

/**
 * KMK: what a tracker's progress marks as done here. [inSourceOrder] starts at the first item; only the
 * run whose numbers keep going up is taken, so names such as "Volume 2 Chapter 1" stop it early instead of
 * marking the wrong items.
 */
fun <T> itemsBehindTracker(
    inSourceOrder: List<T>,
    trackerProgress: Double,
    number: (T) -> Double,
    done: (T) -> Boolean,
): List<T> {
    // Nothing is marked for an entry that is only planned
    if (trackerProgress <= 0.0) return emptyList()
    var previous = 0.0
    return inSourceOrder
        .takeWhile {
            val current = number(it)
            (current >= previous && current <= trackerProgress).also { previous = current }
        }
        .filterNot(done)
}
