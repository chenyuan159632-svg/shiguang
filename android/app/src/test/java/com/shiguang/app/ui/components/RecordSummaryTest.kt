package com.shiguang.app.ui.components

import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.time.FixedClock
import com.shiguang.app.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class RecordSummaryTest {
    private val meta = RecordMeta.new(FixedClock(Instant.parse("2026-10-25T01:00:00Z")))

    @Test
    fun summaries_preferTheMostRecognisablePart() {
        assertEquals("凡是过往，皆为序章。 —— 莎士比亚", summaryOf(QuoteRecord(meta, "凡是过往，皆为序章。", source = "莎士比亚")))
        assertEquals("只有句子", summaryOf(QuoteRecord(meta, "只有句子")))
        assertEquals("平静 · 午后有阳光", summaryOf(MoodRecord(meta, "平静", "午后有阳光")))
        assertEquals("疲惫", summaryOf(MoodRecord(meta, "疲惫")))
        assertEquals("慢", summaryOf(EssayRecord(meta, "正文……", title = "慢")))
        assertEquals("没有标题的正文", summaryOf(EssayRecord(meta, "没有标题的正文", title = " ")))
        val files = listOf(Attachments.newName("jpg"), Attachments.newName("m4a"), Attachments.newName("png"))
        assertEquals("2 张照片 · 1 段录音", summaryOf(EssayRecord(meta, "", attachments = files)))
        assertEquals("1 段录音", summaryOf(EssayRecord(meta, "", attachments = files.subList(1, 2))))
    }

    @Test
    fun everyKind_hasADestination() {
        assertEquals(
            listOf(Destination.Plan, Destination.Spark, Destination.Quote, Destination.Mood, Destination.Essay),
            RecordKind.entries.map { it.destination() },
        )
    }
}
