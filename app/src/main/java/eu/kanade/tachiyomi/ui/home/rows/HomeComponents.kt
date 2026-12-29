package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.entries.components.ItemCover
import eu.kanade.presentation.library.components.EntryCompactGridItem
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.formatEpisodeNumber
import tachiyomi.domain.home.BecauseLabel
import tachiyomi.domain.home.DisplayTitle
import tachiyomi.domain.home.ForYouCandidate
import tachiyomi.domain.home.ForYouKind
import tachiyomi.domain.home.HomeRowType
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Puts the covers on the same left edge as the banner and the row titles: a compact grid item already keeps 4dp around
 * its cover.
 */
val HomeCoverEdge = 12.dp

@Composable
fun HomeCover(card: HomeCard, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: () -> Unit = onClick) {
    Box(modifier = modifier) {
        EntryCompactGridItem(
            coverData = card.cover,
            title = DisplayTitle.of(card.title),
            coverBadgeStart = {
                card.label?.let { Badge(text = stringResource(it.title)) }
            },
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

private val BecauseLabel.title
    get() = when (this) {
        BecauseLabel.SEQUEL -> TLMR.strings.home_label_sequel
        BecauseLabel.PREQUEL -> TLMR.strings.home_label_prequel
        BecauseLabel.SIDE_STORY -> TLMR.strings.home_label_side_story
        BecauseLabel.ADAPTATION -> TLMR.strings.home_label_adaptation
    }

/** The row's title, and what kind of row it is. */
@Composable
fun homeRowTitle(row: HomeRow): Pair<String, String?> = when (row.spec.type) {
    HomeRowType.CONTINUE -> stringResource(TLMR.strings.home_continue) to
        stringResource(TLMR.strings.home_continue_summary)

    HomeRowType.BECAUSE -> {
        val title = if (row.becauseIsAnime) {
            TLMR.strings.home_because_you_watched
        } else {
            TLMR.strings.home_because_you_read
        }
        stringResource(title, DisplayTitle.of(row.becauseTitle)) to null
    }

    HomeRowType.POPULAR -> stringResource(MR.strings.popular) to row.sourceName

    HomeRowType.LATEST -> stringResource(MR.strings.latest) to row.sourceName

    HomeRowType.SEARCH -> row.savedSearchName.orEmpty() to
        stringResource(TLMR.strings.home_your_filter, row.sourceName)

    HomeRowType.AUTHOR, HomeRowType.PINNED_AUTHOR, HomeRowType.TAG ->
        stringResource(TLMR.strings.home_more_by, row.spec.person.orEmpty()) to row.sourceName

    HomeRowType.FOR_YOU -> forYouRowTitle(row.forYou!!)
}

/** A "For you" row's title, and the short reason for it. */
@Composable
private fun forYouRowTitle(row: ForYouCandidate): Pair<String, String> {
    val name = row.names.firstOrNull().orEmpty()
    val count = row.readCount.toString()
    return when (row.kind) {
        ForYouKind.AUTHOR -> stringResource(TLMR.strings.home_more_by, name) to stringResource(
            if (row.isAnime) TLMR.strings.home_reason_author_watched else TLMR.strings.home_reason_author,
            count,
        )

        ForYouKind.ARTIST -> stringResource(TLMR.strings.home_drawn_by, name) to stringResource(
            if (row.isAnime) TLMR.strings.home_reason_artist_watched else TLMR.strings.home_reason_artist,
            count,
        )

        ForYouKind.GENRE -> row.names.joinToString(" + ") to stringResource(
            if (row.isAnime) TLMR.strings.home_reason_genre_watched else TLMR.strings.home_reason_genre,
        )

        ForYouKind.BECAUSE -> stringResource(
            if (row.isAnime) TLMR.strings.home_because_you_watched else TLMR.strings.home_because_you_read,
            DisplayTitle.of(row.seed!!.title),
        ) to stringResource(TLMR.strings.home_reason_similar)

        ForYouKind.HALFWAY -> stringResource(TLMR.strings.home_left_halfway) to
            stringResource(TLMR.strings.home_reason_halfway)
    }
}

@Composable
fun HomeRowHeader(title: String, subtitle: String?, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    val label = stringResource(TLMR.strings.home_see_all, title)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            // A long press is also offered to screen readers, under this name
            .combinedClickable(
                onClickLabel = label,
                role = Role.Button,
                onLongClickLabel = onLongClick?.let { stringResource(TLMR.strings.home_hide_row) },
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { heading() }
            .padding(horizontal = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (subtitle != null) {
            Spacer(Modifier.width(MaterialTheme.padding.small))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Spacer(Modifier.weight(0.01f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
fun HomeContinueBanner(banner: HomeBanner, onClick: () -> Unit) {
    val item = when {
        banner.isFinished -> stringResource(TLMR.strings.cast_status_finished)
        banner.itemNumber < 0 -> banner.itemName
        banner.isAnime -> stringResource(AYMR.strings.display_mode_episode, formatEpisodeNumber(banner.itemNumber))
        else -> stringResource(MR.strings.display_mode_chapter, formatChapterNumber(banner.itemNumber))
    }
    val progress = when {
        banner.minutesLeft != null -> stringResource(TLMR.strings.home_minutes_left, banner.minutesLeft.toString())
        banner.page != null -> stringResource(TLMR.strings.home_page, banner.page.toString())
        else -> null
    }
    val title = DisplayTitle.of(banner.title)
    val resume = stringResource(TLMR.strings.home_resume, title)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
    ) {
        Row(
            modifier = Modifier.padding(MaterialTheme.padding.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        ) {
            ItemCover.Book(data = banner.cover, modifier = Modifier.width(56.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(item, progress).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                banner.progress?.let {
                    LinearProgressIndicator(
                        progress = { it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = MaterialTheme.padding.small),
                    )
                }
            }
            if (!banner.isFinished) {
                FilledIconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (banner.isAnime) {
                            Icons.Outlined.PlayArrow
                        } else {
                            Icons.AutoMirrored.Outlined.MenuBook
                        },
                        contentDescription = resume,
                    )
                }
            }
        }
    }
}
