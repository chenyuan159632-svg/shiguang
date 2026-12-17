package com.shiguang.app.ui.records

import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import java.time.LocalDate

/** 记录页上的一张卡片：一天的计划合成一张汇总卡，其余每条记录一张。 */
sealed interface FeedEntry {
    val key: String

    data class PlanDay(val day: LocalDate, val plans: List<PlanRecord>) : FeedEntry {
        override val key get() = "plans-$day-${plans.first().type}"
        val done: Int get() = plans.count { it.done }
    }

    data class Single(val record: Record) : FeedEntry {
        override val key get() = record.meta.id
    }
}

/** 一天的卡片，日期近的在前。 */
data class FeedDay(val day: LocalDate, val entries: List<FeedEntry>)

/**
 * 记录页的列表：按 [kind] 筛选（null 为全部），按日期分组，日期近的在前。
 * 同一天里计划按类型分别汇总放在最前（按创建先后列出），其余记录新的在前。
 */
fun recordsFeed(records: List<Record>, kind: RecordKind?): List<FeedDay> =
    records
        .filter { kind == null || it.kind == kind }
        .groupBy { it.meta.day }
        .toSortedMap(compareByDescending { it })
        .map { (day, list) ->
            val plans = list.filterIsInstance<PlanRecord>().sortedBy { it.meta.createdAt }
            val others = list.filterNot { it is PlanRecord }.sortedByDescending { it.meta.createdAt }
            val entries = buildList {
                plans.groupBy { it.type }.toSortedMap().values.forEach { add(FeedEntry.PlanDay(day, it)) }
                others.forEach { add(FeedEntry.Single(it)) }
            }
            FeedDay(day, entries)
        }
