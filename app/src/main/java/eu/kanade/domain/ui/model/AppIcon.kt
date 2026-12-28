package eu.kanade.domain.ui.model

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

// From Anikku's AppIcon.kt. The icons are Neon Hub's own, in other colours.
enum class AppIcon(val aliasName: String) {
    DEFAULT("eu.kanade.tachiyomi.ui.main.MainActivityDefault"),
    WHITE("eu.kanade.tachiyomi.ui.main.MainActivityWhite"),
    BLACK("eu.kanade.tachiyomi.ui.main.MainActivityBlack"),
    RED("eu.kanade.tachiyomi.ui.main.MainActivityRed"),
    BLUE("eu.kanade.tachiyomi.ui.main.MainActivityBlue"),
    PURPLE("eu.kanade.tachiyomi.ui.main.MainActivityPurple"),

    // Only offered once unlocked.
    MIDNIGHT_MONSTER("eu.kanade.tachiyomi.ui.main.MainActivityMidnightMonster"),
    GOLDEN("eu.kanade.tachiyomi.ui.main.MainActivityGolden"),
}

fun setAppIcon(context: Context, appIcon: AppIcon) {
    val pm = context.packageManager
    val packageName = context.packageName

    // Enable the selected alias before disabling the others, so a launcher entry always exists.
    for (icon in AppIcon.entries.sortedBy { it != appIcon }) {
        val newState = if (icon == appIcon) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }

        pm.setComponentEnabledSetting(
            ComponentName(packageName, icon.aliasName),
            newState,
            PackageManager.DONT_KILL_APP,
        )
    }
}
