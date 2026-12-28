package tachiyomi.presentation.core.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** What a [LoadingScreen] shows instead of the plain circle. Null keeps the circle. */
val LocalLoadingArt = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** @param plain keeps the plain circle, as inside the reader and the player. */
@Composable
fun LoadingScreen(modifier: Modifier = Modifier, plain: Boolean = false) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val art = LocalLoadingArt.current
        if (art == null || plain) CircularProgressIndicator() else art()
    }
}
