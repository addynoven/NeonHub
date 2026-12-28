package eu.kanade.tachiyomi.ui.category.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.source.category.SourceCategories
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class SourceCategoriesViewModel(private val sourceCategories: SourceCategories) : ViewModel() {

    /** Null until loaded. */
    val categories: StateFlow<List<String>?> = sourceCategories.names()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    fun create(name: String) = sourceCategories.create(name.trim())

    fun rename(old: String, new: String) = sourceCategories.rename(old, new.trim())

    fun delete(name: String) = sourceCategories.delete(name)
}
