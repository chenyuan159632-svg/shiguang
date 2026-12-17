package com.shiguang.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class ClockMathTest {
    private val delta = 0.001f

    @Test
    fun midnightAndNoon_pointUp() {
        listOf(LocalTime.MIDNIGHT, LocalTime.NOON).forEach { time ->
            val a = handAngles(time)
            assertEquals(0f, a.hour, delta)
            assertEquals(0f, a.minute, delta)
            assertEquals(0f, a.second, delta)
        }
    }

    @Test
    fun threeOClock_hourHandAtNinetyDegrees() {
        assertEquals(90f, handAngles(LocalTime.of(15, 0)).hour, delta)
    }

    @Test
    fun halfPastSix_hourHandBetweenSixAndSeven() {
        val a = handAngles(LocalTime.of(6, 30))
        assertEquals(195f, a.hour, delta)
        assertEquals(180f, a.minute, delta)
    }

    @Test
    fun handsMoveContinuously_withSubSecondPrecision() {
        val a = handAngles(LocalTime.of(9, 15, 30, 500_000_000))
        assertEquals(183f, a.second, delta)        // 30.5 秒 × 6°
        assertEquals(93.05f, a.minute, delta)      // 15.5083 分 × 6°
        assertEquals(277.7542f, a.hour, delta)     // 9.2585 时 × 30°
    }
}
