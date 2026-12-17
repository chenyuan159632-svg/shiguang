package com.shiguang.app.data.sync

import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanStatus
import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.sync.CloudException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * 云端文档的编解码：一条记录写出去再读回来必须一模一样。
 * 少一个字段就是永久丢内容，所以每一种记录、每一个字段都要过一遍。
 */
class CloudCodecTest {

    private val day = LocalDate.of(2026, 10, 25)
    private val created = Instant.parse("2026-10-25T01:00:00Z")
    private val updated = Instant.parse("2026-10-26T02:30:15Z")

    private fun meta(id: String = "rec-1") = RecordMeta(id, created, updated, day)

    private fun roundTrip(record: Record): Record {
        val json = CloudCodec.document(record)
        val parsed = CloudCodec.parse(record.meta.id, json)
        return parsed.record ?: fail("云端文档应该是内容，不是墓碑") as Record
    }

    @Test
    fun sparkSurvives() {
        val record = SparkRecord(meta(), "一句话灵光", category = "工作")
        assertEquals(record, roundTrip(record))
    }

    @Test
    fun sparkWithoutCategorySurvives() {
        val record = SparkRecord(meta(), "没有分类", category = null)
        assertEquals(record, roundTrip(record))
    }

    @Test
    fun quoteSurvives() {
        val record = QuoteRecord(meta(), "句子", source = "某本书", reflection = "想到很多", category = "阅读")
        assertEquals(record, roundTrip(record))
    }

    @Test
    fun moodSurvives() {
        val record = MoodRecord(meta(), mood = "平静", note = "下午的风")
        assertEquals(record, roundTrip(record))
    }

    @Test
    fun essaySurvives() {
        val photo = "0f8fad5b-d9cb-469f-a165-70867728950e.jpg"
        val voice = "7c9e6679-7425-40de-944b-e07fc1f90ae7.m4a"
        val record = EssayRecord(meta(), body = "写长一点。\n第二段。", title = "标题", attachments = listOf(photo, voice))
        assertEquals(record, roundTrip(record))
    }

    @Test
    fun planSurvivesWithEveryField() {
        val record = PlanRecord(
            meta = meta(),
            text = "把周计划拆成日计划",
            doneAt = Instant.parse("2026-10-25T09:00:00Z"),
            type = PlanType.Weekly,
            startDate = LocalDate.of(2026, 10, 19),
            endDate = LocalDate.of(2026, 10, 25),
            status = PlanStatus.Completed,
            description = "说明",
            parentId = "parent-1",
            originalStartDate = LocalDate.of(2026, 10, 20),
            originalEndDate = LocalDate.of(2026, 10, 26),
            reminderAt = Instant.parse("2026-10-25T12:00:00Z"),
            priority = 2,
            note = "备注",
        )
        assertEquals(record, roundTrip(record))
    }

    @Test
    fun planKeepsIndependenceOfTypes() {
        // 日/周/月计划各自独立：形态一样也要分得清类型与起止日期。
        listOf(PlanType.Daily, PlanType.Weekly, PlanType.Monthly, PlanType.Custom).forEach { type ->
            val record = PlanRecord(meta("plan-$type"), "计划", type = type, startDate = day, endDate = day)
            assertEquals(type, (roundTrip(record) as PlanRecord).type)
        }
    }

    @Test
    fun tombstoneRoundTrips() {
        val at = Instant.parse("2026-10-27T03:00:00Z")
        val parsed = CloudCodec.parse("rec-9", CloudCodec.tombstone("rec-9", day, at))
        assertNull(parsed.record)
        assertEquals(at, parsed.deletedAt)
        assertEquals(at, parsed.changedAt)
    }

    @Test
    fun pathsAreUnderTheUser() {
        assertEquals("users/u1/records/r1", CloudCodec.recordPath("u1", "r1"))
        assertEquals("users/u1/attachments/a.jpg", CloudCodec.attachmentPath("u1", "a.jpg"))
    }

    @Test
    fun unknownKindIsRejected_notSilentlyDropped() {
        val json = CloudCodec.document(SparkRecord(meta(), "x"))
        json.put("kind", "SomethingFromTheFuture")
        try {
            CloudCodec.parse("rec-1", json)
            fail("不认识的类型应当报错，而不是丢掉内容")
        } catch (expected: CloudException) {
            // 预期：宁可报错，也不静默丢一条记录
        }
    }
}
