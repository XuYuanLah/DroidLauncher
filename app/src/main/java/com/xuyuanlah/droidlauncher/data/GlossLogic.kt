package com.xuyuanlah.droidlauncher.data

import kotlin.math.min

/**
 * The glossy wallpaper dim: a pane of dark (or, on light themes, frosted) glass over the wallpaper. A
 * soft white sheen sweeps across the top corner and ends in a crisp edge with a thin streak of light
 * just past it, and the pane deepens toward the bottom. Everything runs along the diagonal from the
 * top-left corner (0) to the bottom-right corner (1). Pure Kotlin so unit tests can check it.
 *
 * Legibility: a white sheen lifts the background, which light text on a dark theme does not want. So
 * on dark themes the whole upper pane, where the sheen can fall, is a little deeper than the flat dim
 * ([underlay]); the sheen reads as light against that, and GlossLogicTest checks that wherever text
 * passes WCAG AA (4.5:1) on the flat dim it still passes on the glossy one. On light themes the pane
 * and the sheen are both white and only add light behind the dark text.
 */
object GlossLogic {
    /** The strongest sheen, as the alpha of white. */
    const val MAX_SHEEN = 0.16f

    /** How much deeper the bottom corner is than the flat dim. */
    const val DEEPEN = 1.35f

    /** The deepest the bottom corner gets. */
    const val MAX_VEIL = 0.95f

    /** Where the sheen has faded out, along the diagonal. The upper pane ends here. */
    const val SHEEN_END = 0.5f

    /** Where a dark theme's upper pane has eased back to the flat dim. */
    const val PANE_END = 0.62f

    /** One gradient stop: position along the diagonal (0 to 1) and alpha (0 to 1). */
    data class Stop(val at: Float, val alpha: Float)

    /** The flat veil's alpha for a dim in percent. */
    fun flat(dim: Int): Float = dim.coerceIn(0, 100) / 100f

    /**
     * On dark themes, extra black veil in the upper pane per unit of peak sheen. A white sheen lifts
     * mid-gray pixels more than the same amount of black veil darkens them, so near the AA line it takes
     * about 2 x (1 - dim) to keep light text as readable; never less than 1, so a bright wallpaper is
     * never lighter than under the flat dim.
     */
    fun underlay(dim: Int): Float = maxOf(1f, 2f * (1f - flat(dim)))

    /** The sheen's peak alpha. It grows with the dim and leaves room for the dark pane under it. */
    fun sheen(dim: Int): Float {
        val d = flat(dim)
        return minOf(MAX_SHEEN, d * 0.4f, (1f - d) / (underlay(dim) + 1f)).coerceAtLeast(0f)
    }

    /**
     * How the sheen fades, in fractions of the peak: a soft falloff, a crisp edge, a thin bright streak
     * just past it, then a faint tail.
     */
    private val SHEEN_SHAPE = listOf(
        0f to 1f,
        0.22f to 0.55f,
        0.30f to 0.45f,
        0.305f to 0.10f,
        0.33f to 0.10f,
        0.34f to 0.35f,
        0.35f to 0.08f,
        SHEEN_END to 0f,
        1f to 0f,
    )

    /** White highlight stops, drawn over the veil. */
    fun sheenStops(dim: Int): List<Stop> {
        val s = sheen(dim)
        return SHEEN_SHAPE.map { (at, k) -> Stop(at, s * k) }
    }

    /**
     * The veil's stops: black on [dark] themes, white on light ones. It deepens from the flat dim to a
     * darker (or lighter) bottom corner. On dark themes the upper pane, under the sheen, is
     * [underlay] x the peak sheen deeper, easing back to the flat dim just past where the sheen ends.
     */
    fun veilStops(dim: Int, dark: Boolean): List<Stop> {
        val d = flat(dim)
        val deep = min(MAX_VEIL, d * DEEPEN).coerceAtLeast(d)
        val pane = if (dark) (d + underlay(dim) * sheen(dim)).coerceAtMost(1f) else d
        return listOf(
            Stop(0f, pane),
            Stop(SHEEN_END, pane),
            Stop(PANE_END, d + (deep - d) * (PANE_END - SHEEN_END) / (1f - SHEEN_END)),
            Stop(1f, deep),
        )
    }

    /** The alpha at [t] along the diagonal, as a linear gradient over [stops] draws it. */
    fun alphaAt(stops: List<Stop>, t: Float): Float {
        if (t <= stops.first().at) return stops.first().alpha
        for (i in 1 until stops.size) {
            val a = stops[i - 1]
            val b = stops[i]
            if (t <= b.at) return if (b.at == a.at) b.alpha else a.alpha + (b.alpha - a.alpha) * (t - a.at) / (b.at - a.at)
        }
        return stops.last().alpha
    }
}
