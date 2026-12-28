package tachiyomi.presentation.core.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** What an [EmptyScreen] shows above its message. Null falls back to the text face. */
val LocalEmptyScreenArt = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }
