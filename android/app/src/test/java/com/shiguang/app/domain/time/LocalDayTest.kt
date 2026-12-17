package com.shiguang.app.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LocalDayTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun sameInstant_fallsOnDifferentDays_inDifferentZones() {
        val instant = Instant.parse("2026-10-25T16:30:00Z") // 上海已是 26 日 00:30
        assertEquals(LocalDate.of(2026, 10, 26), instant.localDay(shanghai))
        assertEquals(LocalDate.of(2026, 10, 25), instant.localDay(ZoneId.of("UTC")))
    }

    @Test
    fun lastSecondBeforeMidnight_isStillToday() {
        val instant = Instant.parse("2026-10-25T15:59:59Z") // 上海 23:59:59
        assertEquals(LocalDate.of(2026, 10, 25), instant.localDay(shanghai))
    }

    @Test
    fun today_followsClockZone() {
        val clock = FixedClock(Instant.parse("2026-10-25T16:30:00Z"), shanghai)
        assertEquals(LocalDate.of(2026, 10, 26), clock.today())
    }
}

class FixedClock(private var instant: Instant, private val zone: ZoneId = ZoneId.of("Asia/Shanghai")) : AppClock {
    override fun now(): Instant = instant
    override fun zone(): ZoneId = zone
    fun advanceSeconds(seconds: Long) {
        instant = instant.plusSeconds(seconds)
    }
}
