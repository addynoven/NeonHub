package eu.kanade.tachiyomi.ui.library.recs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.related.BatchRecommendationsRunner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tachiyomi.domain.related.service.RankedRecommendation

/** Recommendations for many library entries at once. Adapted from Anikku's batch recommendation search. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BatchRecommendationsViewModel(private val runner: BatchRecommendationsRunner) : ViewModel() {

    sealed interface State {
        data object Idle : State
        data class Running(val current: Int, val total: Int, val title: String) : State
        data class Done(val results: List<RankedRecommendation>) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private var job: Job? = null
    private var startedFor: Pair<Boolean, List<Long>>? = null

    /** Starts the search once for these entries; opening the screen again for the same ones keeps the answer. */
    fun start(anime: Boolean, ids: List<Long>) {
        if (startedFor == anime to ids) return
        startedFor = anime to ids
        job?.cancel()
        _state.value = State.Running(0, ids.size, "")
        job = viewModelScope.launch {
            runner.run(anime, ids, hideLibrary = true) {
                _state.value = when (it) {
                    is BatchRecommendationsRunner.Progress.Running -> State.Running(it.current, it.total, it.title)
                    is BatchRecommendationsRunner.Progress.Done -> State.Done(it.results)
                }
            }
        }
    }
}
