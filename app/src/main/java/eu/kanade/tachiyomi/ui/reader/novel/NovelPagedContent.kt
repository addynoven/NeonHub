package eu.kanade.tachiyomi.ui.reader.novel

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Room kept above and below a page for the system bars and the progress number. */
val NovelPagePaddingTop = 56.dp
val NovelPagePaddingBottom = 56.dp

/** The vertical padding every paragraph is drawn with. */
val NovelParagraphPadding = 4.dp

/**
 * Lays out [paragraphs] with [style] and cuts them into pages of [viewport]. Empty until the viewport
 * is known.
 */
@Composable
fun rememberNovelPages(
    paragraphs: List<String>,
    header: String,
    style: TextStyle,
    headerStyle: TextStyle,
    viewport: IntSize,
    sidePadding: Dp,
    paragraphSpacing: Dp,
): List<List<NovelSegment>> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val merged = LocalTextStyle.current.merge(style)
    val mergedHeader = LocalTextStyle.current.merge(headerStyle)
    return remember(paragraphs, header, merged, mergedHeader, viewport, sidePadding, paragraphSpacing, density) {
        with(density) {
            val width = viewport.width - (sidePadding * 2).roundToPx()
            val height = viewport.height - (NovelPagePaddingTop + NovelPagePaddingBottom).toPx()
            if (paragraphs.isEmpty() || width <= 0 || height <= 0f) return@remember emptyList()
            val constraints = Constraints(maxWidth = width)
            val lines = paragraphs.map { paragraph ->
                val layout = measurer.measure(paragraph, merged, constraints = constraints)
                List(layout.lineCount) {
                    NovelLine(
                        start = layout.getLineStart(it),
                        end = layout.getLineEnd(it),
                        height = layout.getLineBottom(it) - layout.getLineTop(it),
                    )
                }
            }
            val headerHeight = measurer.measure(header, mergedHeader, constraints = constraints).size.height +
                (12.dp + paragraphSpacing).toPx()
            NovelPagination.paginate(
                paragraphs = lines,
                pageHeight = height,
                spacing = paragraphSpacing.toPx(),
                padding = (NovelParagraphPadding * 2).toPx(),
                headerHeight = headerHeight,
            )
        }
    }
}

/** A pager in the direction of [mode]. The page after the last text page is [page]'s to fill. */
@Composable
fun NovelPager(
    mode: NovelReadingMode,
    state: PagerState,
    modifier: Modifier = Modifier,
    page: @Composable (Int) -> Unit,
) {
    if (mode == NovelReadingMode.PAGED_VERTICAL) {
        VerticalPager(state = state, modifier = modifier) { page(it) }
    } else {
        HorizontalPager(
            state = state,
            modifier = modifier,
            reverseLayout = mode == NovelReadingMode.PAGED_RIGHT_TO_LEFT,
        ) { page(it) }
    }
}

/** Reading mode and tap zone choices for the reader's settings sheet. */
@Composable
fun ColumnScope.NovelPagedSettings(preferences: NovelPagedPreferences, readerPreferences: ReaderPreferences) {
    val mode by preferences.readingMode.collectAsState()
    SettingsChipRow(MR.strings.pref_category_reading_mode) {
        NovelReadingMode.entries.forEach {
            FilterChip(
                selected = mode == it,
                onClick = { preferences.readingMode.set(it) },
                label = { Text(stringResource(it.titleRes)) },
            )
        }
    }

    val navigationMode by preferences.navigationMode.collectAsState()
    SettingsChipRow(MR.strings.pref_viewer_nav) {
        ReaderPreferences.TapZones.forEachIndexed { index, titleRes ->
            FilterChip(
                selected = navigationMode == index,
                onClick = { preferences.navigationMode.set(index) },
                label = { Text(stringResource(titleRes)) },
            )
        }
    }

    val inverted by preferences.tappingInverted.collectAsState()
    SettingsChipRow(MR.strings.pref_read_with_tapping_inverted) {
        ReaderPreferences.TappingInvertMode.entries.forEach {
            FilterChip(
                selected = inverted == it,
                onClick = { preferences.tappingInverted.set(it) },
                label = { Text(stringResource(it.titleRes)) },
            )
        }
    }

    CheckboxItem(
        label = stringResource(TLMR.strings.pref_smaller_tap_zone),
        pref = readerPreferences.smallerTapZone,
    )
}
