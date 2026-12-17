package com.shiguang.app.ui.essay

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationLabelTest {
    @Test
    fun minutesAndSeconds_andHoursWhenLong() {
        assertEquals("0:00", durationLabel(0))
        assertEquals("0:09", durationLabel(9_999))
        assertEquals("12:05", durationLabel(725_000))
        assertEquals("1:02:03", durationLabel(3_723_000))
    }
}
