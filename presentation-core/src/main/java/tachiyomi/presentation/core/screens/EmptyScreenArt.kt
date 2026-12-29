package tachiyomi.presentation.core.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Why an [EmptyScreen] is empty. */
enum class EmptyScreenKind {
    /** A list with nothing in it. */
    Empty,

    /** A search that completed and matched nothing. */
    NoResults,

    /** Something failed. */
    Error,
}

/** Draws what an [EmptyScreen] shows above its message; [fallback] is the text face. */
fun interface EmptyScreenArt {
    @Composable
    fun Art(kind: EmptyScreenKind, actions: List<EmptyScreenAction>?, fallback: @Composable () -> Unit)

    /** The text under the art: [message], unless the art knows better what happened. */
    @Composable
    fun message(kind: EmptyScreenKind, message: String): String = message
}

/** Null falls back to the text face. */
val LocalEmptyScreenArt = staticCompositionLocalOf<EmptyScreenArt?> { null }
