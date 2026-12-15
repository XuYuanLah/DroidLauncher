package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.RailWaveLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RailWaveLogicTest {
    @Test
    fun weightPeaksUnderFingerAndFadesToZero() {
        assertEquals(1f, RailWaveLogic.weight(0f, 90f), 1e-6f)
        assertEquals(0.5f, RailWaveLogic.weight(45f, 90f), 1e-6f)
        assertEquals(0f, RailWaveLogic.weight(90f, 90f), 1e-6f)
        assertEquals(0f, RailWaveLogic.weight(-200f, 90f), 1e-6f)
        assertEquals(RailWaveLogic.weight(30f, 90f), RailWaveLogic.weight(-30f, 90f), 1e-6f)
        assertEquals(0f, RailWaveLogic.weight(0f, 0f), 1e-6f)
    }

    @Test
    fun scaleAndShiftStayInRange() {
        assertEquals(1f, RailWaveLogic.scale(0f), 1e-6f)
        assertEquals(RailWaveLogic.MAX_SCALE, RailWaveLogic.scale(1f), 1e-6f)
        assertEquals(RailWaveLogic.MAX_SCALE, RailWaveLogic.scale(3f), 1e-6f)
        assertEquals(0f, RailWaveLogic.shift(0f), 1e-6f)
        assertEquals(1f, RailWaveLogic.shift(1f), 1e-6f)
        assertTrue(RailWaveLogic.shift(0.5f) > 0.5f)
    }

    @Test
    fun spreadPushesAwayAndKeepsOrder() {
        val spacing = 20f
        val radius = spacing * RailWaveLogic.REACH_LETTERS
        assertEquals(0f, RailWaveLogic.spread(0f, 1f), 1e-6f)
        val positions = (-8..8).map { i ->
            val d = i * spacing - 7f
            i * spacing + RailWaveLogic.spread(d, RailWaveLogic.weight(d, radius))
        }
        positions.zipWithNext().forEach { (a, b) -> assertTrue(b > a) }
    }
}
