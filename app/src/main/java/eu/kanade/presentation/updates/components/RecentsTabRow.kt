package eu.kanade.presentation.updates.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.RecentsMedium
import eu.kanade.domain.ui.model.RecentsPage
import eu.kanade.domain.ui.model.RecentsSection
import eu.kanade.presentation.components.OverlayTabsBottomSpace
import eu.kanade.presentation.components.TabChromeColors
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The tabs of the combined Recents screen: Watch and Read under an "Updates" heading and again under a "History" one,
 * so a tab never has to fit both words. Drawn over the history's hero art, so it takes its colors like
 * [eu.kanade.presentation.components.MediaSegmentTabs].
 */
@Composable
fun RecentsTabRow(
    pages: List<RecentsPage>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    opacity: () -> Float,
    colors: TabChromeColors,
    modifier: Modifier = Modifier,
) {
    val overArtPanel = Color.Black.copy(alpha = 0.35f)
    val solidPanel = MaterialTheme.colorScheme.surfaceContainer
    val background = { lerp(overArtPanel, solidPanel, opacity().coerceIn(0f, 1f)) }
    val inactive = colors.content.copy(alpha = 0.78f)

    Column(
        modifier
            .padding(bottom = OverlayTabsBottomSpace)
            .fillMaxWidth()
            .drawBehind { drawRect(background()) },
    ) {
        HorizontalDivider(color = colors.accent.copy(alpha = 0.16f))
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .selectableGroup(),
        ) {
            val sections = pages.map { it.section }.distinct()
            sections.forEachIndexed { sectionIndex, section ->
                if (sectionIndex > 0) {
                    VerticalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = colors.content.copy(alpha = 0.3f),
                    )
                }
                val heading = stringResource(
                    when (section) {
                        RecentsSection.UPDATES -> MR.strings.label_recent_updates
                        RecentsSection.HISTORY -> MR.strings.history
                    },
                )
                val sectionPages = pages.filter { it.section == section }
                Column(Modifier.weight(sectionPages.size.toFloat())) {
                    Text(
                        text = heading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = inactive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(Modifier.fillMaxWidth()) {
                        sectionPages.forEach { page ->
                            val index = pages.indexOf(page)
                            val active = index == selectedIndex
                            val foreground = if (active) colors.accent else inactive
                            val label = stringResource(
                                when (page.medium) {
                                    RecentsMedium.WATCH -> MR.strings.label_anime
                                    RecentsMedium.READ -> MR.strings.label_manga
                                },
                            )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .drawBehind { if (active) drawRect(lerp(background(), colors.accent, 0.07f)) }
                                    .selectable(active, role = Role.Tab) { onSelect(index) }
                                    // Screen readers don't get the heading from the layout
                                    .semantics { contentDescription = "$heading, $label" }
                                    .heightIn(min = 40.dp)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = when (page.medium) {
                                            RecentsMedium.WATCH -> Icons.Outlined.VideoLibrary
                                            RecentsMedium.READ -> Icons.Outlined.Book
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                                        tint = foreground,
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = foreground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (active) {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .background(colors.accent),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
