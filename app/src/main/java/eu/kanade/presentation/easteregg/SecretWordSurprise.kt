package eu.kanade.presentation.easteregg

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

private const val SECRET_WORD = "neonneko"

/** A small full screen surprise when [query] is the secret word. A tap or back closes it. */
@Composable
fun SecretWordSurprise(query: String?) {
    val matches = query?.trim().equals(SECRET_WORD, ignoreCase = true)
    var dismissed by remember(matches) { mutableStateOf(false) }
    if (!matches || dismissed) return

    Dialog(
        onDismissRequest = { dismissed = true },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF2140A2E))
                .clickable { dismissed = true },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_secret_foreground),
                contentDescription = null,
                modifier = Modifier.size(280.dp),
            )
            Text(
                text = stringResource(TLMR.strings.neon_neko_surprise),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
        }
    }
}
