package com.shiguang.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TimeLabelsTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 10, 25)

    private fun label(day: LocalDate, utc: String) = recordTimeLabel(day, Instant.parse(utc), today, zone)

    @Test
    fun today_andYesterday_useWords() {
        assertEquals("今天 21:30", label(today, "2026-10-25T13:30:00Z"))
        assertEquals("昨天 8:05", label(today.minusDays(1), "2026-10-24T00:05:00Z"))
    }

    @Test
    fun dayLabel_aloneHasNoTime() {
        assertEquals("昨天", dayLabel(today.minusDays(1), today))
        assertEquals("10月22日", dayLabel(LocalDate.of(2026, 10, 22), today))
    }

    @Test
    fun sameYear_omitsYear_otherYear_includesIt() {
        assertEquals("10月23日 14:00", label(LocalDate.of(2026, 10, 23), "2026-10-23T06:00:00Z"))
        assertEquals("2025年3月2日 14:00", label(LocalDate.of(2025, 3, 2), "2025-03-02T06:00:00Z"))
    }
}
