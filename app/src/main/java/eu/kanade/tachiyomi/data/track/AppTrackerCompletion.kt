package eu.kanade.tachiyomi.data.track

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import tachiyomi.domain.library.service.TrackerCompletion

@Inject
@ContributesBinding(AppScope::class)
class AppTrackerCompletion : TrackerCompletion {
    override fun isCompleted(trackerId: Long, status: Long): Boolean =
        TrackStatus.parseTrackerStatus(trackerId, status) == TrackStatus.COMPLETED
}
