package neonmanga.feature.mascot

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import tachiyomi.presentation.core.components.material.LocalPullRefreshArt
import tachiyomi.presentation.core.screens.LocalEmptyScreenArt
import tachiyomi.presentation.core.screens.LocalLoadingArt

private val Loading: @Composable () -> Unit = { MonsterLoading() }

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/**
 * Hands the monster to the shared empty, loading and pull to refresh components. The reader and the
 * player get none of it.
 */
@Composable
fun ProvideMonster(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val allowed = monsterAllowedIn(context.activity()?.javaClass?.name)
    val moments = allowed && !LocalInspectionMode.current && monsterMomentsOn() && !rememberAnimationsOff()
    CompositionLocalProvider(
        LocalEmptyScreenArt provides MonsterEmptyArt.takeIf { allowed },
        LocalLoadingArt provides Loading.takeIf { moments },
        LocalPullRefreshArt provides PawRefresh.takeIf { moments },
        content = content,
    )
}
