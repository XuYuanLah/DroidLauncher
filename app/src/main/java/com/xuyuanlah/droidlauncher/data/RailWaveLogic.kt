package com.xuyuanlah.droidlauncher.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * Shape of the A-Z rail wave. Pure math so it can be unit tested without Android.
 *
 * Each letter gets a weight from 0 to 1 by its distance to the finger: 1 right under it, falling
 * smoothly (a raised cosine) to 0 at [radius]. The rail scales and shifts every letter by its weight,
 * so the letters form a bulge that follows the finger.
 */
object RailWaveLogic {
    /** How far, in letters, the bulge reaches above and below the finger. */
    const val REACH_LETTERS = 4.5f

    /** Scale of the letter under the finger. */
    const val MAX_SCALE = 1.9f

    /**
     * How much letters inside the bulge move apart, as a share of their distance to the finger.
     * 0.25 keeps neighbours from overlapping much at [MAX_SCALE] (tuned for letters ~0.7 of their spacing).
     */
    const val SPREAD = 0.25f

    fun weight(distance: Float, radius: Float): Float {
        if (radius <= 0f) return 0f
        val d = abs(distance)
        if (d >= radius) return 0f
        return ((cos(PI * d / radius) + 1.0) / 2.0).toFloat()
    }

    fun scale(weight: Float): Float = 1f + (MAX_SCALE - 1f) * weight.coerceIn(0f, 1f)

    /** Vertical offset that pushes a letter away from the finger; 0 under the finger and outside the bulge. */
    fun spread(distance: Float, weight: Float): Float = distance * weight.coerceIn(0f, 1f) * SPREAD

    /** Sideways shift toward the screen, as a fraction of the full shift. Eased so the peak is rounded. */
    fun shift(weight: Float): Float {
        val w = weight.coerceIn(0f, 1f)
        return w * (2f - w)
    }
}
