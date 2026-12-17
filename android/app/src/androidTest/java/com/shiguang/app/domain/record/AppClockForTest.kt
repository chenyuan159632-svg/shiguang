package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock
import java.time.Instant
import java.time.ZoneId

/** 设备测试用的固定时钟：上海时区 2026-10-25 09:00 起。 */
class AppClockForTest(private var instant: Instant = Instant.parse("2026-10-25T01:00:00Z")) : AppClock {
    override fun now(): Instant = instant
    override fun zone(): ZoneId = ZoneId.of("Asia/Shanghai")
    fun advanceSeconds(seconds: Long) {
        instant = instant.plusSeconds(seconds)
    }
}
