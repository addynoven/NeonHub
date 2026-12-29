package tachiyomi.domain.related

import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles

/**
 * Merges the entries the user's source relates (kept first, they open straight in the source) with a
 * provider's order (fills the gaps).
 *
 * @param L what the source gave, usually the app's entry model.
 */
object WatchOrder {

    sealed interface Item<out L> {
        data class Local<L>(val entry: L, val label: String?) : Item<L>

        /** [position] is the 1-based place in the provider's chain, `null` for side stories. */
        data class External(val media: RelatedMedia, val position: Int?) : Item<Nothing>
    }

    data class Merged<L>(
        val chain: List<Item<L>>,
        val sideStories: List<Item.External>,
        /** Adaptations and sources: always visible, a row of their own below the chain. */
        val adaptations: List<Item.External> = emptyList(),
    ) {
        /**
         * A chain that only holds "you are here" says nothing about the order: a standalone title shows
         * no Watch order at all, unless it has adaptations.
         */
        val hasOrder: Boolean
            get() = sideStories.isNotEmpty() || adaptations.isNotEmpty() ||
                chain.any { it !is Item.External || it.media.kind != RelatedKind.CURRENT }
    }

    /** Everything of the same series in one list: see [row]. */
    data class Row<L>(
        val items: List<Item<L>>,
        /** Whether there is an order to name: something besides "you are here" is in the chain. */
        val hasChain: Boolean,
    )

    /**
     * The order chain, then the adaptations and sources, then the side stories, no entry twice. A chain of only
     * "you are here" is left out.
     *
     * @param keyOf what makes two source entries the same one.
     */
    fun <L> row(merged: Merged<L>, keyOf: (L) -> Any?): Row<L> {
        val hasChain = merged.chain.any { it !is Item.External || it.media.kind != RelatedKind.CURRENT }
        val all = merged.chain.takeIf { hasChain }.orEmpty() + merged.adaptations + merged.sideStories
        val locals = mutableSetOf<Any?>()
        val externals = mutableListOf<RelatedMedia>()
        val items = all.filter { item ->
            when (item) {
                is Item.Local -> locals.add(keyOf(item.entry))
                is Item.External -> externals.none { isSameMedia(it, item.media) }.also { externals += item.media }
            }
        }
        return Row(items, hasChain)
    }

    /**
     * One provider's id is one title. Another provider's counts as the same only with the same name, format and
     * year, so an anime and the manga of the same name both stay.
     */
    private fun isSameMedia(a: RelatedMedia, b: RelatedMedia): Boolean =
        if (a.providerId == b.providerId) {
            a.externalId == b.externalId
        } else {
            a.format != null && a.format == b.format && a.year == b.year && a.title.equals(b.title, ignoreCase = true)
        }

    /**
     * @param local the source's relations as (entry, group label like "Sequel") pairs, titles from [titleOf].
     * The ones the provider does not know come first, the others replace the provider's item so a tap opens
     * the source's entry.
     */
    fun <L> merge(
        local: List<Pair<L, String?>>,
        titles: RelatedTitles,
        titleOf: (L) -> String,
    ): Merged<L> {
        val replaced = mutableSetOf<L>()
        val chain = titles.chain.mapIndexed { index, media ->
            val match = if (media.kind == RelatedKind.CURRENT) {
                null
            } else {
                local.firstOrNull { (entry, _) -> TitleMatcher.isSameTitle(titleOf(entry), media.title) }
            }
            if (match != null) {
                replaced += match.first
                Item.Local(match.first, match.second)
            } else {
                Item.External(media, index + 1)
            }
        }
        val kept = local.filter { it.first !in replaced }.map { Item.Local(it.first, it.second) }

        val sideStories = titles.sideStories
            .filter { side -> local.none { TitleMatcher.isSameTitle(titleOf(it.first), side.title) } }
            .map { Item.External(it, position = null) }
        val adaptations = titles.adaptations.map { Item.External(it, position = null) }
        return Merged(chain = kept + chain, sideStories = sideStories, adaptations = adaptations)
    }

    /**
     * The recommendations: all of the source's own first, then all of the provider's, no title twice. Two source
     * entries with the same name count as one title, whatever their urls. A work of the related row is left out,
     * by its name or by the provider's id, which holds when the provider lists it under another name.
     *
     * @param alreadyShown the names of the open entry and of the source entries in the related row.
     */
    fun <L> recommendations(
        local: List<L>,
        titles: RelatedTitles,
        alreadyShown: List<String> = emptyList(),
        titleOf: (L) -> String,
    ): List<Item<L>> {
        val related = titles.chain + titles.sideStories + titles.adaptations
        val shown = alreadyShown + related.map { it.title }
        fun isShown(title: String) = shown.any { TitleMatcher.isSameTitle(it, title) }

        val localItems = local.filterNot { isShown(titleOf(it)) }.map { Item.Local(it, null) }
        val external = titles.recommendations
            .filterNot { media -> isShown(media.title) || related.any { isSameId(it, media) } }
            .filter { media -> local.none { TitleMatcher.isSameTitle(titleOf(it), media.title) } }
            .map { Item.External(it, position = null) }
        return (localItems + external).distinctBy { item ->
            val title = when (item) {
                is Item.Local -> titleOf(item.entry)
                is Item.External -> item.media.title
            }
            // Punctuation is kept: it can be all that tells two seasons apart.
            title.trim().lowercase().replace(WHITESPACE, " ")
        }
    }

    /** MyAnimeList numbers anime and manga apart, so the two kinds are told apart where both formats are known. */
    private fun isSameId(a: RelatedMedia, b: RelatedMedia) =
        a.providerId == b.providerId &&
            a.externalId == b.externalId &&
            (a.format == null || b.format == null || a.isAnime == b.isAnime)

    private val WHITESPACE = Regex("\\s+")
}
