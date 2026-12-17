package com.shiguang.app.data

import com.shiguang.app.data.db.RecordEntity
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanStatus
import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import java.time.Instant
import java.time.LocalDate

/** 数据库行与领域记录互转。只在数据层使用。 */
internal object RecordMapper {

    fun toEntity(record: Record): RecordEntity {
        val base = RecordEntity(
            id = record.meta.id,
            kind = record.kind.name,
            createdAt = record.meta.createdAt.toEpochMilli(),
            updatedAt = record.meta.updatedAt.toEpochMilli(),
            day = record.meta.day.toString(),
            body = "",
        )
        return when (record) {
            is PlanRecord -> base.copy(
                body = record.text, doneAt = record.doneAt?.toEpochMilli(), planType = record.type.name,
                startDate = record.startDate.toString(), endDate = record.endDate.toString(), planStatus = record.status.name,
                planDescription = record.description, parentId = record.parentId,
                originalStartDate = record.originalStartDate?.toString(), originalEndDate = record.originalEndDate?.toString(),
                reminderAt = record.reminderAt?.toEpochMilli(), priority = record.priority, planNote = record.note,
            )
            is SparkRecord -> base.copy(body = record.text, category = record.category)
            is QuoteRecord -> base.copy(
                body = record.text,
                source = record.source,
                reflection = record.reflection,
                category = record.category,
            )
            is MoodRecord -> base.copy(body = record.note, mood = record.mood)
            is EssayRecord -> base.copy(
                body = record.body,
                title = record.title,
                attachments = record.attachments.takeIf { it.isNotEmpty() }?.joinToString("\n"),
            )
        }
    }

    /** 遇到无法识别的数据直接报错并指明哪一行，不悄悄丢弃。 */
    fun toRecord(entity: RecordEntity): Record {
        val kind = RecordKind.entries.find { it.name == entity.kind }
            ?: error("记录 ${entity.id} 的类型无法识别：${entity.kind}")
        val meta = RecordMeta(
            id = entity.id,
            createdAt = Instant.ofEpochMilli(entity.createdAt),
            updatedAt = Instant.ofEpochMilli(entity.updatedAt),
            day = LocalDate.parse(entity.day),
        )
        return when (kind) {
            RecordKind.Plan -> PlanRecord(
                meta, entity.body, entity.doneAt?.let(Instant::ofEpochMilli),
                entity.planType?.let { PlanType.valueOf(it) } ?: PlanType.Daily,
                entity.startDate?.let(LocalDate::parse) ?: meta.day, entity.endDate?.let(LocalDate::parse) ?: meta.day,
                entity.planStatus?.let { PlanStatus.valueOf(it) }
                    ?: if (entity.doneAt == null) PlanStatus.InProgress else PlanStatus.Completed,
                entity.planDescription, entity.parentId, entity.originalStartDate?.let(LocalDate::parse),
                entity.originalEndDate?.let(LocalDate::parse), entity.reminderAt?.let(Instant::ofEpochMilli),
                entity.priority, entity.planNote,
            )
            RecordKind.Spark -> SparkRecord(meta, entity.body, entity.category)
            RecordKind.Quote -> QuoteRecord(meta, entity.body, entity.source, entity.reflection, entity.category)
            RecordKind.Mood -> MoodRecord(
                meta,
                mood = entity.mood ?: error("情绪记录 ${entity.id} 缺少心情标签"),
                note = entity.body,
            )
            RecordKind.Essay -> EssayRecord(
                meta,
                entity.body,
                entity.title,
                entity.attachments?.split('\n')?.filter { it.isNotEmpty() }.orEmpty(),
            )
        }
    }
}
