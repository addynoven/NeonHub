package eu.kanade.presentation.entries.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mihon.app.di.appGraph
import tachiyomi.domain.entries.SimilarTitles
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover

// KMK -->
private data class Duplicate(val id: Long, val title: String, val source: String, val cover: Any)

/** The library entries that look like [manga], with their covers. */
@Composable
fun PossibleMangaDuplicates(manga: Manga, onClick: (Long) -> Unit) {
    val context = LocalContext.current
    val duplicates by produceState(emptyList<Duplicate>(), manga.id) {
        val graph = context.appGraph
        val exact = graph.getDuplicateLibraryManga.await(manga)
        val similar = SimilarTitles.find(manga.title, graph.getLibraryManga.await().map { it.manga }) { it.title }
        value = (exact + similar)
            .distinctBy { it.id }
            .filter { it.id != manga.id }
            .map { Duplicate(it.id, it.title, graph.mangaSourceManager.getOrStub(it.source).name, it.asMangaCover()) }
    }
    DuplicateCovers(duplicates, onClick)
}

/** The same for video entries. */
@Composable
fun PossibleAnimeDuplicates(anime: Anime, onClick: (Long) -> Unit) {
    val context = LocalContext.current
    val duplicates by produceState(emptyList<Duplicate>(), anime.id) {
        val graph = context.appGraph
        val exact = graph.getDuplicateLibraryAnime.await(anime)
        val similar = SimilarTitles.find(anime.title, graph.getLibraryAnime.await().map { it.anime }) { it.title }
        value = (exact + similar)
            .distinctBy { it.id }
            .filter { it.id != anime.id }
            .map { Duplicate(it.id, it.title, graph.animeSourceManager.getOrStub(it.source).name, it.asAnimeCover()) }
    }
    DuplicateCovers(duplicates, onClick)
}

@Composable
private fun DuplicateCovers(duplicates: List<Duplicate>, onClick: (Long) -> Unit) {
    if (duplicates.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(duplicates, key = { it.id }) {
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .clickable { onClick(it.id) },
            ) {
                ItemCover.Book(data = it.cover, modifier = Modifier.width(96.dp))
                Text(
                    text = it.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = it.source,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
// KMK <--
