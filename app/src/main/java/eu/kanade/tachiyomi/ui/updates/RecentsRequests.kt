package eu.kanade.tachiyomi.ui.updates

import eu.kanade.domain.ui.model.RecentsRequest
import kotlinx.coroutines.channels.Channel

/** The side a shortcut, notification or start screen asked for, waiting for the Recents screen to be shown. */
val recentsRequests = Channel<RecentsRequest>(Channel.CONFLATED)
