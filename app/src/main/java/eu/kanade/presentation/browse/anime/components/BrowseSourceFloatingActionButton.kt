package eu.kanade.presentation.browse.anime.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.ExtendedFloatingActionButton
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun BrowseSourceFloatingActionButton(
    isVisible: Boolean,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (isVisible) {
        stringResource(MR.strings.action_filter)
    } else {
        stringResource(TLMR.strings.saved_searches)
    }
    ExtendedFloatingActionButton(
        modifier = modifier,
        text = { Text(text = label) },
        // Names the button: the text is hidden from screen readers
        icon = { Icon(Icons.Outlined.FilterList, contentDescription = label) },
        onClick = onFabClick,
    )
}
