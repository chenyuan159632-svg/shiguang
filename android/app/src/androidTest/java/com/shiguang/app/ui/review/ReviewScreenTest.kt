package com.shiguang.app.ui.review

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.ShiguangTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class ReviewScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest() // 上海 2026-10-25（周日）09:00
    private val records = InMemoryRecordRepository()
    private val opened = mutableListOf<Destination>()

    private fun on(month: Int, day: Int) = RecordMeta.new(clock, day = LocalDate.of(2026, month, day))

    @Before
    fun setUp() {
        runBlocking {
            records.save(SparkRecord(on(10, 25), "今天的念头"))
            records.save(MoodRecord(on(10, 25), "平静"))
            records.save(QuoteRecord(on(10, 20), "十月的句子"))
            records.save(PlanRecord(on(10, 3), "十月三号的计划", doneAt = clock.now()))
            records.save(EssayRecord(on(9, 15), "九月的随笔"))
        }
        compose.setContent { ShiguangTheme { RecordCalendar(records, clock, onOpen = { opened += it }, onBack = {}) } }
        compose.onNodeWithText("月").performClick() // 以下多数测试针对月视图；周、年视图见最后两条
    }

    @Test
    fun monthView_groupsByDay_newestFirst_andCannotGoToFuture() {
        compose.onNodeWithText("2026年10月").assertIsDisplayed()
        compose.onNodeWithContentDescription("下个月").assertIsNotEnabled()
        compose.onNodeWithContentDescription("10月25日，有 2 条记录").assertExists()
        compose.onNodeWithContentDescription("10月19日").assertExists() // 无记录的日子
        compose.onNodeWithText("10月25日 · 星期日").assertIsDisplayed()
        compose.onNodeWithText("2 条").assertIsDisplayed()
        compose.onAllNodesWithText("今天的念头").onFirst().assertExists() // 摘要卡与列表里各一处
        scrollTo("十月三号的计划") // 懒加载列表：月历下方较远的日子要滚动到才会出现
        compose.onNodeWithText("十月三号的计划").assertIsDisplayed()
        compose.onNodeWithText("九月的随笔").assertDoesNotExist()
    }

    private fun scrollTo(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun filterByKind_affectsListAndCalendar() {
        compose.onAllNodesWithText("金句")[0].performClick() // 筛选条在列表之前
        compose.onNodeWithText("十月的句子").assertExists()
        compose.onNodeWithText("今天的念头").assertDoesNotExist()
        compose.onNodeWithContentDescription("10月20日，有 1 条记录").assertExists()
        compose.onNodeWithContentDescription("10月25日").assertExists() // 筛选后这天没有金句

        compose.onNodeWithText("全部").performClick()
        compose.onAllNodesWithText("今天的念头").onFirst().assertExists() // 摘要卡与列表里各一处
    }

    @Test
    fun previousMonth_showsSeptember() {
        compose.onNodeWithContentDescription("上个月").performClick()
        compose.onNodeWithText("2026年9月").assertIsDisplayed()
        compose.onNodeWithText("九月的随笔").assertExists()
        compose.onNodeWithText("今天的念头").assertDoesNotExist()
    }

    @Test
    fun dayView_fromCalendar_withDayNavigation() {
        compose.onNodeWithContentDescription("10月20日，有 1 条记录").performClick()
        compose.onNodeWithText("查看这一天").performClick()
        compose.onNodeWithText("10月20日 · 星期二").assertIsDisplayed()
        compose.onNodeWithText("十月的句子").assertIsDisplayed()

        compose.onNodeWithContentDescription("前一天").performClick()
        compose.onNodeWithText("10月19日 · 星期一").assertIsDisplayed()
        compose.onNodeWithText("这一天没有记录。").assertIsDisplayed()

        // 回到月视图
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("2026年10月").assertIsDisplayed()
    }

    @Test
    fun dayView_cannotGoPastToday() {
        compose.onNodeWithText("10月25日 · 星期日").performClick()
        compose.onNodeWithContentDescription("后一天").assertIsNotEnabled()
    }

    @Test
    fun tapping_opensModule_butPastPlansAreReadOnly() {
        scrollTo("十月的句子") // 月视图上方多了周 / 月 / 年分栏，这一条可能在屏幕外
        compose.onNodeWithText("十月的句子").performClick()
        assertEquals(listOf(Destination.Quote), opened)
        scrollTo("十月三号的计划")
        compose.onNodeWithText("十月三号的计划").assertIsDisplayed()
        compose.onNode(hasText("十月三号的计划") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun weekView_showsThisWeek_withMoodsKeywordsAndCounts() {
        compose.onNodeWithText("周").performClick()
        compose.onNodeWithText("10月19日 – 10月25日").assertIsDisplayed()
        compose.onNodeWithContentDescription("下一周").assertIsNotEnabled()
        compose.onNodeWithContentDescription("周日 平静").assertExists() // 心情曲线
        scrollTo("本周关键词")
        compose.onNodeWithText("本周关键词").assertIsDisplayed()
        // 上一周没有记录
        compose.onNodeWithContentDescription("上一周").performClick()
        compose.onNodeWithText("10月12日 – 10月18日").assertIsDisplayed()
        compose.onNodeWithText("这一周还没有记下心情。").assertIsDisplayed()
    }

    @Test
    fun yearView_showsMonths_andOpensOne() {
        compose.onNodeWithText("年").performClick()
        compose.onNodeWithText("2026年").assertIsDisplayed()
        compose.onNodeWithText("这一年 · 共 5 条").assertExists()
        scrollTo("9月")
        compose.onNodeWithText("9月").performClick()
        compose.onNodeWithText("2026年9月").assertIsDisplayed()
        compose.onNodeWithText("九月的随笔").assertExists()
    }

    @Test
    fun tappingADay_showsItsSummary_todayByDefault() {
        // 默认选中今天（10月25日）
        compose.onNodeWithContentDescription("10月25日，有 2 条记录").assertIsSelected()
        compose.onNodeWithText("共 2 条").assertIsDisplayed()

        compose.onNodeWithContentDescription("10月20日，有 1 条记录").performClick()
        compose.onNodeWithContentDescription("10月20日，有 1 条记录").assertIsSelected()
        compose.onNodeWithText("10月20日").assertIsDisplayed()
        compose.onNodeWithText("共 1 条").assertIsDisplayed()

        // 没有记录的一天：只说一句，不能点进去
        compose.onNodeWithContentDescription("10月19日").performClick()
        compose.onNodeWithText("这一天没有记录。").assertIsDisplayed()
        compose.onNodeWithText("查看这一天").assertDoesNotExist()
    }
}
