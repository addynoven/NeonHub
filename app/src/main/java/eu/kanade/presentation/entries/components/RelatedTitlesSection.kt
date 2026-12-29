package eu.kanade.presentation.entries.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.presentation.util.rememberResourceBitmapPainter
import eu.kanade.tachiyomi.R
import tachiyomi.domain.related.WatchOrder
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus

private val CARD_WIDTH = 96.dp

/**
 * Everything of the same series as an entry, in one row between the description and the item list: the order
 * (prequels, "you are here", sequels), then what it is based on or was adapted to, then side stories and spin-offs.
 * The caption of a cover says why it is there. Hidden when nothing is related. Recommendations have their own page,
 * see [RecommendationsGrid].
 *
 * Entries the source relates open in the source. What a provider (AniList) adds is looked up in the source of the
 * open entry and opens the entry; a long press lets the user pick the source.
 *
 * @param L the app's entry model (anime or manga).
 * @param local the source's own relations as (entry, group label) pairs.
 * @param orderTitle the heading when there is an order, "Related" otherwise.
 * @param keyOf what makes two source entries the same one.
 */
@Composable
fun <L> RelatedTitlesSectionContent(
    orderTitle: String,
    local: List<Pair<L, String?>>,
    titles: RelatedTitles,
    titleOf: (L) -> String,
    keyOf: (L) -> Any?,
    coverOf: (L) -> Any?,
    onRelatedClick: (L) -> Unit,
    onRelatedLongClick: (L) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
    modifier: Modifier = Modifier,
) {
    val row = remember(local, titles) { WatchOrder.row(WatchOrder.merge(local, titles, titleOf), keyOf) }

    if (row.items.isEmpty()) return

    Column(modifier = modifier.padding(bottom = MaterialTheme.padding.medium)) {
        Text(
            text = if (row.hasChain) orderTitle else stringResource(TLMR.strings.related_kind_other),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(
                start = MaterialTheme.padding.small,
                end = MaterialTheme.padding.small,
                top = MaterialTheme.padding.small,
            ),
        )
        LazyRow(
            contentPadding = PaddingValues(MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        ) {
            items(row.items) { item ->
                RelatedItem(
                    item,
                    titleOf,
                    coverOf,
                    onRelatedClick,
                    onRelatedLongClick,
                    onRelatedMediaClick,
                    onRelatedMediaLongClick,
                )
            }
        }
    }
}

/** The recommendations of an entry as one cover grid; a tap and a long press do what they do in the related row. */
@Composable
fun <L> RecommendationsGrid(
    items: List<WatchOrder.Item<L>>,
    columns: GridCells,
    contentPadding: PaddingValues,
    titleOf: (L) -> String,
    coverOf: (L) -> Any?,
    onRelatedClick: (L) -> Unit,
    onRelatedLongClick: (L) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
) {
    LazyVerticalGrid(
        columns = columns,
        contentPadding = contentPadding + PaddingValues(MaterialTheme.padding.small),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        items(items.size) { index ->
            RelatedItem(
                items[index],
                titleOf,
                coverOf,
                onRelatedClick,
                onRelatedLongClick,
                onRelatedMediaClick,
                onRelatedMediaLongClick,
                fillWidth = true,
            )
        }
    }
}

@Composable
private fun <L> RelatedItem(
    item: WatchOrder.Item<L>,
    titleOf: (L) -> String,
    coverOf: (L) -> Any?,
    onRelatedClick: (L) -> Unit,
    onRelatedLongClick: (L) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
    fillWidth: Boolean = false,
) {
    when (item) {
        is WatchOrder.Item.Local -> RelatedCard(
            cover = coverOf(item.entry),
            title = titleOf(item.entry),
            caption = item.label,
            highlighted = false,
            onClick = { onRelatedClick(item.entry) },
            onLongClick = { onRelatedLongClick(item.entry) },
            fillWidth = fillWidth,
        )

        is WatchOrder.Item.External -> {
            val isCurrent = item.media.kind == RelatedKind.CURRENT
            RelatedCard(
                cover = item.media.coverUrl,
                title = item.media.title,
                // In the grid everything is a recommendation, so there is no reason to say
                caption = if (item.media.kind == RelatedKind.RECOMMENDATION) null else item.caption(),
                highlighted = isCurrent,
                // The open entry is the one thing in the list there is nothing to open for.
                onClick = if (isCurrent) null else ({ onRelatedMediaClick(item.media) }),
                onLongClick = if (isCurrent) null else ({ onRelatedMediaLongClick(item.media) }),
                fillWidth = fillWidth,
            )
        }
    }
}

@Composable
private fun WatchOrder.Item.External.caption(): String {
    val label = stringResource(media.kind.labelRes())
    return if (position != null) "$position · $label" else label
}

@Composable
private fun RelatedKind.labelRes() = when (this) {
    RelatedKind.CURRENT -> TLMR.strings.related_you_are_here

    RelatedKind.PREQUEL -> TLMR.strings.related_kind_prequel

    RelatedKind.SEQUEL -> TLMR.strings.related_kind_sequel

    RelatedKind.PARENT -> TLMR.strings.related_kind_parent

    RelatedKind.SIDE_STORY -> TLMR.strings.related_kind_side_story

    RelatedKind.SPIN_OFF -> TLMR.strings.related_kind_spin_off

    RelatedKind.ALTERNATIVE -> TLMR.strings.related_kind_alternative

    RelatedKind.ADAPTATION -> TLMR.strings.related_kind_adaptation

    RelatedKind.SOURCE -> TLMR.strings.related_kind_source

    RelatedKind.SUMMARY -> TLMR.strings.related_kind_summary

    RelatedKind.OTHER,
    RelatedKind.RECOMMENDATION,
    -> TLMR.strings.related_kind_other
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RelatedCard(
    cover: Any?,
    title: String,
    caption: String?,
    highlighted: Boolean,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
    fillWidth: Boolean = false,
) {
    // KMK -->
    val panoramaFlow = rememberPanoramaCoverFlow(cover)
    // KMK <--
    Column(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(panoramaFlow.cardWidth(CARD_WIDTH)))
            .then(
                if (onClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Card(
            shape = MaterialTheme.shapes.small,
            border = if (highlighted) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
        ) {
            AsyncImage(
                model = cover,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                // A plain patch while loading, the broken cover art when there is no cover to load
                placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
                error = rememberResourceBitmapPainter(id = R.drawable.cover_error),
                // KMK -->
                onSuccess = { panoramaFlow.onCoverLoaded(it.result.image.width, it.result.image.height) },
                // KMK <--
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(panoramaFlow.cover.ratio),
            )
        }
        if (caption != null) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = with(MaterialTheme.colorScheme) { if (highlighted) primary else onSurfaceVariant },
                fontWeight = if (highlighted) FontWeight.Bold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
