package eu.kanade.presentation.browse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A source list under an always visible search field that makes way while scrolling down, after the search box
 * on Komikku's Sources, Migrate and Feed tabs. [content] gets the padding that is left for the list.
 */
@Composable
fun SourceSearchArea(
    query: String?,
    onQueryChange: (String?) -> Unit,
    contentPadding: PaddingValues,
    content: @Composable (PaddingValues) -> Unit,
) {
    var visible by remember { mutableStateOf(true) }
    val connection = remember {
        object : NestedScrollConnection {
            // Only what the list really scrolled counts, so a list too short to scroll keeps the field.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -1f) visible = false
                if (consumed.y > 1f || available.y > 1f) visible = true
                return Offset.Zero
            }
        }
    }
    Column(
        Modifier
            .padding(top = contentPadding.calculateTopPadding())
            .nestedScroll(connection),
    ) {
        AnimatedVisibility(visible = visible) {
            TextField(
                value = query.orEmpty(),
                onValueChange = { onQueryChange(it.ifEmpty { null }) },
                placeholder = { Text(stringResource(MR.strings.action_search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (!query.isNullOrEmpty()) {
                        IconButton(onClick = { onQueryChange(null) }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(MR.strings.action_reset))
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        content(PaddingValues(bottom = contentPadding.calculateBottomPadding()))
    }
}
