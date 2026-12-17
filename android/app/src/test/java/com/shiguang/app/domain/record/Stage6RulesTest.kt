package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class QuotesTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))

    @Test
    fun create_requiresText_andBlankOptionalsBecomeNull() {
        assertNull(Quotes.create("  ", "某书", "", clock))
        val q = Quotes.create(" 凡是过往，皆为序章。 ", "  ", "\n", clock)!!
        assertEquals("凡是过往，皆为序章。", q.text)
        assertNull(q.source)
        assertNull(q.reflection)
    }

    @Test
    fun edit_keepsIdentity_updatesFields() {
        val q = Quotes.create("句子", "", "", clock)!!
        clock.advanceSeconds(60)
        val edited = Quotes.edit(q, "句子", " 某书 ", "后来才懂", clock)!!
        assertEquals(q.meta.id, edited.meta.id)
        assertEquals(q.meta.createdAt, edited.meta.createdAt)
        assertEquals(clock.now(), edited.meta.updatedAt)
        assertEquals("某书", edited.source)
        assertEquals("后来才懂", edited.reflection)
        assertNull(Quotes.edit(q, " ", "", "", clock))
    }

    @Test
    fun category_isTrimmedLimited_andKeptOnEditUnlessChanged() {
        val q = Quotes.create("句子", "", "", clock, category = " 生活 ")!!
        assertEquals("生活", q.category)
        assertNull(Quotes.create("句子", "", "", clock, category = "  ")!!.category)
        assertEquals(Quotes.MAX_CATEGORY_LENGTH, Quotes.normalizeCategory("一二三四五六七八")!!.length)
        assertEquals("生活", Quotes.edit(q, "改过的句子", "", "", clock)!!.category)
        assertEquals("读书", Quotes.edit(q, "句子", "", "", clock, category = "读书")!!.category)
        assertNull(Quotes.edit(q, "句子", "", "", clock, category = null)!!.category)
    }

    @Test
    fun categories_presetsFirst_thenCustomByFirstUse_withoutDuplicates() {
        fun quote(category: String?) = Quotes.create("句子", "", "", clock, category)!!.also { clock.advanceSeconds(60) }
        val history = listOf(quote("读书"), quote(null), quote("生活"), quote("旅行"), quote("读书"))
        assertEquals(Quotes.PRESET_CATEGORIES + listOf("读书", "旅行"), Quotes.categories(history.reversed()))
        assertEquals(Quotes.PRESET_CATEGORIES, Quotes.categories(emptyList()))
    }

    @Test
    fun daily_isStableForADay_cyclesBuiltIns_andSometimesPicksMine() {
        val builtIn = listOf("一", "二", "三")
        val day = LocalDate.of(2026, 10, 25)
        // 没有自己的句子：按日期顺序循环内置句子
        val week = (0L until 6).map { Quotes.daily(day.plusDays(it), builtIn, emptyList()) }
        assertEquals(week.take(3), week.drop(3))
        assertEquals(builtIn.toSet(), week.toSet())
        // 同一天结果不变；有自己的句子时，一段时间里两种来源都会出现
        val mine = listOf(Quotes.create("我收下的", "", "", clock)!!)
        assertEquals(Quotes.daily(day, builtIn, mine), Quotes.daily(day, builtIn, mine))
        val month = (0L until 30).map { Quotes.daily(day.plusDays(it), builtIn, mine) }
        assertTrue("我收下的" in month)
        assertTrue(month.any { it in builtIn })
    }
}

class MoodsTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))

    @Test
    fun create_requiresLabel_trimsAndLimitsLength() {
        assertNull(Moods.create(" ", "随便写写", clock))
        assertEquals("平静", Moods.create(" 平静 ", "", clock)!!.mood)
        assertEquals(Moods.MAX_LABEL_LENGTH, Moods.create("一二三四五六七八九十", "", clock)!!.mood.length)
    }

    @Test
    fun labels_presetsFirst_thenCustomByRecency_withoutDuplicates() {
        fun mood(label: String) = Moods.create(label, "", clock)!!.also { clock.advanceSeconds(60) }
        val history = listOf(mood("想家"), mood("平静"), mood("释然"), mood("想家"))
        assertEquals(Moods.PRESETS + listOf("想家", "释然"), Moods.labels(history))
        assertEquals(Moods.PRESETS, Moods.labels(emptyList()))
    }

    @Test
    fun edit_changesLabelAndNote() {
        val m = Moods.create("平静", "", clock)!!
        clock.advanceSeconds(60)
        val edited = Moods.edit(m, "满足", " 晚饭很好吃 ", clock)!!
        assertEquals("满足", edited.mood)
        assertEquals("晚饭很好吃", edited.note)
        assertEquals(m.meta.createdAt, edited.meta.createdAt)
    }
}

class EssaysTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00Z"))

    @Test
    fun emptyDraft_isNotSaved() {
        assertNull(Essays.draft(null, " ", "\n\n", clock))
    }

    @Test
    fun firstSave_assignsMeta_laterSavesKeepIt() {
        val first = Essays.draft(null, "", "第一段", clock)!!
        assertNull(first.title)
        assertEquals(LocalDate.of(2026, 10, 25), first.meta.day)

        clock.advanceSeconds(120)
        val second = Essays.draft(first.meta, "慢", "第一段\n第二段  \n", clock)!!
        assertEquals(first.meta.id, second.meta.id)
        assertEquals(first.meta.createdAt, second.meta.createdAt)
        assertEquals(clock.now(), second.meta.updatedAt)
        assertEquals("慢", second.title)
        assertEquals("第一段\n第二段", second.body)
    }

    @Test
    fun photosAlone_areEnoughToSave_andKeepTheirOrder() {
        val photos = listOf(Attachments.newName("jpg"), Attachments.newName("png"))
        val essay = Essays.draft(null, "", "", clock, photos)!!
        assertEquals(photos, essay.attachments)
        assertNull(Essays.draft(essay.meta, "", "", clock, emptyList()))
    }
}
