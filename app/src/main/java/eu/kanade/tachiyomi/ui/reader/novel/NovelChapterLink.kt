package eu.kanade.tachiyomi.ui.reader.novel

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.net.toUri
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.novel.NovelSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.toShareIntent
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The web page of a chapter and the source it belongs to. */
data class NovelChapterLink(val url: String, val sourceId: Long)

/** Null for a source without web pages, such as local books. */
fun novelChapterLink(source: NovelSource?, chapter: SChapter): NovelChapterLink? {
    val http = source as? HttpSource ?: return null
    val url = webUrlOf(chapter.url) { http.getChapterUrl(chapter) } ?: return null
    return NovelChapterLink(url, http.id)
}

/** Some plugins give whole addresses as chapter paths, which the source would prefix with its site again. */
fun webUrlOf(path: String, fromSource: () -> String): String? {
    val url = if (path.startsWith("http://") || path.startsWith("https://")) {
        path
    } else {
        runCatching(fromSource).getOrNull()
    }
    return url?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
}

/** Open in WebView, open in browser and share, as in the manga reader's top bar. */
@Composable
fun NovelChapterLinkMenu(link: NovelChapterLink, novelTitle: String, context: Context, tint: Color) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = tint)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_open_in_web_view)) },
                onClick = {
                    expanded = false
                    val intent: Intent = WebViewActivity.newIntent(context, link.url, link.sourceId, novelTitle)
                    context.startActivity(intent)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_open_in_browser)) },
                onClick = {
                    expanded = false
                    context.openInBrowser(link.url.toUri(), forceDefaultBrowser = false)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_share)) },
                onClick = {
                    expanded = false
                    context.startActivity(link.url.toUri().toShareIntent(context, type = "text/plain"))
                },
            )
        }
    }
}
