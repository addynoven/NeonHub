package neonmanga.feature.mascot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The app wide queue of moments: whoever has one offers it, [MonsterOverlays] plays it. */
object MonsterEvents {
    private val stage = MonsterStage()

    var playing by mutableStateOf<MonsterMoment?>(null)
        private set

    fun offer(moment: MonsterMoment): Boolean {
        if (!stage.offer(moment)) return false
        playing = moment
        return true
    }

    fun finish(moment: MonsterMoment) {
        stage.finish(moment)
        playing = stage.current
    }
}
