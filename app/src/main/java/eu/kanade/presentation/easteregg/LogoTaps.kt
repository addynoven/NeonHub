package eu.kanade.presentation.easteregg

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.util.system.toast
import mihon.app.di.appGraph
import tachiyomi.i18n.tail.TLMR

private const val TAPS_TO_UNLOCK = 7

/** Returns the click handler for the About logo. */
@Composable
fun rememberLogoTaps(): () -> Unit {
    val context = LocalContext.current
    var taps by remember { mutableIntStateOf(0) }
    return {
        val unlocked = context.appGraph.uiPreferences.midnightMonsterUnlocked
        if (!unlocked.get() && ++taps >= TAPS_TO_UNLOCK) {
            unlocked.set(true)
            context.toast(TLMR.strings.midnight_monster_unlocked)
        }
    }
}
