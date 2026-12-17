package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.localDay
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** 五类记录。名称会写入数据库与导出文件，改名需要迁移。 */
enum class RecordKind { Plan, Spark, Quote, Mood, Essay }

/**
 * 所有记录共有的字段。
 * [day] 是记录「属于」的本地日期：默认取创建时设备时区的当天，
 * 与 [createdAt] 分开保存，换时区或补记往日时不会漂移。
 */
data class RecordMeta(
    val id: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val day: LocalDate,
) {
    companion object {
        fun new(clock: AppClock, day: LocalDate? = null): RecordMeta {
            val now = clock.now()
            return RecordMeta(
                id = UUID.randomUUID().toString(),
                createdAt = now,
                updatedAt = now,
                day = day ?: now.localDay(clock.zone()),
            )
        }
    }
}

/** 共用底层记录：公共字段放在 [meta]，各类型的专属字段放在各自的类里。 */
sealed interface Record {
    val meta: RecordMeta
    val kind: RecordKind
}

/** 计划的时间尺度；自定义计划仍从「新建计划」进入，不单列为顶层页面。 */
enum class PlanType { Daily, Weekly, Monthly, Custom }

/** 计划的当前状态。完成时间保留在 [PlanRecord.doneAt]，不会因后续编辑丢失。 */
enum class PlanStatus { Pending, InProgress, Completed, Postponed, Abandoned }

/**
 * 一条计划。旧版「今日计划」自动映射成 [PlanType.Daily]，因此原有数据不需要转换或丢弃。
 * [originalStartDate]/[originalEndDate] 只在延期后写入，保留第一次排定的时间范围。
 */
data class PlanRecord(
    override val meta: RecordMeta,
    val text: String,
    val doneAt: Instant? = null,
    val type: PlanType = PlanType.Daily,
    val startDate: LocalDate = meta.day,
    val endDate: LocalDate = meta.day,
    val status: PlanStatus = if (doneAt == null) PlanStatus.InProgress else PlanStatus.Completed,
    val description: String? = null,
    val parentId: String? = null,
    val originalStartDate: LocalDate? = null,
    val originalEndDate: LocalDate? = null,
    val reminderAt: Instant? = null,
    val priority: Int? = null,
    val note: String? = null,
) : Record {
    override val kind get() = RecordKind.Plan
    val done: Boolean get() = doneAt != null
}

/** 灵光一现：一个临时的想法。 */
data class SparkRecord(
    override val meta: RecordMeta,
    val text: String,
    /** 分类：生活 / 工作 / 创意之一；null 表示未分类。 */
    val category: String? = null,
) : Record {
    override val kind get() = RecordKind.Spark
}

/** 金句收录：句子本身、出处与个人感悟。 */
data class QuoteRecord(
    override val meta: RecordMeta,
    val text: String,
    val source: String? = null,
    val reflection: String? = null,
    /** 分类：预设的生活 / 成长 / 治愈，或用户自己起的名字；null 表示未分类。 */
    val category: String? = null,
) : Record {
    override val kind get() = RecordKind.Quote
}

/** 情绪手记：心情标签与文字。心情的取值范围在情绪模块落地时再确定。 */
data class MoodRecord(override val meta: RecordMeta, val mood: String, val note: String = "") : Record {
    override val kind get() = RecordKind.Mood
}

/** 思想随笔：标题可空，正文为主；[attachments] 是按加入先后排列的附件文件名，见 [Attachments]。 */
data class EssayRecord(
    override val meta: RecordMeta,
    val body: String,
    val title: String? = null,
    val attachments: List<String> = emptyList(),
) : Record {
    override val kind get() = RecordKind.Essay
}

/** 返回更新了 [RecordMeta.updatedAt] 的副本；编辑记录后保存前调用。 */
fun Record.touched(clock: AppClock): Record {
    val meta = meta.copy(updatedAt = clock.now())
    return when (this) {
        is PlanRecord -> copy(meta = meta)
        is SparkRecord -> copy(meta = meta)
        is QuoteRecord -> copy(meta = meta)
        is MoodRecord -> copy(meta = meta)
        is EssayRecord -> copy(meta = meta)
    }
}
