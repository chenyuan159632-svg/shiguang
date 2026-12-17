package com.shiguang.app.ui.records

import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RecordsFeedTest {
    private val clock = FixedClock(Instant.parse("2026-10-26T01:00:00Z"))
    private val today = LocalDate.of(2026, 10, 26)
    private val yesterday = today.minusDays(1)
    private fun meta(day: LocalDate) = RecordMeta.new(clock, day = day).also { clock.advanceSeconds(60) }

    private val plan1 = PlanRecord(meta(today), "早起喝一杯温水", doneAt = clock.now())
    private val spark = SparkRecord(meta(today), "想去爬山")
    private val plan2 = PlanRecord(meta(today), "整理书桌")
    private val mood = MoodRecord(meta(today), "开心")
    private val oldSpark = SparkRecord(meta(yesterday), "昨天的念头")
    private val all = listOf(spark, oldSpark, plan2, mood, plan1)

    @Test
    fun groupsByDay_newestFirst_withPlansMergedIntoOneCardOnTop() {
        val feed = recordsFeed(all, kind = null)
        assertEquals(listOf(today, yesterday), feed.map { it.day })
        val todayEntries = feed.first().entries
        assertEquals(FeedEntry.PlanDay(today, listOf(plan1, plan2)), todayEntries.first())
        assertEquals(1, (todayEntries.first() as FeedEntry.PlanDay).done)
        // 其余记录新的在前
        assertEquals(listOf(mood, spark), todayEntries.drop(1).map { (it as FeedEntry.Single).record })
    }

    @Test
    fun sameDayPlansKeepSeparateProgressAndKeys() {
        val weekly = PlanRecord(meta(today), "每周整理", type = com.shiguang.app.domain.record.PlanType.Weekly)
        val monthly = PlanRecord(meta(today), "月末整理", type = com.shiguang.app.domain.record.PlanType.Monthly)
        val cards = recordsFeed(all + weekly + monthly, RecordKind.Plan).single().entries.filterIsInstance<FeedEntry.PlanDay>()
        assertEquals(3, cards.map { it.key }.distinct().size)
        assertEquals(listOf(1, 0, 0), cards.map { it.done })
        assertEquals(listOf(2, 1, 1), cards.map { it.plans.size })
    }

    @Test
    fun filterByKind_keepsOnlyThatKind_andDropsEmptyDays() {
        val feed = recordsFeed(all, kind = RecordKind.Mood)
        assertEquals(listOf(today), feed.map { it.day })
        assertEquals(listOf(FeedEntry.Single(mood)), feed.single().entries)
        assertEquals(emptyList<FeedDay>(), recordsFeed(emptyList(), kind = null))
    }
}
