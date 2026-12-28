package eu.kanade.tachiyomi.ui.category.genre

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.SortTags
import kotlin.time.Duration.Companion.seconds

/** The tags the library is sorted by. Adapted from TachiyomiSY's SortTagScreenModel (via Komikku/Anikku). */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class SortTagsViewModel(private val libraryPreferences: LibraryPreferences) : ViewModel() {

    /** Null until loaded. */
    val tags: StateFlow<List<String>?> = libraryPreferences.sortTagsForLibrary.changes()
        .map { SortTags.parse(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    /** False when the tag is blank or already there. */
    fun create(tag: String): Boolean {
        val updated = SortTags.add(current(), tag) ?: return false
        save(updated)
        return true
    }

    fun delete(tag: String) = save(SortTags.remove(current(), tag))

    fun move(tag: String, newPosition: Int) = save(SortTags.move(current(), tag, newPosition))

    private fun current() = SortTags.parse(libraryPreferences.sortTagsForLibrary.get())

    private fun save(tags: List<String>) = libraryPreferences.sortTagsForLibrary.set(SortTags.encode(tags))
}
