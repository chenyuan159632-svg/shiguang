package com.shiguang.app.ui.plan

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performScrollTo
import com.shiguang.app.ui.TestTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.domain.record.RecordMeta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class PlanScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest() // 上海 2026-10-25 09:00
    private val today = LocalDate.of(2026, 10, 25)
    private val records = InMemoryRecordRepository()

    private fun seed(vararg plans: PlanRecord) = runBlocking { plans.forEach { records.save(it) } }
    private fun plan(text: String, day: LocalDate = today, done: Boolean = false, type: PlanType = PlanType.Daily) =
        PlanRecord(RecordMeta.new(clock, day = day), text, doneAt = if (done) clock.now() else null, type = type)

    private fun show(type: PlanType? = PlanType.Daily) = compose.setContent { TestTheme { PlanScreen(records, clock, onBack = {}, initialType = type) } }
    private val input get() = compose.onAllNodes(hasSetTextAction())[0]

    @Test
    fun emptyDay_focusesInput_andAddsWithImeAction() {
        show()
        compose.onNodeWithText("今天还没有计划。").assertIsDisplayed()
        input.assertIsFocused()
        input.performTextInput("读完第三章")
        input.performImeAction()
        compose.onNodeWithText("读完第三章").assertIsDisplayed()
        compose.onNodeWithText("已完成 0 / 1").assertIsDisplayed()
        assertEquals(1, records.snapshot.size)
    }

    @Test
    fun existingPlans_doNotPopKeyboard() {
        seed(plan("散步"))
        show()
        compose.onNodeWithText("散步").assertIsDisplayed()
        input.assertDoesNotExist() // 已有计划时输入框收起，点右下角 ＋ 才出现
    }

    @Test
    fun checkingOff_updatesProgress_andCanBeUndone() {
        seed(plan("散步"), plan("写信"))
        show()
        compose.onNodeWithContentDescription("散步").assertIsOff().performClick()
        compose.onNodeWithContentDescription("散步").assertIsOn()
        compose.onNodeWithText("已完成 1 / 2").assertIsDisplayed()
        assertTrue((records.snapshot.single { (it as PlanRecord).text == "散步" } as PlanRecord).done)

        compose.onNodeWithContentDescription("散步").performClick()
        compose.onNodeWithText("已完成 0 / 2").assertIsDisplayed()
    }

    @Test
    fun earlierUnfinished_isCollapsed_andCanBeMovedToToday() {
        seed(
            plan("今天的事"),
            plan("昨天没做完", day = today.minusDays(1)),
            plan("昨天做完了", day = today.minusDays(1), done = true),
            plan("十天前的", day = today.minusDays(10)),
        )
        show()
        compose.onNodeWithText("之前还有 1 件没完成").assertIsDisplayed()
        compose.onNodeWithText("昨天没做完").assertDoesNotExist() // 默认折叠

        compose.onNodeWithText("之前还有 1 件没完成").performClick()
        compose.onNodeWithText("昨天").assertIsDisplayed()
        compose.onNodeWithText("挪到今天").performClick()

        compose.onNodeWithText("之前还有 1 件没完成").assertDoesNotExist()
        compose.onNodeWithText("已完成 0 / 2").assertIsDisplayed()
        val moved = records.snapshot.filterIsInstance<PlanRecord>().single { it.text == "昨天没做完" }
        assertEquals(today, moved.meta.day)
    }

    @Test
    fun delete_thenUndo() {
        val p = plan("可能不做了")
        seed(p)
        show()
        compose.onNodeWithText("可能不做了").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("删除").performClick()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithText("可能不做了").assertDoesNotExist()
            compose.onNodeWithText("撤销").performClick()
            compose.mainClock.advanceTimeBy(500)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText("可能不做了").assertIsDisplayed()
        assertEquals(listOf(p), records.snapshot)
    }

    @Test
    fun moreMenu_hidesDone_andPutsDoneLast() {
        seed(plan("先做完的", done = true))
        clock.advanceSeconds(60)
        seed(plan("还没做"))
        show()
        fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("先做完的") < top("还没做")) // 默认按添加顺序

        compose.onNodeWithContentDescription("更多").performClick()
        compose.onNodeWithText("已完成的排到后面").performClick()
        assertTrue(top("还没做") < top("先做完的"))

        compose.onNodeWithContentDescription("更多").performClick()
        compose.onNodeWithText("隐藏已完成").performClick()
        compose.onNodeWithText("先做完的").assertDoesNotExist()
        compose.onNodeWithText("已完成 1 / 2").assertIsDisplayed() // 进度仍算全部
        assertEquals(2, records.snapshot.size) // 只改变显示，不动记录

        compose.onNodeWithContentDescription("更多").performClick()
        compose.onNodeWithText("显示已完成").performClick()
        compose.onNodeWithText("先做完的").assertIsDisplayed()
    }

    @Test
    fun plusButton_opensFocusedInput() {
        seed(plan("散步"))
        show()
        input.assertDoesNotExist()
        compose.onNodeWithContentDescription("再添一件").performClick()
        input.assertIsFocused()
        compose.onNodeWithContentDescription("再添一件").assertDoesNotExist()
        input.performTextInput("写信")
        input.performImeAction()
        compose.onNodeWithText("已完成 0 / 2").assertIsDisplayed()
    }

    @Test
    fun switchingDays_showsThatDay_andAddsToIt() {
        seed(plan("今天的事"), plan("明天的事", day = today.plusDays(1)))
        show()
        compose.onNodeWithText("今日安排").assertIsDisplayed()
        compose.onNodeWithContentDescription("后一天").performClick()
        compose.onNodeWithText("当天安排").assertIsDisplayed()
        compose.onNodeWithText("明天的事").assertIsDisplayed()
        compose.onNodeWithText("今天的事").assertDoesNotExist()

        compose.onNodeWithContentDescription("再添一件").performClick()
        input.performTextInput("顺路取快递")
        input.performImeAction()
        val added = records.snapshot.filterIsInstance<PlanRecord>().single { it.text == "顺路取快递" }
        assertEquals(today.plusDays(1), added.meta.day)

        compose.onNodeWithText("回到今天").performClick()
        compose.onNodeWithText("今天的事").assertIsDisplayed()
        compose.onNodeWithText("回到今天").assertDoesNotExist()
    }

    @Test
    fun dailyTab_excludesWeeklyMonthlyAndCustomPlans() {
        seed(plan("今日散步"), plan("周任务", type = PlanType.Weekly),
            plan("月任务", type = PlanType.Monthly), plan("跨日任务", type = PlanType.Custom))
        show()
        compose.onNodeWithText("今日散步").assertIsDisplayed()
        compose.onNodeWithText("周任务").assertDoesNotExist()
        compose.onNodeWithText("月任务").assertDoesNotExist()
        compose.onNodeWithText("跨日任务").assertDoesNotExist()
        compose.onNodeWithText("已完成 0 / 1").assertIsDisplayed()
    }

    @Test
    fun weekTab_showsOnlyWeeklyPlans() {
        seed(plan("散步"), plan("本周整理", type = PlanType.Weekly))
        show(PlanType.Weekly)
        compose.onNodeWithText("10月19日 – 10月25日").assertIsDisplayed()
        compose.onNodeWithText("本周整理").assertIsDisplayed()
        compose.onNodeWithText("散步").assertDoesNotExist()
    }

    @Test
    fun monthTab_showsOnlyMonthlyPlans() {
        seed(plan("散步"), plan("本月重点", type = PlanType.Monthly), plan("上个月的", day = today.minusMonths(1), type = PlanType.Monthly))
        show(PlanType.Monthly)
        compose.onNodeWithText("2026年10月").assertIsDisplayed()
        compose.onNodeWithText("本月重点").assertIsDisplayed()
        compose.onNodeWithText("散步").assertDoesNotExist()
        compose.onNodeWithContentDescription("上个月").performClick()
        compose.onNodeWithText("上个月的").assertIsDisplayed()
    }

    @Test
    fun weeklyAndMonthlyAllowFutureDatesOnly() {
        seed(plan("散步"))
        show(null)
        compose.onNodeWithText("新建").assertDoesNotExist()
        for (label in listOf("周计划", "月计划")) {
            compose.onNodeWithText(label).performClick()
            compose.onNodeWithText("时间范围").performScrollTo().performClick()
            compose.onNodeWithText("24").assertIsNotEnabled()
            compose.onNodeWithText("26").performClick()
            compose.onNodeWithText("25").assertIsNotEnabled()
            compose.onNodeWithText("31").performClick()
            compose.onNodeWithText("确认日期   ·   共 6 天").performClick()
            input.performTextInput(label)
            compose.onNodeWithText("创建计划").performScrollTo().performClick()
            compose.waitForIdle()
            val result = records.snapshot.filterIsInstance<PlanRecord>().single { it.text == label }
            assertEquals(today.plusDays(1), result.startDate)
            assertEquals(today.plusDays(6), result.endDate)
        }
    }

    @Test
    fun customCalendarAndInlineDescription() {
        seed(plan("散步"))
        show(null)
        compose.onNodeWithText("新建").assertDoesNotExist()
        compose.onNodeWithText("长期计划").performClick()
        input.performTextInput("整理照片")
        compose.onNodeWithText("时间范围").performScrollTo().performClick()
        compose.onNodeWithText("未来 30 天").performScrollTo().performClick()
        compose.onNodeWithText("确认日期   ·   共 30 天").performClick()
        compose.onNodeWithText("完整设置").assertDoesNotExist()
        compose.onNodeWithText("计划描述（选填）").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("关联上级计划（可选）").assertDoesNotExist()
    }

    @Test
    fun detailsKeepReflectionWithItsOwnPlan() {
        seed(plan("散步"), plan("周末", type = PlanType.Weekly))
        show(PlanType.Weekly)
        compose.onNodeWithText("计划回顾").assertDoesNotExist()
        compose.onNodeWithText("周末").performClick()
        compose.onNodeWithText("计划感想").performScrollTo().assertIsDisplayed()
        input.performTextInput("风很轻")
        compose.onNodeWithText("保存感想").performScrollTo().performClick()
        compose.waitForIdle()
        val plans = records.snapshot.filterIsInstance<PlanRecord>()
        assertEquals("风很轻", plans.single { it.type == PlanType.Weekly }.note)
        assertEquals(null, plans.single { it.type == PlanType.Daily }.note)
    }

    @Test
    fun newTab_createsWeeklyPlan_andDailyStillOpensQuickInput() {
        seed(plan("散步"))
        show(null)
        compose.onNodeWithText("新建").assertDoesNotExist()
        compose.onNodeWithText("规划一周的目标").performClick()
        compose.onNodeWithText("快速创建").assertIsDisplayed()
        input.performTextInput("整理本周资料")
        compose.onNodeWithText("创建计划").performScrollTo().performClick()
        val weekly = records.snapshot.filterIsInstance<PlanRecord>().single { it.text == "整理本周资料" }
        assertEquals(com.shiguang.app.domain.record.PlanType.Weekly, weekly.type)

        compose.onNodeWithText("今日计划").performClick()
        compose.onNodeWithText("今日安排").assertIsDisplayed()
        input.assertIsFocused()
    }
}
