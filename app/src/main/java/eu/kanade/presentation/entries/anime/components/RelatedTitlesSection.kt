package eu.kanade.presentation.entries.anime.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.presentation.entries.components.RelatedTitlesSectionContent
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The series of an anime in one row, between the description and the episodes, headed "Watch order" when there is
 * one (see [RelatedTitlesSectionContent]).
 *
 * @param local the source's own relations that belong to the series, with their group label.
 */
@Composable
fun RelatedTitlesSection(
    local: List<Pair<Anime, String?>>,
    titles: RelatedTitles,
    onRelatedClick: (Anime) -> Unit,
    onRelatedLongClick: (Anime) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
    modifier: Modifier = Modifier,
) {
    RelatedTitlesSectionContent(
        orderTitle = stringResource(TLMR.strings.related_watch_order),
        local = local,
        titles = titles,
        titleOf = { it.title },
        keyOf = { it.url },
        coverOf = { it.asAnimeCover() },
        onRelatedClick = onRelatedClick,
        onRelatedLongClick = onRelatedLongClick,
        onRelatedMediaClick = onRelatedMediaClick,
        onRelatedMediaLongClick = onRelatedMediaLongClick,
        modifier = modifier,
    )
}
