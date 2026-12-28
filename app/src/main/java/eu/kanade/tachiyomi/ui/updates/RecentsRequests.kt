package eu.kanade.tachiyomi.ui.updates

import eu.kanade.domain.ui.model.RecentsRequest
import kotlinx.coroutines.channels.Channel

/** The page a shortcut, notification or start screen asked for, waiting for [RecentsTab] to be shown. */
val recentsRequests = Channel<RecentsRequest>(Channel.CONFLATED)
