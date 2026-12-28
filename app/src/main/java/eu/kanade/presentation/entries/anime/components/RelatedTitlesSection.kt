package eu.kanade.presentation.entries.anime.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import eu.kanade.presentation.entries.components.RelatedTitlesSectionContent
import eu.kanade.presentation.entries.components.SuggestionsButton
import eu.kanade.presentation.entries.components.SuggestionsPlacement
import eu.kanade.presentation.entries.components.rememberSuggestionsPlacement
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeRelationGroup
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The related titles of an anime in one place, between the description and the episodes: the "Watch order",
 * a chip for the side stories and one row of recommendations (see [RelatedTitlesSectionContent]).
 *
 * @param currentTitles the names of the open anime, to tell its series apart from suggestions.
 * @param sourceRecommendations Entries the source website suggested or the last-resort keyword search found.
 * @param onSeeAll Opens the full "More like these" page. `null` unless the keyword search produced the row.
 */
@Composable
fun RelatedTitlesSection(
    currentTitles: List<String>,
    relations: List<AnimeRelationGroup>,
    sourceRecommendations: List<Anime>,
    titles: RelatedTitles,
    onRelatedClick: (Anime) -> Unit,
    onRelatedLongClick: (Anime) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
    onSeeAll: (() -> Unit)?,
    onSeeSuggestions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val placement = rememberSuggestionsPlacement()
    if (placement == SuggestionsPlacement.BUTTON && sourceRecommendations.isNotEmpty()) {
        SuggestionsButton(onClick = onSeeSuggestions, modifier = modifier)
    }
    val local = remember(relations, currentTitles, titles) {
        // What the provider lists as the same franchise counts too, whatever it is called.
        val known = (titles.chain.filter { it.kind != RelatedKind.CURRENT } + titles.sideStories).map { it.title }
        relations.flatMap { group -> group.orderEntries(currentTitles, known).map { it to group.name } }
    }
    val localRecommendations = remember(relations, sourceRecommendations, local) {
        val ordered = local.mapTo(mutableSetOf()) { it.first.url }
        (relations.flatMap { it.anime } + sourceRecommendations)
            .filterNot { it.url in ordered }
            .distinctBy { it.url }
    }
    RelatedTitlesSectionContent(
        orderTitle = stringResource(TLMR.strings.related_watch_order),
        local = local,
        localRecommendations = localRecommendations,
        titles = titles,
        titleOf = { it.title },
        coverOf = { it.asAnimeCover() },
        onRelatedClick = onRelatedClick,
        onRelatedLongClick = onRelatedLongClick,
        onRelatedMediaClick = onRelatedMediaClick,
        onRelatedMediaLongClick = onRelatedMediaLongClick,
        onSeeAll = onSeeAll,
        modifier = modifier,
        showRecommendations = placement == SuggestionsPlacement.ROW,
    )
}
