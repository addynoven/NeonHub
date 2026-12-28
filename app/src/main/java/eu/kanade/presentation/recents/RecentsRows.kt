package eu.kanade.presentation.recents

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.presentation.entries.components.ItemCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.selectedBackground

private val CoverWidth = 48.dp
private val RowMinHeight = 80.dp
private val CoverShape = RoundedCornerShape(8.dp)

/**
 * The row of both lists: cover, title, one line of detail and one action.
 *
 * @param onClickCover opens the entry; while selecting, a tap anywhere selects instead.
 * @param progress how far through the last opened item, drawn as a bar under the detail.
 * @param expanded whether a row of several items shows them; null for a single item.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentsListRow(
    kind: RecentsKind,
    cover: Any?,
    title: String,
    detail: String,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickCover: () -> Unit,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    unread: Boolean = false,
    progress: Float? = null,
    expanded: Boolean? = null,
) {
    val haptic = LocalHapticFeedback.current
    val longClick = {
        onLongClick()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectedBackground(selected)
            .combinedClickable(onClick = onClick, onLongClick = longClick)
            .semantics { this.selected = selected }
            .heightIn(min = RowMinHeight)
            .padding(start = MaterialTheme.padding.medium, end = MaterialTheme.padding.extraSmall)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(CoverWidth)
                .combinedClickable(onClick = if (selectionMode) onClick else onClickCover, onLongClick = longClick),
        ) {
            ItemCover.Book(data = cover, modifier = Modifier.fillMaxWidth(), shape = CoverShape)
            RecentsKindMark(kind, Modifier.align(Alignment.BottomStart).padding(3.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = MaterialTheme.padding.mediumSmall),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (unread) UnreadDot(Modifier.padding(end = 6.dp))
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = detail,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (expanded != null) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = stringResource(
                            if (expanded) TLMR.strings.recents_show_less else TLMR.strings.recents_show_all,
                        ),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .height(3.dp),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) { action() }
    }
}

/** One chapter or episode of an expanded row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentsChildRow(
    name: String,
    unread: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectedBackground(selected)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    onLongClick()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            )
            .semantics { this.selected = selected }
            .heightIn(min = 48.dp)
            // Lines the text up with the titles above
            .padding(start = MaterialTheme.padding.medium + CoverWidth + MaterialTheme.padding.mediumSmall)
            .padding(end = MaterialTheme.padding.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (unread) UnreadDot(Modifier.padding(end = 6.dp))
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) { action() }
    }
}

/** The resume button of a history row: play for anime, a book for what is read. */
@Composable
fun RecentsResumeButton(kind: RecentsKind, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            imageVector = if (kind == RecentsKind.ANIME) {
                Icons.Outlined.PlayArrow
            } else {
                Icons.AutoMirrored.Outlined.MenuBook
            },
            contentDescription = stringResource(MR.strings.action_resume),
        )
    }
}

/** The small play or book mark on a cover that tells the kinds apart. */
@Composable
fun RecentsKindMark(kind: RecentsKind, modifier: Modifier = Modifier) {
    val label = stringResource(
        when (kind) {
            RecentsKind.ANIME -> TLMR.strings.recents_kind_anime
            RecentsKind.MANGA -> TLMR.strings.library_tab_manga
            RecentsKind.NOVEL -> TLMR.strings.recents_kind_novel
        },
    )
    Icon(
        imageVector = if (kind == RecentsKind.ANIME) Icons.Outlined.PlayArrow else Icons.AutoMirrored.Outlined.MenuBook,
        contentDescription = label,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.66f))
            .padding(2.dp)
            .size(12.dp),
        tint = Color.White,
    )
}

@Composable
private fun UnreadDot(modifier: Modifier = Modifier) {
    val label = stringResource(MR.strings.unread)
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .semantics { contentDescription = label },
    )
}
