package com.shiguang.app.ui.review

import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.SparkRecord
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** 一周从周一开始。 */
fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** 回顾不前往未来：本周 / 今年之后不可再翻。 */
fun canGoToNextWeek(start: LocalDate, today: LocalDate): Boolean = start < weekStart(today)

fun canGoToNextYear(year: Int, today: LocalDate): Boolean = year < today.year

/**
 * 心情曲线的高度：1（最低落）到 5（最开心）。只用来画出起伏，不是对心情的评判；
 * 自己补充的心情放在中间。
 */
fun moodLevel(label: String): Int = when (label) {
    "开心" -> 5
    "满足", "期待", "感动" -> 4
    "平静" -> 3
    "疲惫", "迷茫" -> 2
    "焦虑", "难过", "低落", "生气", "烦躁" -> 1
    else -> 3
}

/** 一周七天各自最后记下的心情（没记的那天为 null），周一在前。 */
fun weekMoods(records: List<Record>, start: LocalDate): List<Pair<LocalDate, String?>> {
    val latest = records.filterIsInstance<MoodRecord>()
        .groupBy { it.meta.day }
        .mapValues { (_, list) -> list.maxBy { it.meta.createdAt }.mood }
    return (0L until 7).map { start.plusDays(it) }.map { it to latest[it] }
}

/**
 * 关键词：这段时间里出现最多的心情、金句与灵光的分类，取前 [limit] 个，次数相同按先出现的在前。
 * 不做分词、不用 AI，只数用户自己选过的词。
 */
fun keywords(records: List<Record>, limit: Int = 5): List<String> {
    val words = records.sortedBy { it.meta.createdAt }.mapNotNull { record ->
        when (record) {
            is MoodRecord -> record.mood
            is QuoteRecord -> record.category
            is SparkRecord -> record.category
            else -> null
        }
    }
    val counts = words.groupingBy { it }.eachCount()
    return words.distinct().sortedByDescending { counts.getValue(it) }.take(limit)
}

/** 各类记录的条数，按类型的固定顺序，没有的为 0。 */
fun countsByKind(records: List<Record>): List<Pair<RecordKind, Int>> {
    val counts = records.groupingBy { it.kind }.eachCount()
    return RecordKind.entries.map { it to (counts[it] ?: 0) }
}

/** 一个月的摘要：条数，以及这个月记得最多的心情（没有则为 null）。 */
data class MonthSummary(val month: YearMonth, val count: Int, val topMood: String?)

/** 一年十二个月的摘要，一月在前。 */
fun yearSummary(records: List<Record>, year: Int): List<MonthSummary> {
    val byMonth = records.groupBy { YearMonth.from(it.meta.day) }
    return (1..12).map { m ->
        val month = YearMonth.of(year, m)
        val list = byMonth[month].orEmpty()
        val moods = list.filterIsInstance<MoodRecord>().map { it.mood }
        val top = moods.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        MonthSummary(month, list.size, top)
    }
}
