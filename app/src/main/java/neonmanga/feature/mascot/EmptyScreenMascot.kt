package neonmanga.feature.mascot

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.screens.LocalEmptyScreenArt

private val EmptyScreenMascot: @Composable () -> Unit = {
    // Asleep, so it does not blink: an empty screen should be still.
    Mascot(
        pose = MascotPose.Sleeping,
        state = rememberMascotState(idleBlink = false),
        modifier = Modifier.size(112.dp),
    )
}

/** Puts the sleeping mascot on every empty screen. */
@Composable
fun ProvideEmptyScreenMascot(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalEmptyScreenArt provides EmptyScreenMascot, content = content)
}
