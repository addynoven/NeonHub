package neonmanga.feature.mascot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import mihon.app.di.appGraph

/**
 * On a title page: notices that the last chapter or episode was done while the page was left for the
 * reader or the player, and plays the big one once per title.
 *
 * @param key unique per title, across manga and anime.
 * @param numbersAndDone every chapter or episode: its number and whether it is read or seen.
 */
@Composable
fun FinishedSeriesMoment(
    key: String,
    title: String,
    completed: Boolean,
    numbersAndDone: List<Pair<Double, Boolean>>,
    incognito: suspend () -> Boolean,
) {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.uiPreferences }
    val on = monsterMomentsOn()
    val done = remember(numbersAndDone) { allDone(numbersAndDone) }
    // Null until the page has been left.
    var doneWhenLeft by rememberSaveable(key) { mutableStateOf<Boolean?>(null) }
    var back by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        doneWhenLeft = done
        back = false
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { back = true }

    LaunchedEffect(back, done) {
        val before = doneWhenLeft
        if (!back || before == null) return@LaunchedEffect
        val played = preferences.monsterFinished
        val finished = justFinishedSeries(
            doneBeforeLeaving = before,
            doneNow = done,
            completed = completed,
            alreadyPlayed = key in played.get(),
            incognito = context.appGraph.basePreferences.incognitoMode.get() || incognito(),
        )
        if (on && finished && MonsterEvents.offer(MonsterMoment.FinishedSeries, title)) {
            played.set(played.get() + key)
            doneWhenLeft = done
        }
    }
}
