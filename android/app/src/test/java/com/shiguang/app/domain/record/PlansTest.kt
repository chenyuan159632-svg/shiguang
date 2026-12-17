package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PlansTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z")) // 上海 10-25 09:00

    @Test
    fun create_trims_andRejectsBlank() {
        assertEquals("读完第三章", Plans.create("  读完第三章 ", clock)!!.text)
        assertNull(Plans.create(" \n ", clock))
    }

    @Test
    fun completeThenReopen_updatesDoneAtAndUpdatedAt() {
        val plan = Plans.create("散步", clock)!!
        clock.advanceSeconds(600)
        val done = Plans.complete(plan, clock)
        assertTrue(done.done)
        assertEquals(clock.now(), done.doneAt)
        assertEquals(clock.now(), done.meta.updatedAt)

        clock.advanceSeconds(60)
        val reopened = Plans.reopen(done, clock)
        assertFalse(reopened.done)
        assertEquals(clock.now(), reopened.meta.updatedAt)
        assertEquals(plan.meta.createdAt, reopened.meta.createdAt)
    }

    @Test
    fun moveToToday_changesOnlyDayAndUpdatedAt() {
        val old = PlanRecord(RecordMeta.new(clock, day = LocalDate.of(2026, 10, 22)), "整理书桌")
        clock.advanceSeconds(3600)
        val moved = Plans.moveToToday(old, clock)
        assertEquals(LocalDate.of(2026, 10, 25), moved.meta.day)
        assertEquals(old.meta.id, moved.meta.id)
        assertEquals(old.meta.createdAt, moved.meta.createdAt)
        assertEquals(clock.now(), moved.meta.updatedAt)
        assertEquals(old.text, moved.text)
        assertFalse(moved.done)
    }
}
