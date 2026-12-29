package eu.kanade.presentation.entries.manga.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.presentation.entries.components.RelatedTitlesSectionContent
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The series of a manga or a novel in one row, between the description and the chapters, headed "Reading order" when
 * there is one (see [RelatedTitlesSectionContent]). Manga extensions have no typed relations, so it always comes from
 * a provider (AniList).
 */
@Composable
fun RelatedTitlesSection(
    titles: RelatedTitles,
    onRelatedClick: (Manga) -> Unit,
    onRelatedLongClick: (Manga) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
    modifier: Modifier = Modifier,
) {
    RelatedTitlesSectionContent(
        orderTitle = stringResource(TLMR.strings.related_reading_order),
        local = emptyList<Pair<Manga, String?>>(),
        titles = titles,
        titleOf = { it.title },
        keyOf = { it.url },
        coverOf = { it.asMangaCover() },
        onRelatedClick = onRelatedClick,
        onRelatedLongClick = onRelatedLongClick,
        onRelatedMediaClick = onRelatedMediaClick,
        onRelatedMediaLongClick = onRelatedMediaLongClick,
        modifier = modifier,
    )
}
