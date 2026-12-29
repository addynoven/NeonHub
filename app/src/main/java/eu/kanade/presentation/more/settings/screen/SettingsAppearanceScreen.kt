package eu.kanade.presentation.more.settings.screen

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.core.app.ActivityCompat
import com.materialkolor.PaletteStyle
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.StartScreen
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.domain.ui.model.setAppIcon
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.AppThemeModePreferenceWidget
import eu.kanade.presentation.more.settings.widget.AppThemePreferenceWidget
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.AppCustomThemeColorPickerRoute
import mihon.core.navigation.AppLanguageRoute
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Clock

@Serializable
data object SettingsAppearanceScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val uiPreferences = remember { context.appGraph.uiPreferences }

        return listOf(
            getThemeGroup(uiPreferences = uiPreferences),
            // KMK -->
            getAnimeInfoThemeGroup(uiPreferences = uiPreferences),
            // KMK <--
            getDisplayGroup(uiPreferences = uiPreferences),
            // SY -->
            getNavbarGroup(uiPreferences = uiPreferences),
            getForkGroup(uiPreferences = uiPreferences),
            // SY <--
        )
    }

    @Composable
    @Suppress("SpreadOperator")
    private fun getThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.current

        val themeModePref = uiPreferences.themeMode
        val themeMode by themeModePref.collectAsState()

        val appThemePref = uiPreferences.appTheme
        val appTheme by appThemePref.collectAsState()

        val amoledPref = uiPreferences.themeDarkAmoled
        val amoled by amoledPref.collectAsState()

        val customPreferenceItem = if (appTheme == AppTheme.CUSTOM) {
            listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(TLMR.strings.pref_custom_color),
                    subtitle = stringResource(TLMR.strings.custom_color_description),
                    onClick = { navigator.push(AppCustomThemeColorPickerRoute) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.customThemeStyle,
                    entries = paletteStyleEntries(),
                    title = stringResource(TLMR.strings.pref_custom_theme_style),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
            )
        } else {
            emptyList()
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_theme),
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_app_theme),
                ) {
                    Column {
                        AppThemeModePreferenceWidget(
                            value = themeMode,
                            onItemClick = {
                                themeModePref.set(it)
                                setAppCompatDelegateThemeMode(it)
                            },
                        )

                        AppThemePreferenceWidget(
                            value = appTheme,
                            amoled = amoled,
                            onItemClick = { appThemePref.set(it) },
                        )
                    }
                },
                *customPreferenceItem.toTypedArray(),
                Preference.PreferenceItem.SwitchPreference(
                    preference = amoledPref,
                    title = stringResource(MR.strings.pref_dark_theme_pure_black),
                    enabled = themeMode != ThemeMode.LIGHT,
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
            ),
        )
    }

    // KMK -->
    @Composable
    private fun paletteStyleEntries(): Map<PaletteStyle, String> {
        return mapOf(
            PaletteStyle.TonalSpot to stringResource(TLMR.strings.pref_theme_cover_based_style_tonalspot),
            PaletteStyle.Neutral to stringResource(TLMR.strings.pref_theme_cover_based_style_neutral),
            PaletteStyle.Vibrant to stringResource(TLMR.strings.pref_theme_cover_based_style_vibrant),
            PaletteStyle.Expressive to stringResource(TLMR.strings.pref_theme_cover_based_style_expressive),
            PaletteStyle.Rainbow to stringResource(TLMR.strings.pref_theme_cover_based_style_rainbow),
            PaletteStyle.FruitSalad to stringResource(TLMR.strings.pref_theme_cover_based_style_fruitsalad),
            PaletteStyle.Monochrome to stringResource(TLMR.strings.pref_theme_cover_based_style_monochrome),
            PaletteStyle.Fidelity to stringResource(TLMR.strings.pref_theme_cover_based_style_fidelity),
            PaletteStyle.Content to stringResource(TLMR.strings.pref_theme_cover_based_style_content),
        )
    }

    @Composable
    private fun getAnimeInfoThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val themeCoverBased by uiPreferences.themeCoverBased.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(TLMR.strings.pref_anime_info),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.themeCoverBased,
                    title = stringResource(TLMR.strings.pref_theme_cover_based),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.themeCoverBasedStyle,
                    entries = paletteStyleEntries(),
                    title = stringResource(TLMR.strings.pref_theme_cover_based_style),
                    enabled = themeCoverBased,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.libraryColored,
                    title = stringResource(TLMR.strings.pref_library_colored),
                    subtitle = stringResource(TLMR.strings.pref_library_colored_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.preloadLibraryColor,
                    title = stringResource(TLMR.strings.pref_preload_library_color),
                    subtitle = stringResource(TLMR.strings.pref_preload_library_color_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.usePanoramaCoverMangaInfo,
                    title = stringResource(TLMR.strings.pref_panorama_cover),
                    subtitle = stringResource(TLMR.strings.pref_panorama_cover_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.topAlignCover,
                    title = stringResource(TLMR.strings.pref_top_align_cover),
                    subtitle = stringResource(TLMR.strings.pref_top_align_cover_summary),
                ),
            ),
        )
    }
    // KMK <--

    @Composable
    private fun getDisplayGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val locale = LocalLocale.current
        val is24HourSystem = rememberIs24HourSystem()

        val now = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).toJavaLocalDateTime() }

        val dateFormat by uiPreferences.dateFormat.collectAsState()
        val formattedDateNow = remember(dateFormat) {
            UiPreferences.dateFormat(dateFormat, locale.platformLocale).format(now)
        }

        // KMK --> app icon choice, from Anikku
        val appIconContext = LocalContext.current
        val midnightMonsterUnlocked by uiPreferences.midnightMonsterUnlocked.collectAsState()
        val goldenUnlocked by uiPreferences.goldenUnlocked.collectAsState()
        LaunchedEffect(Unit) { appIconContext.appGraph.goldenUnlock.check() }
        val appIcons = listOfNotNull(
            AppIcon.DEFAULT to stringResource(MR.strings.label_default),
            AppIcon.WHITE to stringResource(TLMR.strings.app_icon_white),
            AppIcon.BLACK to stringResource(TLMR.strings.app_icon_black),
            AppIcon.RED to stringResource(TLMR.strings.app_icon_red),
            AppIcon.BLUE to stringResource(TLMR.strings.app_icon_blue),
            AppIcon.PURPLE to stringResource(TLMR.strings.app_icon_purple),
            (AppIcon.MIDNIGHT_MONSTER to stringResource(TLMR.strings.theme_midnight_monster)).takeIf {
                midnightMonsterUnlocked
            },
            (AppIcon.GOLDEN to stringResource(TLMR.strings.app_icon_golden)).takeIf { goldenUnlocked },
        ).toMap()
        // KMK <--

        val showHomeTab by uiPreferences.showHomeTab.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = listOf(
                // KMK -->
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.appIcon,
                    entries = appIcons,
                    title = stringResource(TLMR.strings.pref_app_icon),
                    onValueChanged = { newIcon ->
                        setAppIcon(appIconContext, newIcon)
                        appIconContext.toast(
                            appIconContext.stringResource(TLMR.strings.pref_app_icon_toast, appIcons[newIcon]!!),
                        )
                        true
                    },
                ),
                // KMK <--
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_app_language),
                    onClick = { navigator.push(AppLanguageRoute) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.tabletUiMode,
                    entries = TabletUiMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_tablet_ui_mode),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.startScreen,
                    entries = StartScreen.entries
                        .associateWith { stringResource(it.titleRes) }
                        .toMap(),
                    title = stringResource(AYMR.strings.pref_start_screen),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.navStyle,
                    entries = navStyleEntries(uiPreferences),
                    title = stringResource(MR.strings.pref_navigation_style),
                    onValueChanged = { true },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.monsterMoments,
                    title = stringResource(TLMR.strings.pref_monster_moments),
                    subtitle = stringResource(TLMR.strings.pref_monster_moments_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showHomeTab,
                    title = stringResource(MR.strings.pref_show_home_tab),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showHomeAdult,
                    title = stringResource(TLMR.strings.pref_home_show_adult),
                    enabled = showHomeTab,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.dateFormat,
                    entries = DateFormats
                        .associateWith {
                            val formattedDate = UiPreferences.dateFormat(it, locale.platformLocale).format(now)
                            "${it.ifEmpty { stringResource(MR.strings.label_default) }} ($formattedDate)"
                        },
                    title = stringResource(MR.strings.pref_date_format),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.timeFormat,
                    entries = TimeFormat.entries
                        .associateWith {
                            val formattedTime = UiPreferences.timeFormat(
                                it,
                                locale.platformLocale,
                                is24HourSystem,
                            ).format(now)
                            "${stringResource(it.titleRes)} ($formattedTime)"
                        },
                    title = stringResource(MR.strings.pref_time_format),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.relativeTime,
                    title = stringResource(MR.strings.pref_relative_format),
                    subtitle = stringResource(
                        MR.strings.pref_relative_format_summary,
                        stringResource(MR.strings.relative_time_today),
                        formattedDateNow,
                    ),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showEpisodeTimestamps,
                    title = stringResource(TLMR.strings.pref_show_episode_timestamp),
                    subtitle = stringResource(TLMR.strings.pref_show_episode_timestamp_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showChapterTimestamps,
                    title = stringResource(TLMR.strings.pref_show_chapter_timestamp),
                    subtitle = stringResource(TLMR.strings.pref_show_chapter_timestamp_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.imagesInDescription,
                    title = stringResource(MR.strings.pref_display_images_description),
                ),
            ),
        )
    }

    // SY -->
    @Composable
    fun getForkGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
//        val previewsRowCount by uiPreferences.previewsRowCount().collectAsState()
        // KMK -->
        val showCast by uiPreferences.showCast.collectAsState()
        // KMK <--

        return Preference.PreferenceGroup(
            stringResource(TLMR.strings.pref_category_fork),
            preferenceItems = listOf(
                // KMK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.usePanoramaCoverFlow,
                    title = stringResource(TLMR.strings.pref_panorama_cover_flow),
                    subtitle = stringResource(TLMR.strings.pref_panorama_cover_flow_summary),
                ),
                // KMK <--
//                Preference.PreferenceItem.SwitchPreference(
//                    pref = uiPreferences.expandFilters,
//                    title = stringResource(SYMR.strings.toggle_expand_search_filters),
//                ),
//                // KMK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showCast,
                    title = stringResource(TLMR.strings.pref_show_cast),
                    subtitle = stringResource(TLMR.strings.pref_show_cast_summary),
                ),
                // KMK <--
                // SY -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.recommendsInOverflow,
                    title = stringResource(TLMR.strings.put_recommends_in_overflow),
                    subtitle = stringResource(TLMR.strings.put_recommends_in_overflow_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.mergeInOverflow,
                    title = stringResource(TLMR.strings.put_merge_in_overflow),
                    subtitle = stringResource(TLMR.strings.put_merge_in_overflow_summary),
                ),
                // SY <--
//                Preference.PreferenceItem.SliderPreference(
//                    value = previewsRowCount,
//                    title = stringResource(SYMR.strings.pref_previews_row_count),
//                    subtitle = if (previewsRowCount > 0) {
//                        pluralStringResource(
//                            SYMR.plurals.row_count,
//                            previewsRowCount,
//                            previewsRowCount,
//                        )
//                    } else {
//                        stringResource(MR.strings.disabled)
//                    },
//                    min = 0,
//                    max = 10,
//                    onValueChanged = {
//                        uiPreferences.previewsRowCount().set(it)
//                        true
//                    },
//                ),
            ),
        )
    }

    /**
     * Combined, "No updates" and "No history" both leave the Recents tab in the bar, so only the one in use is offered,
     * under a name that says so.
     */
    @Composable
    private fun navStyleEntries(uiPreferences: UiPreferences): Map<NavStyle, String> {
        val combined by uiPreferences.combinedRecentsTab.collectAsState()
        val selected by uiPreferences.navStyle.collectAsState()
        val twins = listOf(NavStyle.MOVE_HISTORY_TO_MORE, NavStyle.MOVE_UPDATES_TO_MORE)
        val kept = selected.takeIf { it in twins } ?: twins.first()
        return NavStyle.entries
            .filterNot { combined && it in twins && it != kept }
            .associateWith {
                stringResource(if (combined && it == kept) TLMR.strings.pref_bottom_nav_nothing_moved else it.titleRes)
            }
    }

    @Composable
    fun getNavbarGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val combined by uiPreferences.combinedRecentsTab.collectAsState()
        // Combined, the one Recents tab is always in the bar
        val splitTabSwitches = if (combined) {
            emptyList()
        } else {
            listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showNavUpdates,
                    title = stringResource(TLMR.strings.pref_hide_updates_button),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showNavHistory,
                    title = stringResource(TLMR.strings.pref_hide_history_button),
                ),
            )
        }
        return Preference.PreferenceGroup(
            stringResource(TLMR.strings.pref_category_navbar),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.combinedRecentsTab,
                    title = stringResource(TLMR.strings.pref_combine_updates_history),
                    subtitle = stringResource(TLMR.strings.pref_combine_updates_history_summary),
                ),
            ) + splitTabSwitches + Preference.PreferenceItem.SwitchPreference(
                preference = uiPreferences.bottomBarLabels,
                title = stringResource(TLMR.strings.pref_show_bottom_bar_labels),
            ),
        )
    }
// SY <--
}

private val DateFormats = listOf(
    "", // Default
    "MM/dd/yy",
    "dd/MM/yy",
    "yyyy-MM-dd",
    "dd MMM yyyy",
    "MMM dd, yyyy",
)
