package com.shiguang.app.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Time = DateTimeFormatter.ofPattern("H:mm", Locale.SIMPLIFIED_CHINESE)

/**
 * 记录旁的时间说明：今天 21:30 / 昨天 8:05 / 10月23日 14:00 / 2025年3月2日 14:00。
 * 日期部分取记录所属的 [day]，时刻取 [createdAt] 在当前时区的时间。
 */
fun recordTimeLabel(day: LocalDate, createdAt: Instant, today: LocalDate, zone: ZoneId): String =
    "${dayLabel(day, today)} ${clockTimeLabel(createdAt, zone)}"

/** 只有日期：今天 / 昨天 / 10月23日 / 2025年3月2日。 */
fun dayLabel(day: LocalDate, today: LocalDate): String = when {
    day == today -> if (UiLanguage.english) "Today" else "今天"
    day == today.minusDays(1) -> if (UiLanguage.english) "Yesterday" else "昨天"
    day.year == today.year -> monthDayText(day)
    else -> fullDateText(day)
}

/** 只有时刻：21:30。 */
fun clockTimeLabel(instant: Instant, zone: ZoneId): String = instant.atZone(zone).format(Time)
