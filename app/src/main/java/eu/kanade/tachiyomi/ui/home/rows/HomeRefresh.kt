package eu.kanade.tachiyomi.ui.home.rows

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** How long the spinner stays at least: one that ends within a frame can be left hanging on the page. */
private const val MIN_REFRESH_MILLIS = 500L

/** Runs [fetches] together. [setRefreshing] is `true` until the last one is over, however it ends. */
internal suspend fun refreshHome(fetches: List<suspend () -> Unit>, setRefreshing: (Boolean) -> Unit) {
    setRefreshing(true)
    try {
        supervisorScope {
            launch { delay(MIN_REFRESH_MILLIS) }
            fetches.forEach { fetch ->
                launch {
                    try {
                        fetch()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        logcat(LogPriority.WARN, e) { "Home refresh failed" }
                    }
                }
            }
        }
    } finally {
        setRefreshing(false)
    }
}
