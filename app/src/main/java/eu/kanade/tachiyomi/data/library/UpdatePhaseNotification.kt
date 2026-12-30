package eu.kanade.tachiyomi.data.library

import android.content.Context
import androidx.core.app.NotificationCompat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.tail.TLMR

/**
 * Turns the library update's progress notification into the one for a phase after the checks. Titles
 * named while checking are removed.
 */
fun NotificationCompat.Builder.showPhase(
    context: Context,
    phase: LibraryUpdatePhase,
    done: Int,
    total: Int,
): NotificationCompat.Builder {
    setStyle(null)
    return if (phase == LibraryUpdatePhase.DETAILS && !isCountFinished(done, total)) {
        setContentTitle(context.stringResource(TLMR.strings.progress_loading_details))
        setContentText(context.stringResource(TLMR.strings.progress_count_of, done, total))
        setProgress(total, done, false)
    } else {
        setContentTitle(context.stringResource(TLMR.strings.progress_finishing))
        setContentText(null)
        setProgress(0, 0, true)
    }
}
