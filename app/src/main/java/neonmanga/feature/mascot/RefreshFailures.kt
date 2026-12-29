package neonmanga.feature.mascot

/** A title screen says so when its refresh failed, so the paw does not act as if there was just nothing new. */
object RefreshFailures {
    var count = 0
        private set

    fun mark() {
        count++
    }
}
