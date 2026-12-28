package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import eu.kanade.domain.source.isNsfw
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.icons.FlagEmoji
import tachiyomi.presentation.core.util.secondaryItemAlpha

// KMK -->

/** The second line of a source row, as in Komikku's BaseSourceItem: flag, language and the 18+ label. */
@Composable
fun SourceLanguageLine(
    lang: String,
    languageName: String?,
    isNsfw: Boolean,
) {
    Row(
        modifier = Modifier.secondaryItemAlpha(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
    ) {
        if (languageName != null) {
            Text(
                text = languageWithFlag(lang, languageName),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (isNsfw) {
            Text(
                text = stringResource(MR.strings.ext_content_warning_nsfw),
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

fun languageWithFlag(lang: String, languageName: String): String =
    "${FlagEmoji.getEmojiLangFlag(lang)} $languageName"

/** Whether the installed extension this manga or novel source comes from is rated 18+. */
@Composable
fun rememberIsNsfwMangaSource(sourceId: Long): Boolean {
    val context = LocalContext.current
    val flow = remember(context) { context.appGraph.mangaExtensionManager.loadedExtensionsFlow }
    val extensions by flow.collectAsState(initial = emptyList())
    return remember(extensions, sourceId) {
        extensions.any { ext -> ext.contentWarning.isNsfw() && ext.sources.any { it.id == sourceId } }
    }
}

/** The anime twin of [rememberIsNsfwMangaSource]. */
@Composable
fun rememberIsNsfwAnimeSource(sourceId: Long): Boolean {
    val context = LocalContext.current
    val flow = remember(context) { context.appGraph.animeExtensionManager.loadedExtensionsFlow }
    val extensions by flow.collectAsState(initial = emptyList())
    return remember(extensions, sourceId) {
        extensions.any { ext -> ext.contentWarning.isNsfw() && ext.sources.any { it.id == sourceId } }
    }
}
// KMK <--
