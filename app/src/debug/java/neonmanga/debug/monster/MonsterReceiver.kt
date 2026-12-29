package neonmanga.debug.monster

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import neonmanga.feature.mascot.MonsterEvents
import neonmanga.feature.mascot.MonsterMoment

/**
 * Debug-only. `adb shell am broadcast -n <pkg>/neonmanga.debug.monster.MonsterReceiver --es moment WhatsNew`
 * plays a moment over the open app, so it can be photographed without waiting for its real cause.
 */
class MonsterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("moment")
        val moment = MonsterMoment.entries.firstOrNull { it.name == name } ?: return
        MonsterEvents.offer(moment, intent.getStringExtra("title") ?: "Frieren")
    }
}
