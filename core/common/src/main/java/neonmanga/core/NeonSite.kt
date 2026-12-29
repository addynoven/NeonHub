package neonmanga.core

/**
 * Every page of the project website the app links to. A rename or a move of the site only changes [BASE].
 */
object NeonSite {
    /** The shown name, for texts built in code; screens use the `app_name` string. */
    const val NAME = "iKKi"

    const val BASE = "https://addynoven.github.io/ikki"

    const val GETTING_STARTED = "$BASE/docs/guides/getting-started"
    const val TRACKING = "$BASE/docs/guides/tracking"
    const val SOURCE_MIGRATION = "$BASE/docs/guides/source-migration"
    const val CUSTOM_BUTTONS = "$BASE/docs/guides/player-settings/custom-buttons"
    const val LOCAL_ANIME = "$BASE/docs/guides/local-source/#anime"
    const val LOCAL_MANGA = "$BASE/docs/guides/local-source/#manga"

    const val TROUBLESHOOTING = "$BASE/docs/guides/troubleshooting/"
    const val CLOUDFLARE = "$TROUBLESHOOTING#cloudflare"

    const val STORAGE = "$BASE/docs/faq/storage"
    const val UPCOMING = "$BASE/docs/faq/updates/upcoming"
    const val BULK_UPDATE_WARNING = "$BASE/docs/faq/library#why-am-i-warned-about-large-bulk-updates-and-downloads"

    const val TRANSLATE = "$BASE/docs/contribute#translation"
    const val PRIVACY = "$BASE/privacy/"
}
