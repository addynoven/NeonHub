package eu.kanade.domain.ui

import android.text.format.DateFormat
import com.materialkolor.PaletteStyle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.history.HistoryLayout
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.RecentsChip
import eu.kanade.domain.ui.model.RecentsSection
import eu.kanade.domain.ui.model.StartScreen
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.isDynamicColorAvailable
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.util.system.logcat
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

@Inject
@SingleIn(AppScope::class)
class UiPreferences(
    preferenceStore: PreferenceStore,
) {

    val appIcon: Preference<AppIcon> = preferenceStore.getEnum("pref_app_icon", AppIcon.DEFAULT)

    val midnightMonsterUnlocked: Preference<Boolean> = preferenceStore.getBoolean(
        "easter_midnight_monster_unlocked",
        false,
    )

    val goldenUnlocked: Preference<Boolean> = preferenceStore.getBoolean("easter_golden_unlocked", false)

    /** Epoch millis of the first install, kept here so it follows a backup to a new phone. */
    val installedAt: Preference<Long> = preferenceStore.getLong("easter_installed_at", 0)

    val birthdaysCelebrated: Preference<Int> = preferenceStore.getInt("easter_birthdays_celebrated", 0)

    /** Settings, Appearance: the monster shows up for small moments. */
    val monsterMoments: Preference<Boolean> = preferenceStore.getBoolean("monster_moments", true)

    /** The last version the monster's what's new card was shown or skipped for. */
    val monsterWhatsNewSeen: Preference<Int> =
        preferenceStore.getInt(Preference.appStateKey("monster_whats_new_seen"), 0)

    /** Titles the finished series moment already played for. */
    val monsterFinished: Preference<Set<String>> = preferenceStore.getStringSet("monster_finished_series", emptySet())

    val peekPulls: Preference<Int> = preferenceStore.getInt(Preference.appStateKey("monster_peek_pulls"), 0)
    val peekLastRare: Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("monster_peek_last_rare"), false)

    val themeMode: Preference<ThemeMode> = preferenceStore.getEnum("pref_theme_mode_key", ThemeMode.SYSTEM)

    val appTheme: Preference<AppTheme> = preferenceStore.getEnum(
        "pref_app_theme",
        if (DeviceUtil.isDynamicColorAvailable) {
            AppTheme.MONET
        } else {
            AppTheme.DEFAULT
        },
    )

    val colorTheme: Preference<Int> = preferenceStore.getInt("pref_color_theme", 0)

    val themeDarkAmoled: Preference<Boolean> = preferenceStore.getBoolean("pref_theme_dark_amoled_key", false)
    val imagesInDescription: Preference<Boolean> = preferenceStore.getBoolean("pref_render_images_description", true)

    val relativeTime: Preference<Boolean> = preferenceStore.getBoolean("relative_time_v2", true)

    val dateFormat: Preference<String> = preferenceStore.getString("app_date_format", "")

    val timeFormat: Preference<TimeFormat> = preferenceStore.getEnum("app_time_format", TimeFormat.FOLLOW_LANGUAGE)

    val showEpisodeTimestamps: Preference<Boolean> =
        preferenceStore.getBoolean("pref_show_episode_release_timestamp", true)

    val showChapterTimestamps: Preference<Boolean> =
        preferenceStore.getBoolean("pref_show_chapter_release_timestamp", true)

    val tabletUiMode: Preference<TabletUiMode> = preferenceStore.getEnum("tablet_ui_mode", TabletUiMode.AUTOMATIC)

    val startScreen: Preference<StartScreen> = preferenceStore.getEnum("start_screen", StartScreen.HOME)

    val historyLayout: Preference<HistoryLayout> = preferenceStore.getEnum("history_layout", HistoryLayout.Detailed)

    val navStyle: Preference<NavStyle> = preferenceStore.getEnum("bottom_rail_nav_style", NavStyle.MOVE_HISTORY_TO_MORE)

    // SY -->
    val showNavUpdates: Preference<Boolean> = preferenceStore.getBoolean("pref_show_updates_button", true)
    val showNavHistory: Preference<Boolean> = preferenceStore.getBoolean("pref_show_history_button", true)
    val showHomeTab: Preference<Boolean> = preferenceStore.getBoolean("pref_show_home_tab", false)
    val showHomeAdult: Preference<Boolean> = preferenceStore.getBoolean("pref_home_show_adult", false)
    val showHomeForYou: Preference<Boolean> = preferenceStore.getBoolean("pref_home_for_you", true)

    /** Titles whose related titles only "For you" asked for, each [homeForYouSeedKey]; the top of Home skips them. */
    val homeForYouFetched: Preference<Set<String>> = preferenceStore.getStringSet("home_for_you_fetched", emptySet())

    fun homeForYouSeedKey(isAnime: Boolean, id: Long): String = "${if (isAnime) "anime" else "manga"}:$id"

    /** Decides the order of new "For you" rows; pulling to refresh changes it. */
    val homeForYouSeed: Preference<Long> = preferenceStore.getLong("home_for_you_seed", 0)
    val bottomBarLabels: Preference<Boolean> = preferenceStore.getBoolean("pref_show_bottom_bar_labels", true)
    val hideFeedTab: Preference<Boolean> = preferenceStore.getBoolean("hide_latest_tab", false)
    val feedTabInFront: Preference<Boolean> = preferenceStore.getBoolean("latest_tab_position", false)
    val expandFilters: Preference<Boolean> = preferenceStore.getBoolean("eh_expand_filters", false)
    val useNewSourceNavigation: Preference<Boolean> = preferenceStore.getBoolean("use_new_source_navigation", true)

    val homeMediaFilter: Preference<Int> = preferenceStore.getInt("home_media_filter", 0)
    val homeAutoScrollHero: Preference<Boolean> = preferenceStore.getBoolean("home_auto_scroll_hero", true)
    val homeHeroSource: Preference<Int> = preferenceStore.getInt("home_hero_source", 0)
    val homeItemsPerSection: Preference<Int> = preferenceStore.getInt("home_items_per_section", 12)
    val homeHideCompleted: Preference<Boolean> = preferenceStore.getBoolean("home_hide_completed", false)
    val homeEnableTmdb: Preference<Boolean> = preferenceStore.getBoolean("home_enable_tmdb", true)
    val homeEnableAnilist: Preference<Boolean> = preferenceStore.getBoolean("home_enable_anilist", true)

    val homeShowFeatured: Preference<Boolean> = preferenceStore.getBoolean("home_show_featured", true)
    val homeShowContinue: Preference<Boolean> = preferenceStore.getBoolean("home_show_continue", true)
    val homeShowBecauseYouWatched: Preference<Boolean> = preferenceStore.getBoolean(
        "home_show_because_you_watched",
        true,
    )
    val homeShowRecommended: Preference<Boolean> = preferenceStore.getBoolean("home_show_recommended", true)
    val homeShowPopularAnime: Preference<Boolean> = preferenceStore.getBoolean("home_show_popular_anime", true)
    val homeShowPopularManga: Preference<Boolean> = preferenceStore.getBoolean("home_show_popular_manga", true)
    val homeShowPopularMovies: Preference<Boolean> = preferenceStore.getBoolean("home_show_popular_movies", true)
    val homeShowPopularSeries: Preference<Boolean> = preferenceStore.getBoolean("home_show_popular_series", true)

    // SY <--
    // KMK -->
    val showHomeOnRelatedAnimes: Preference<Boolean> = preferenceStore.getBoolean("show_home_on_related_animes", true)

    val showCast: Preference<Boolean> = preferenceStore.getBoolean("show_cast", true)

    // KMK - Cover-based theme -->
    val customThemeStyle: Preference<PaletteStyle> =
        preferenceStore.getEnum("pref_custom_theme_style_key", PaletteStyle.Fidelity)

    val themeCoverBased: Preference<Boolean> =
        preferenceStore.getBoolean("pref_theme_cover_based_key", true)

    val themeCoverBasedStyle: Preference<PaletteStyle> =
        preferenceStore.getEnum("pref_theme_cover_based_style_key", PaletteStyle.Vibrant)

    /** Fill the cover colors of library entries while the library is browsed, instead of when an entry is opened. */
    val preloadLibraryColor: Preference<Boolean> =
        preferenceStore.getBoolean("pref_preload_library_color_key", true)

    /** Tint library, updates and history tiles with the colors of their covers. */
    val libraryColored: Preference<Boolean> =
        preferenceStore.getBoolean("pref_library_colored_key", true)

    val usePanoramaCoverMangaInfo: Preference<Boolean> =
        preferenceStore.getBoolean("use_panorama_cover_manga_info", false)

    /** Widen wide covers in the rows of search results, feeds and related titles. */
    val usePanoramaCoverFlow: Preference<Boolean> =
        preferenceStore.getBoolean("use_panorama_cover_flow", false)

    // SY: whether these entry page actions stay in the overflow menu instead of getting a button
    val recommendsInOverflow: Preference<Boolean> =
        preferenceStore.getBoolean("recommends_in_overflow", false)

    val mergeInOverflow: Preference<Boolean> =
        preferenceStore.getBoolean("merge_in_overflow", true)

    val topAlignCover: Preference<Boolean> =
        preferenceStore.getBoolean("top_align_cover", false)

    // Power-user opt-in toggles (off by default)
    val collapsibleCategories: Preference<Boolean> =
        preferenceStore.getBoolean("power_collapsible_categories", false)

    val dynamicShortcuts: Preference<Boolean> =
        preferenceStore.getBoolean("power_dynamic_shortcuts", false)

    val fillerTags: Preference<Boolean> =
        preferenceStore.getBoolean("power_filler_tags", false)

    val combinedRecentsTab: Preference<Boolean> =
        preferenceStore.getBoolean("power_combined_recents_tab", true)

    /** The side of Recents opened last. */
    val recentsLastSection: Preference<RecentsSection> =
        preferenceStore.getEnum(Preference.appStateKey("recents_last_section"), RecentsSection.UPDATES)

    val recentsChip: Preference<RecentsChip> = preferenceStore.getEnum("recents_chip", RecentsChip.ALL)

    /** Recents as a grid of cover cards instead of the list. */
    val recentsCards: Preference<Boolean> = preferenceStore.getBoolean("recents_cards", false)

    val browseFastScroller: Preference<Boolean> =
        preferenceStore.getBoolean("power_browse_fast_scroller", false)
    // KMK <--

    companion object {
        fun dateFormat(format: String, locale: Locale = Locale.getDefault()): DateTimeFormatter = when (format) {
            "" -> DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
            else -> DateTimeFormatter.ofPattern(format, locale)
        }

        fun timeFormat(timeFormat: TimeFormat, locale: Locale, is24HourSystem: Boolean): DateTimeFormatter {
            val use24Hours = when (timeFormat) {
                TimeFormat.FOLLOW_LANGUAGE -> {
                    return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
                }

                TimeFormat.FOLLOW_SYSTEM -> is24HourSystem

                TimeFormat.HOURS_24 -> true

                TimeFormat.HOURS_12 -> false
            }

            val skeleton = if (use24Hours) "Hm" else "hm"
            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            return try {
                DateTimeFormatter.ofPattern(pattern, locale)
            } catch (e: IllegalArgumentException) {
                val fallbackPattern = if (use24Hours) "HH:mm" else "h:mm a"
                logcat(LogPriority.ERROR, e) {
                    "Failed to apply best pattern ('$pattern'), falling back to '$fallbackPattern'"
                }
                DateTimeFormatter.ofPattern(fallbackPattern, locale)
            }
        }

        fun dateTimeFormat(
            dateFormat: String,
            timeFormat: TimeFormat,
            locale: Locale,
            is24HourSystem: Boolean,
        ): DateTimeFormatter {
            return DateTimeFormatterBuilder()
                .append(dateFormat(dateFormat, locale))
                .appendLiteral(' ')
                .append(timeFormat(timeFormat, locale, is24HourSystem))
                .toFormatter(locale)
        }
    }
}
