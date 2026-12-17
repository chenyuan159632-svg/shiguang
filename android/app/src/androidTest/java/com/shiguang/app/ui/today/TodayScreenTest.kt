package com.shiguang.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.ShiguangTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TodayScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest() // 上海 2026-10-25 09:00
    private val records = InMemoryRecordRepository()
    private val opened = mutableListOf<Destination>()

    private fun show() = compose.setContent {
        ShiguangTheme { TodayScreen(records, clock, onOpen = { opened += it }, onBack = {}) }
    }

    @Test
    fun emptyDay_isQuiet() {
        show()
        compose.onNodeWithText("10月25日 · 星期日").assertIsDisplayed()
        compose.onNodeWithText("还没有计划").assertIsDisplayed()
        compose.onNodeWithText("今天还很安静。").assertIsDisplayed()
    }

    @Test
    fun showsTodaysPlansAndRecords_butNotOtherDays() {
        runBlocking {
            records.save(PlanRecord(RecordMeta.new(clock), "散步", doneAt = clock.now()))
            records.save(PlanRecord(RecordMeta.new(clock), "写信"))
            clock.advanceSeconds(5400) // 10:30
            records.save(SparkRecord(RecordMeta.new(clock), "窗外下雨了"))
            records.save(SparkRecord(RecordMeta.new(clock, day = LocalDate.of(2026, 10, 24)), "昨天的念头"))
        }
        show()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithText("写信").assertIsDisplayed()
        compose.onNodeWithText("窗外下雨了").assertIsDisplayed()
        compose.onNodeWithText("10:30").assertIsDisplayed()
        compose.onNodeWithText("灵光").assertIsDisplayed()
        compose.onNodeWithText("昨天的念头").assertDoesNotExist()
    }

    @Test
    fun checkingAPlanHere_savesIt() {
        runBlocking { records.save(PlanRecord(RecordMeta.new(clock), "写信")) }
        show()
        compose.onNodeWithContentDescription("写信").performClick()
        compose.onNodeWithText("1 / 1").assertIsDisplayed()
        assertTrue((records.snapshot.single() as PlanRecord).done)
    }

    @Test
    fun tappingOpensTheRightModule() {
        runBlocking { records.save(SparkRecord(RecordMeta.new(clock), "一个念头")) }
        show()
        compose.onNodeWithText("一个念头").performClick()
        compose.onNodeWithText("今日计划").performClick()
        assertEquals(listOf(Destination.Spark, Destination.Plan), opened)
    }
}
