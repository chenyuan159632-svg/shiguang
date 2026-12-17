package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SparksTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T13:30:00Z"))

    @Test
    fun create_trimsWhitespace_andBelongsToToday() {
        val spark = Sparks.create("  窗外下雨了 \n", clock)!!
        assertEquals("窗外下雨了", spark.text)
        assertEquals(LocalDate.of(2026, 10, 25), spark.meta.day)
    }

    @Test
    fun create_keepsInnerLineBreaks() {
        assertEquals("第一行\n第二行", Sparks.create("第一行\n第二行", clock)!!.text)
    }

    @Test
    fun create_keepsKnownCategory_andDropsUnknownOnes() {
        assertEquals("工作", Sparks.create("周会", clock, "工作")!!.category)
        assertNull(Sparks.create("周会", clock)!!.category)
        assertNull(Sparks.create("周会", clock, "随便")!!.category)
    }

    @Test
    fun blankInput_isNotSaved() {
        assertNull(Sparks.create("", clock))
        assertNull(Sparks.create("   \n\t ", clock))
    }
}
