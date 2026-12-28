package eu.kanade.tachiyomi.ui.home.rows

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.util.system.toast
import mihon.app.di.appGraph
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.HomeRowType
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.util.collectAsState

/**
 * "Add to Home" for the places where saved searches and feeds are managed. `null` while the Home page is off, so
 * nothing changes there.
 */
@Composable
fun rememberAddToHome(): ((source: Long?, savedSearch: Long?) -> Unit)? {
    val context = LocalContext.current
    val graph = remember(context) { context.appGraph }
    val enabled by graph.uiPreferences.showHomeTab.collectAsState()
    if (!enabled) return null
    return remember(context) {
        { source: Long?, savedSearch: Long? ->
            val app = context.applicationContext
            graph.coroutineScope.launchIO { addToHome(app, graph.homeStore, graph.homeSources, source, savedSearch) }
            Unit
        }
    }
}

private suspend fun addToHome(
    context: Context,
    store: HomeStore,
    sources: HomeSources,
    source: Long?,
    savedSearch: Long?,
) {
    if (savedSearch != null) {
        val search = store.savedSearches().firstOrNull { it.id == savedSearch } ?: return
        store.add(HomeRowType.SEARCH, search.source, savedSearch)
    } else {
        val installed = sources.get(source ?: return) ?: return
        val type = if (installed.supportsLatest) HomeRowType.LATEST else HomeRowType.POPULAR
        store.add(type, source)
    }
    withUIContext { context.toast(TLMR.strings.home_row_added) }
}
