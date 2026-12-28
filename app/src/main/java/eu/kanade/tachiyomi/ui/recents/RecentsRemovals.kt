package eu.kanade.tachiyomi.ui.recents

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * One undo snackbar for history removals. A selection of anime and manga is removed by two view models; showing each
 * on its own would settle the first as soon as the second arrived.
 */
class RecentsRemovals(
    private val scope: CoroutineScope,
    private val host: SnackbarHostState,
) {
    private class Removal(val undo: () -> Unit, val commit: () -> Unit)

    private val pending = mutableListOf<Removal>()
    private var snackbar: Job? = null

    fun add(message: String, undoLabel: String, undo: () -> Unit, commit: () -> Unit) {
        pending += Removal(undo, commit)
        snackbar?.cancel()
        snackbar = scope.launch {
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(message, undoLabel, duration = SnackbarDuration.Short)
            settle(undone = result == SnackbarResult.ActionPerformed)
        }
    }

    /** Removes for good what can no longer be undone, because the screen is being left. */
    fun flush() = settle(undone = false)

    private fun settle(undone: Boolean) {
        val removals = pending.toList()
        pending.clear()
        removals.forEach { if (undone) it.undo() else it.commit() }
    }
}

/** Shows [message] unless it is already up, so that two view models finishing one action say it once. */
suspend fun SnackbarHostState.showOnce(message: String) {
    if (currentSnackbarData?.visuals?.message != message) showSnackbar(message)
}
