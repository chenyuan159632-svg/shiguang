package com.shiguang.app.data

import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.data.db.RecordEntity
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanStatus
import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RecordMapperTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))
    private fun meta() = RecordMeta.new(clock)

    @Test
    fun everyKind_survivesRoundTrip() {
        val records = listOf(
            PlanRecord(meta(), "读完第三章"),
            PlanRecord(meta(), "散步", doneAt = Instant.parse("2026-10-25T10:00:00Z")),
            PlanRecord(meta(), "读完这本书", type = PlanType.Custom, startDate = LocalDate.of(2026, 10, 25), endDate = LocalDate.of(2026, 11, 25), status = PlanStatus.Postponed, description = "慢慢来", parentId = "parent", originalStartDate = LocalDate.of(2026, 10, 20), originalEndDate = LocalDate.of(2026, 11, 20), priority = 3, note = "留一点余地"),
            SparkRecord(meta(), "窗外下雨了"),
            SparkRecord(meta(), "画一只猫", category = "创意"),
            QuoteRecord(meta(), "凡是过往，皆为序章。", source = "莎士比亚《暴风雨》", reflection = "别回头太久"),
            QuoteRecord(meta(), "只有句子"),
            QuoteRecord(meta(), "有分类的句子", category = "读书"),
            MoodRecord(meta(), mood = "平静", note = "午后有阳光"),
            MoodRecord(meta(), mood = "疲惫"),
            EssayRecord(meta(), "关于慢的一些想法……", title = "慢"),
            EssayRecord(meta(), "没有标题的随笔"),
            EssayRecord(meta(), "", attachments = listOf(Attachments.newName("jpg"), Attachments.newName("heic"))),
        )
        records.forEach { record ->
            assertEquals(record, RecordMapper.toRecord(RecordMapper.toEntity(record)))
        }
    }

    @Test
    fun entity_storesKindNameAndIsoDay() {
        val entity = RecordMapper.toEntity(SparkRecord(meta(), "x"))
        assertEquals("Spark", entity.kind)
        assertEquals("2026-10-25", entity.day)
    }

    @Test
    fun unknownKind_failsLoudly() {
        val entity = RecordEntity("id-1", "Unknown", 0, 0, "2026-10-25", "x")
        val error = assertThrows(IllegalStateException::class.java) { RecordMapper.toRecord(entity) }
        assertEquals("记录 id-1 的类型无法识别：Unknown", error.message)
    }

    @Test
    fun moodWithoutLabel_failsLoudly() {
        val entity = RecordEntity("id-2", "Mood", 0, 0, "2026-10-25", "note", mood = null)
        assertThrows(IllegalStateException::class.java) { RecordMapper.toRecord(entity) }
    }
}
