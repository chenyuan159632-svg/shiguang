package com.shiguang.app.ui.review

import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class ReviewMathTest {
    @Test
    fun october2026_startsOnThursday_paddedToFullWeeks() {
        val grid = monthGrid(YearMonth.of(2026, 10))
        assertEquals(35, grid.size) // 3 个空格 + 31 天 + 1 个空格
        assertNull(grid[0]); assertNull(grid[2])
        assertEquals(LocalDate.of(2026, 10, 1), grid[3])
        assertEquals(LocalDate.of(2026, 10, 31), grid[33])
        assertNull(grid[34])
    }

    @Test
    fun monthStartingOnMonday_hasNoLeadingBlanks() {
        val grid = monthGrid(YearMonth.of(2026, 6)) // 2026-06-01 是周一
        assertEquals(LocalDate.of(2026, 6, 1), grid[0])
        assertEquals(0, grid.size % 7)
    }

    @Test
    fun cannotGoIntoTheFuture() {
        val today = LocalDate.of(2026, 10, 25)
        assertTrue(canGoToNextMonth(YearMonth.of(2026, 9), today))
        assertFalse(canGoToNextMonth(YearMonth.of(2026, 10), today))
        assertTrue(canGoToNextDay(today.minusDays(1), today))
        assertFalse(canGoToNextDay(today, today))
    }

    @Test
    fun filterAndGroup_keepOrder() {
        val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))
        val d25 = LocalDate.of(2026, 10, 25)
        val d20 = LocalDate.of(2026, 10, 20)
        val a = SparkRecord(RecordMeta.new(clock, day = d25), "a")
        val b = MoodRecord(RecordMeta.new(clock, day = d25), "平静")
        val c = SparkRecord(RecordMeta.new(clock, day = d20), "c")
        val all = listOf(a, b, c)

        assertEquals(listOf(d25 to listOf(a, b), d20 to listOf(c)), groupByDay(all))
        assertEquals(listOf(a, c), all.ofKind(RecordKind.Spark))
        assertEquals(all, all.ofKind(null))
    }
}
