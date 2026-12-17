package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RecordSearchTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))
    private fun meta(day: Int = 25) = RecordMeta.new(clock, day = LocalDate.of(2026, 10, day)).also { clock.advanceSeconds(60) }

    private val spark = SparkRecord(meta(20), "想去爬山，看看不同的风景")
    private val quote = QuoteRecord(meta(21), "把自己照顾好", source = "某本书", reflection = "就是在为更好的生活做准备", category = "成长")
    private val mood = MoodRecord(meta(18), "开心", "今天阳光很好")
    private val essay = EssayRecord(meta(15), "很长的一段开头。".repeat(10) + "这里提到了爬山。", title = "给未来的自己")
    private val plan = PlanRecord(meta(25), "Read Chapter 3")
    private val all = listOf(spark, quote, mood, essay, plan)

    private fun found(query: String, kind: RecordKind? = null) = RecordSearch.search(all, query, kind).map { it.record }

    @Test
    fun blankQuery_findsNothing() {
        assertEquals(emptyList<Record>(), found(""))
        assertEquals(emptyList<Record>(), found("   "))
    }

    @Test
    fun matchesAnyField_newestDayFirst() {
        assertEquals(listOf(spark, essay), found("爬山"))
        assertEquals(listOf(quote), found("某本书")) // 出处
        assertEquals(listOf(quote), found("成长")) // 分类
        assertEquals(listOf(mood), found("开心")) // 心情标签
        assertEquals(listOf(essay), found("未来")) // 随笔标题
    }

    @Test
    fun ignoresCase_andAllTermsMustMatch() {
        assertEquals(listOf(plan), found("chapter"))
        assertEquals(listOf(spark), found("爬山 风景"))
        assertEquals(emptyList<Record>(), found("爬山 大海"))
    }

    @Test
    fun kindFilter_limitsResults() {
        assertEquals(listOf(essay), found("爬山", RecordKind.Essay))
        assertEquals(emptyList<Record>(), found("爬山", RecordKind.Quote))
    }

    @Test
    fun excerpt_isTrimmedAroundTheMatch_andHighlighted() {
        val hit = RecordSearch.search(all, "爬山", RecordKind.Essay).single()
        assertTrue(hit.excerpt.startsWith("…"))
        assertTrue(hit.excerpt.contains("爬山"))
        val r = hit.highlights.single()
        assertEquals("爬山", hit.excerpt.substring(r.first, r.last + 1))
    }

    @Test
    fun highlights_coverEveryOccurrence_andMergeOverlaps() {
        assertEquals(listOf(0..1, 4..5), RecordSearch.highlights("爬山再去爬山", listOf("爬山")))
        assertEquals(listOf(0..2), RecordSearch.highlights("abc", listOf("ab", "bc")))
    }

    @Test
    fun presetNames_canBeFoundByTheirDisplayName() {
        val clock = com.shiguang.app.domain.time.FixedClock(java.time.Instant.parse("2026-10-25T01:00:00Z"))
        val mood = MoodRecord(RecordMeta.new(clock), "开心", "晒了太阳")
        val english = mapOf("开心" to "Happy")
        val hits = RecordSearch.search(listOf(mood), "happy", displayName = { english[it] ?: it })
        assertEquals(listOf(mood), hits.map { it.record })
        assertEquals(emptyList<Record>(), RecordSearch.search(listOf(mood), "happy").map { it.record }) // 中文界面不受影响
    }
}
