package com.shiguang.app.ui.review

import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * 月历格子：周一为一周第一天；月初前与月末后用 null 补齐整周。
 */
fun monthGrid(month: YearMonth): List<LocalDate?> {
    val first = month.atDay(1)
    val leading = (first.dayOfWeek.value - DayOfWeek.MONDAY.value) // 周一为 0
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val cells = List<LocalDate?>(leading) { null } + days
    val trailing = (7 - cells.size % 7) % 7
    return cells + List<LocalDate?>(trailing) { null }
}

/** 按类型筛选；[kind] 为空表示全部。 */
fun List<Record>.ofKind(kind: RecordKind?): List<Record> = if (kind == null) this else filter { it.kind == kind }

/** 按日期分组，保持原有顺序（存储层已按日期从近到远、同日按创建先后排好）。 */
fun groupByDay(records: List<Record>): List<Pair<LocalDate, List<Record>>> =
    records.groupBy { it.meta.day }.toList()

/** 回顾不前往未来：当月之后不可再翻。 */
fun canGoToNextMonth(month: YearMonth, today: LocalDate): Boolean = month < YearMonth.from(today)

fun canGoToNextDay(day: LocalDate, today: LocalDate): Boolean = day < today
