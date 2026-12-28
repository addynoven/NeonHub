package eu.kanade.domain.ui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.ReadSubTab
import eu.kanade.domain.ui.model.readFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

/**
 * Which content types are shown.
 *
 * These are normal (backed up) preferences on purpose. Every default shows its type except Live TV, and
 * [resolveLiveDefault] keeps that one on for installs that already had it.
 */
@Inject
@SingleIn(AppScope::class)
class ModePreferences(
    preferenceStore: PreferenceStore,
) {
    val showManga: Preference<Boolean> = preferenceStore.getBoolean("show_content_manga", true)
    val showNovels: Preference<Boolean> = preferenceStore.getBoolean("show_content_novels", true)
    val showAnime: Preference<Boolean> = preferenceStore.getBoolean("show_content_anime", true)
    val showLive: Preference<Boolean> = preferenceStore.getBoolean("show_content_live", false)

    /** Whether the [showLive] switch is offered at all. See [liveAvailable]. */
    val liveUnlocked: Preference<Boolean> = preferenceStore.getBoolean("live_tv_unlocked", false)

    /** The All / Manga / Novels choice shared by the screens that mix the two. */
    val readFilter: Preference<ReadSubTab> = preferenceStore.getEnum("read_media_filter", ReadSubTab.ALL)

    private val liveDefaultResolved: Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("live_default_resolved"), false)

    /** Having it on counts too, for a restored backup that only carries [showLive]. */
    fun liveAvailable(): Boolean = liveUnlocked.get() || showLive.get()

    /**
     * Live TV used to be on unless switched off. Run once at startup: an install that predates this keeps it on.
     */
    fun resolveLiveDefault(existingInstall: Boolean) {
        if (liveDefaultResolved.get()) return
        if (existingInstall && !showLive.isSet()) showLive.set(true)
        if (showLive.get()) liveUnlocked.set(true)
        liveDefaultResolved.set(true)
    }

    fun visibility(): ContentVisibility = ContentVisibility(
        manga = showManga.get(),
        novels = showNovels.get(),
        anime = showAnime.get(),
        live = showLive.get(),
    )

    fun visibilityFlow(): Flow<ContentVisibility> = combine(
        showManga.changes(),
        showNovels.changes(),
        showAnime.changes(),
        showLive.changes(),
    ) { manga, novels, anime, live -> ContentVisibility(manga, novels, anime, live) }
        .distinctUntilChanged()

    /** What the screens filter by right now. See [readFilter]. */
    fun currentReadFilter(): ReadSubTab = visibility().readFilter(readFilter.get())

    /** [currentReadFilter] and every change to it. */
    fun readFilterFlow(): Flow<ReadSubTab> =
        combine(visibilityFlow(), readFilter.changes()) { visibility, stored -> visibility.readFilter(stored) }
            .distinctUntilChanged()

    fun setVisibility(visibility: ContentVisibility) {
        showManga.set(visibility.manga)
        showNovels.set(visibility.novels)
        showAnime.set(visibility.anime)
        showLive.set(visibility.live)
    }
}
