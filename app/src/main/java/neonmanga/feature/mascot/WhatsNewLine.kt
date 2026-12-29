package neonmanga.feature.mascot

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.tail.TLMR

/** One thing the card tells. [turnsOnHome] gives it the button that turns the Home page on. */
class WhatsNewLine(val title: StringResource, val body: StringResource, val turnsOnHome: Boolean = false)

/** The version whose card [versionCode] shows: 170 has nothing new to say and passes on the one of 169. */
fun whatsNewCardOf(versionCode: Int): Int = if (versionCode == 170) 169 else versionCode

/**
 * What the card says after an update to [versionCode], bundled with the app: it asks no network. A
 * version without an entry shows nothing. Keep an entry to two or three lines.
 */
fun whatsNewFor(versionCode: Int): List<WhatsNewLine>? = when (whatsNewCardOf(versionCode)) {
    169 -> listOf(
        WhatsNewLine(TLMR.strings.whats_new_recents_title, TLMR.strings.whats_new_recents_body),
        WhatsNewLine(TLMR.strings.whats_new_tracking_title, TLMR.strings.whats_new_tracking_body),
        WhatsNewLine(TLMR.strings.whats_new_home_title, TLMR.strings.whats_new_home_body, turnsOnHome = true),
    )

    171 -> listOf(
        WhatsNewLine(TLMR.strings.whats_new_for_you_title, TLMR.strings.whats_new_for_you_body, turnsOnHome = true),
        WhatsNewLine(TLMR.strings.whats_new_updates_title, TLMR.strings.whats_new_updates_body),
        WhatsNewLine(TLMR.strings.whats_new_suggestions_title, TLMR.strings.whats_new_suggestions_body),
    )

    172 -> listOf(
        WhatsNewLine(TLMR.strings.whats_new_rename_title, TLMR.strings.whats_new_rename_body),
        WhatsNewLine(
            TLMR.strings.whats_new_home_first_title,
            TLMR.strings.whats_new_home_first_body,
            turnsOnHome = true,
        ),
        WhatsNewLine(TLMR.strings.whats_new_reanime_title, TLMR.strings.whats_new_reanime_body),
    )

    else -> null
}
