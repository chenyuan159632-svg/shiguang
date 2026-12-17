package com.shiguang.app.ui.components

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LocalizedTest {
    private val day = LocalDate.of(2026, 10, 25)

    @After
    fun backToChinese() {
        UiLanguage.english = false
    }

    @Test
    fun chinese_isTheDefault() {
        assertEquals("10月25日", monthDayText(day))
        assertEquals("10月25日 · 星期日", monthDayWeekdayText(day))
        assertEquals("2026年10月", monthTitleText(YearMonth.of(2026, 10)))
        assertEquals("开心", presetLabel("开心"))
        assertEquals("今天", dayLabel(day, day))
        assertEquals("2 张照片 · 1 段录音", attachmentsText(2, 1))
    }

    @Test
    fun traditional_preservesCustomLabelsAndUsesLocalizedUnits() {
        UiLanguage.code = "zh-Hant"
        assertEquals("開心", presetLabel("开心"))
        assertEquals("今天很开心", presetLabel("今天很开心"))
        assertEquals("2 張照片 · 1 段錄音", attachmentsText(2, 1))
        assertEquals("週計畫", words("周计划", "Weekly", "週計畫"))
        assertEquals("1 day", dayCount(1L))
        assertEquals("2 days", dayCount(2))
    }

    @Test
    fun english_datesLabelsAndCounts() {
        UiLanguage.english = true
        assertEquals("Oct 25", monthDayText(day))
        assertEquals("Sunday, Oct 25", monthDayWeekdayText(day))
        assertEquals("Oct 25, 2026", fullDateText(day))
        assertEquals("October 2026", monthTitleText(YearMonth.of(2026, 10)))
        assertEquals("Yesterday", dayLabel(day.minusDays(1), day))
        assertEquals("Happy", presetLabel("开心"))
        assertEquals("Work", presetLabel("工作"))
        assertEquals("想家", presetLabel("想家")) // 用户自己起的名字原样显示
        assertEquals("1 photo · 2 recordings", attachmentsText(1, 2))
    }
}
