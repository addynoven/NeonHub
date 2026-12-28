package eu.kanade.tachiyomi.ui.player.cast

import android.content.Context
import com.google.android.gms.cast.framework.CastContext
import mihon.app.di.appGraph

@Volatile
private var created: CastContext? = null

/**
 * Whether the Cast SDK may be touched: it exists already, or casting is turned on. An existing one stays
 * reachable after casting is turned off, so a running session can still be followed and ended.
 */
fun mayUseCastSdk(context: Context): Boolean =
    created != null || context.applicationContext.appGraph.playerPreferences.enableCast().get()

/**
 * The only way to the Cast SDK. Google's SDK collects data as soon as it is created, so that waits
 * until casting is turned on or the user asks for a cast device ([userAsked]).
 *
 * Throws while casting is off. Callers already catch, since devices without Play services throw too.
 */
fun sharedCastContext(context: Context, userAsked: Boolean = false): CastContext = created ?: run {
    check(userAsked || mayUseCastSdk(context)) { "Casting is off" }
    CastContext.getSharedInstance(context.applicationContext).also { created = it }
}
