package eu.kanade.tachiyomi.ui.reader.novel

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.TappingInvertMode
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.DisabledNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.EdgeNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.KindlishNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.LNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.RightAndLeftNavigation
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

enum class NovelReadingMode(val titleRes: StringResource) {
    SCROLL(TLMR.strings.novel_mode_scroll),
    PAGED_LEFT_TO_RIGHT(MR.strings.left_to_right_viewer),
    PAGED_RIGHT_TO_LEFT(MR.strings.right_to_left_viewer),
    PAGED_VERTICAL(MR.strings.vertical_viewer),
    ;

    val isPaged: Boolean get() = this != SCROLL
}

/** Reading mode and tap zones of the novel reader. The defaults keep it scrolling with no tap zones. */
class NovelPagedPreferences(preferenceStore: PreferenceStore) {
    val readingMode = preferenceStore.getEnum("novel_reader_reading_mode", NovelReadingMode.SCROLL)
    val navigationMode = preferenceStore.getInt("novel_reader_navigation_mode", 0)
    val tappingInverted = preferenceStore.getEnum("novel_reader_tapping_inverted", TappingInvertMode.NONE)
}

/** The manga reader's tap zones, with the same numbers: 0 is what suits the reading mode. */
fun novelNavigation(mode: NovelReadingMode, navigationMode: Int, inverted: TappingInvertMode): ViewerNavigation {
    val reversed = mode == NovelReadingMode.PAGED_RIGHT_TO_LEFT
    return when (navigationMode) {
        1 -> LNavigation(inverted, reversed)

        2 -> KindlishNavigation(inverted, reversed)

        3 -> EdgeNavigation(inverted, reversed)

        4 -> RightAndLeftNavigation(inverted, reversed)

        5 -> DisabledNavigation(inverted, reversed)

        else -> when (mode) {
            NovelReadingMode.SCROLL -> DisabledNavigation(inverted, reversed)
            NovelReadingMode.PAGED_VERTICAL -> LNavigation(inverted, reversed)
            else -> RightAndLeftNavigation(inverted, reversed)
        }
    }
}
