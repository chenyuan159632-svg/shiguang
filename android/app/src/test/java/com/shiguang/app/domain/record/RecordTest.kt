package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RecordTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))

    @Test
    fun newMeta_usesLocalToday_andEqualTimestamps() {
        val meta = RecordMeta.new(clock)
        assertEquals(LocalDate.of(2026, 10, 25), meta.day)
        assertEquals(meta.createdAt, meta.updatedAt)
        assertNotEquals(meta.id, RecordMeta.new(clock).id)
    }

    @Test
    fun newMeta_canBelongToAnotherDay() {
        val yesterday = LocalDate.of(2026, 10, 24)
        assertEquals(yesterday, RecordMeta.new(clock, day = yesterday).day)
    }

    @Test
    fun touched_updatesOnlyUpdatedAt_andKeepsType() {
        val spark = SparkRecord(RecordMeta.new(clock), "窗外下雨了")
        clock.advanceSeconds(90)
        val touched = spark.touched(clock)
        assertTrue(touched is SparkRecord)
        assertEquals(spark.meta.createdAt, touched.meta.createdAt)
        assertEquals(spark.meta.createdAt.plusSeconds(90), touched.meta.updatedAt)
        assertEquals((touched as SparkRecord).text, spark.text)
    }

    @Test
    fun plan_doneFollowsDoneAt() {
        val plan = PlanRecord(RecordMeta.new(clock), "读完第三章")
        assertFalse(plan.done)
        assertTrue(plan.copy(doneAt = clock.now()).done)
    }
}
