package eu.kanade.tachiyomi.ui.category.biometric

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.seconds

/** A time range with the text it is shown as. Adapted from TachiyomiSY's BiometricTimesScreenModel (via Anikku). */
data class TimeRangeItem(val timeRange: TimeRange, val formattedString: String)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class LockTimesViewModel(
    private val preferences: SecurityPreferences,
    private val application: Application,
) : ViewModel() {

    /** Null until loaded. */
    val timeRanges: StateFlow<List<TimeRangeItem>?> = preferences.authenticatorTimeRanges.changes()
        .map { set ->
            set.mapNotNull(TimeRange::fromPreferenceString)
                .sortedBy { it.toPreferenceString() }
                .map { TimeRangeItem(it, it.getFormattedString(application)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    /** Set to true when the last add was refused because it overlaps another one; the screen shows it once. */
    val conflict = MutableStateFlow(false)

    fun create(timeRange: TimeRange) {
        val current = timeRanges.value.orEmpty()
        if (current.any { timeRange.conflictsWith(it.timeRange) }) {
            conflict.value = true
            return
        }
        preferences.authenticatorTimeRanges.set(
            preferences.authenticatorTimeRanges.get() + timeRange.toPreferenceString(),
        )
    }

    fun delete(item: TimeRangeItem) {
        preferences.authenticatorTimeRanges.set(
            preferences.authenticatorTimeRanges.get() - item.timeRange.toPreferenceString(),
        )
    }
}
