package com.shiguang.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyReminderTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")
    private fun at(text: String) = ZonedDateTime.parse(text).withZoneSameInstant(shanghai)

    @Test
    fun beforeTheTime_isToday_afterOrAt_isTomorrow() {
        val nine = 21 * 60
        assertEquals(Instant.parse("2026-11-04T13:00:00Z"), DailyReminder.nextTrigger(at("2026-11-04T20:59:59+08:00"), nine))
        assertEquals(Instant.parse("2026-11-05T13:00:00Z"), DailyReminder.nextTrigger(at("2026-11-04T21:00:00+08:00"), nine))
        assertEquals(Instant.parse("2026-11-05T13:00:00Z"), DailyReminder.nextTrigger(at("2026-11-04T23:30:00+08:00"), nine))
    }

    @Test
    fun followsLocalTime_acrossDaylightSaving() {
        val berlin = ZoneId.of("Europe/Berlin")
        // 2026-03-29 凌晨夏令时开始：前一天 21:00 是 UTC 20:00，当天 21:00 是 UTC 19:00
        val now = ZonedDateTime.of(2026, 3, 28, 22, 0, 0, 0, berlin)
        assertEquals(Instant.parse("2026-03-29T19:00:00Z"), DailyReminder.nextTrigger(now, 21 * 60))
    }
}
