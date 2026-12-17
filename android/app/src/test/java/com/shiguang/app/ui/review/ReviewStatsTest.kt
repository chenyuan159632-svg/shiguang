package com.shiguang.app.ui.review

import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class ReviewStatsTest {
    private val clock = FixedClock(Instant.parse("2026-10-26T01:00:00Z"))
    private fun on(day: LocalDate) = RecordMeta.new(clock, day = day).also { clock.advanceSeconds(60) }
    private val monday = LocalDate.of(2026, 10, 19)

    @Test
    fun weekStartsOnMonday_andCannotGoPastThisWeek() {
        assertEquals(monday, weekStart(LocalDate.of(2026, 10, 25))) // 周日
        assertEquals(monday, weekStart(monday))
        val today = LocalDate.of(2026, 10, 22)
        assertFalse(canGoToNextWeek(monday, today))
        assertTrue(canGoToNextWeek(monday.minusWeeks(1), today))
        assertFalse(canGoToNextYear(2026, today))
    }

    @Test
    fun weekMoods_takesTheLastMoodOfEachDay() {
        val records = listOf(
            MoodRecord(on(monday), "平静"),
            MoodRecord(on(monday), "开心"),
            MoodRecord(on(monday.plusDays(2)), "疲惫"),
            MoodRecord(on(monday.plusDays(7)), "难过"), // 下一周，不算
        )
        val week = weekMoods(records, monday)
        assertEquals(7, week.size)
        assertEquals(monday to "开心", week[0])
        assertEquals(null, week[1].second)
        assertEquals("疲惫", week[2].second)
        assertEquals(null, week[6].second)
    }

    @Test
    fun moodLevel_putsCustomMoodsInTheMiddle() {
        assertEquals(5, moodLevel("开心"))
        assertEquals(1, moodLevel("难过"))
        assertEquals(3, moodLevel("想家"))
    }

    @Test
    fun keywords_countMoodsAndQuoteCategories_mostFrequentFirst() {
        val records = listOf(
            QuoteRecord(on(monday), "句子", category = "成长"),
            MoodRecord(on(monday), "平静"),
            SparkRecord(on(monday), "念头"),
            MoodRecord(on(monday), "平静"),
            QuoteRecord(on(monday), "另一句"),
        )
        assertEquals(listOf("平静", "成长"), keywords(records))
        assertEquals(listOf("平静"), keywords(records, limit = 1))
    }

    @Test
    fun counts_andYearSummary() {
        val records = listOf(
            SparkRecord(on(LocalDate.of(2026, 10, 3)), "一"),
            MoodRecord(on(LocalDate.of(2026, 10, 4)), "开心"),
            MoodRecord(on(LocalDate.of(2026, 10, 5)), "开心"),
            MoodRecord(on(LocalDate.of(2026, 3, 1)), "疲惫"),
        )
        assertEquals(1, countsByKind(records).toMap()[RecordKind.Spark])
        assertEquals(0, countsByKind(records).toMap()[RecordKind.Essay])
        val year = yearSummary(records, 2026)
        assertEquals(12, year.size)
        assertEquals(MonthSummary(YearMonth.of(2026, 10), 3, "开心"), year[9])
        assertEquals(MonthSummary(YearMonth.of(2026, 1), 0, null), year[0])
    }
}
