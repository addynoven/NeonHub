package exh.util

import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Komikku's: each request waits a little longer than the one before, up to [max]. */
class ThrottleManager(
    private val max: Duration = 5.5.seconds,
    private val inc: Duration = 20.milliseconds,
    private val initial: Duration = 1.seconds,
) {
    private var lastThrottleTime = Duration.ZERO
    private var throttleTime = initial

    suspend fun throttle() {
        val timeDiff = System.currentTimeMillis().milliseconds - lastThrottleTime
        if (timeDiff < throttleTime) delay(throttleTime - timeDiff)
        if (throttleTime < max) throttleTime += inc
        lastThrottleTime = System.currentTimeMillis().milliseconds
    }
}
