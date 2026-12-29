package neonmanga.feature.mascot

import kotlin.math.abs
import kotlin.math.sqrt

private const val SUBSTEPS = 4

/**
 * A spring with the approved page's numbers: stiffness [k] and damping ratio [z], the same meaning as
 * Compose's `spring()`. It is stepped by hand so a script can retune it or kick its [u] velocity
 * mid flight.
 */
internal class Spr(value: Float = 0f, var k: Float = 300f, var z: Float = 0.7f) {
    var v = value
    var t = value
    var u = 0f

    fun step(dt: Float) {
        val h = dt / SUBSTEPS
        repeat(SUBSTEPS) {
            u += (-k * (v - t) - 2f * z * sqrt(k) * u) * h
            v += u * h
        }
    }

    fun set(value: Float) {
        v = value
        t = value
        u = 0f
    }

    val resting: Boolean get() = abs(v - t) < 0.002f && abs(u) < 0.02f
}

/** Plays a script: each value it yields is how long to wait, in seconds. */
internal class Runner {
    private var script: Iterator<Float>? = null
    private var waiting = 0f

    val running: Boolean get() = script != null

    fun go(next: Sequence<Float>) {
        script = next.iterator()
        waiting = 0f
    }

    fun stop() {
        script = null
    }

    fun step(dt: Float) {
        var current = script ?: return
        waiting -= dt
        while (waiting <= 0f) {
            if (!current.hasNext()) {
                if (script === current) script = null
                return
            }
            waiting += current.next()
            current = script ?: return
        }
    }
}

/** A drag past the top moves less the further it goes. [drag] and the result are in dp. */
internal fun resist(drag: Float): Float = if (drag <= 0f) 0f else 150f * (1f - kotlin.math.exp(-drag / 170f))

internal fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
