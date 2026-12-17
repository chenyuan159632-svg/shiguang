package com.shiguang.app.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 时间来源：生产中是系统时钟，测试中可固定。 */
interface AppClock {
    fun now(): Instant
    fun zone(): ZoneId
}

object SystemClock : AppClock {
    override fun now(): Instant = Instant.now()

    // 每次读取，用户在使用中修改时区也能立即生效
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

/** 「今天」一律按设备本地时区计算。 */
fun AppClock.today(): LocalDate = now().localDay(zone())

fun Instant.localDay(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()
