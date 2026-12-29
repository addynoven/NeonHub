package eu.kanade.presentation.easteregg

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import neonmanga.feature.mascot.RawrStage
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

private const val SECRET_WORD = "rawr"

/** A small full screen surprise when [query] is the secret word. A tap or back closes it. */
@Composable
fun SecretWordSurprise(query: String?) {
    val matches = query?.trim().equals(SECRET_WORD, ignoreCase = true)
    var dismissed by remember(matches) { mutableStateOf(false) }
    if (!matches || dismissed) return

    val description = stringResource(TLMR.strings.rawr_surprise)
    Dialog(
        onDismissRequest = { dismissed = true },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        RawrStage(
            modifier = Modifier.fillMaxSize().semantics { contentDescription = description },
            onDone = { dismissed = true },
        )
    }
}
