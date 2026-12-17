package com.shiguang.app.ui.spark

import com.shiguang.app.ui.TestTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SparkScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest() // 上海 2026-10-25 09:00
    private val records = InMemoryRecordRepository()

    private fun show() = compose.setContent {
        TestTheme { SparkScreen(records, clock, onBack = {}) }
    }

    private val input get() = compose.onNode(hasSetTextAction())

    @Test
    fun opensWithFocusedInput_andEmptyState() {
        show()
        input.assertIsFocused()
        compose.onNodeWithText("还没有留下什么。").assertIsDisplayed()
        compose.onNodeWithText("留下").assertIsNotEnabled()
    }

    @Test
    fun save_addsToTop_clearsInput_andShowsFeedback() {
        records.apply { kotlinx.coroutines.runBlocking { save(SparkRecord(RecordMeta.new(clock), "更早的一条")) } }
        clock.advanceSeconds(60)
        show()

        input.performTextInput("  窗外下雨了 ")
        withPausedClock {
            compose.onNodeWithText("留下").assertIsEnabled().performClick()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithText("已留下。").assertIsDisplayed()
        }
        assertShown("窗外下雨了")
        assertShown("今天 9:01")
        compose.onNodeWithText("此刻想到什么").assertIsDisplayed() // 输入框已清空
        val saved = records.snapshot.filterIsInstance<SparkRecord>().sortedByDescending { it.meta.createdAt }
        assertEquals(listOf("窗外下雨了", "更早的一条"), saved.map { it.text })
    }

    @Test
    fun imeDone_saves() {
        show()
        input.performTextInput("用完成键保存")
        input.performImeAction()
        assertShown("用完成键保存")
        assertEquals(1, records.snapshot.size)
    }

    @Test
    fun blankInput_cannotBeSaved() {
        show()
        input.performTextInput("   ")
        compose.onNodeWithText("留下").assertIsNotEnabled()
        input.performImeAction()
        assertTrue(records.snapshot.isEmpty())
    }

    @Test
    fun failedSave_keepsInput_andSaysSo() {
        records.failSaves = true
        show()
        input.performTextInput("别弄丢我")
        withPausedClock {
            compose.onNodeWithText("留下").performClick()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithText("没能保存，内容还在，请再试一次。").assertIsDisplayed()
        }
        compose.onNodeWithText("别弄丢我").assertIsDisplayed()
        assertTrue(records.snapshot.isEmpty())
    }

    @Test
    fun delete_thenUndo_restoresTheSameRecord() {
        val spark = SparkRecord(RecordMeta.new(clock), "可能会删掉的想法")
        kotlinx.coroutines.runBlocking { records.save(spark) }
        show()

        scrollToList()
        compose.onNodeWithText("可能会删掉的想法").performClick()
        scrollToList() // 展开后「删除」在卡片下方，再滚一次
        withPausedClock {
            compose.onNodeWithText("删除").performClick()
            compose.mainClock.advanceTimeBy(1_000) // 撤销窗口为 5 秒，这里仍在窗口内
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2) // 提示在表单里
            compose.onNodeWithText("已删除。").assertIsDisplayed()
            compose.onNodeWithText("可能会删掉的想法").assertDoesNotExist()
            assertTrue(records.snapshot.isEmpty())

            compose.onNodeWithText("撤销").performClick()
            compose.mainClock.advanceTimeBy(500)
        }
        scrollToList()
        compose.onNodeWithText("可能会删掉的想法").assertIsDisplayed()
        assertEquals(listOf(spark), records.snapshot)
    }

    @Test
    fun undo_isGone_afterFiveSeconds() {
        kotlinx.coroutines.runBlocking { records.save(SparkRecord(RecordMeta.new(clock), "删了就算了")) }
        show()
        scrollToList()
        compose.onNodeWithText("删了就算了").performClick()
        scrollToList() // 展开后「删除」在卡片下方，再滚一次
        withPausedClock {
            compose.onNodeWithText("删除").performClick()
            compose.mainClock.advanceTimeBy(5_500)
            compose.onNodeWithText("撤销").assertDoesNotExist()
        }
        assertTrue(records.snapshot.isEmpty())
    }

    @Test
    fun longSpark_isFolded_andTapUnfoldsIt() {
        val long = "很长的一段想法，".repeat(30)
        kotlinx.coroutines.runBlocking { records.save(SparkRecord(RecordMeta.new(clock), long)) }
        kotlinx.coroutines.runBlocking { records.save(SparkRecord(RecordMeta.new(clock), "短的一句")) }
        show()

        assertShown("展开") // 只有长的那条被折叠
        compose.onNodeWithText(long).performScrollTo().performClick()
        assertShown("收起")
        compose.onNodeWithText("展开").assertDoesNotExist()
        compose.onNodeWithText(long).performScrollTo().performClick()
        assertShown("展开")
    }

    /** 输入框聚焦时键盘占去下半屏，分栏与表单之后的列表可能在屏幕外：把列表的第一条尽量滚到上面。 */
    private fun scrollToList() {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(4)
    }

    /** 提示只停留几秒；暂停测试时钟的自动推进，按需手动推进时间，检查才可靠。 */
    private fun withPausedClock(block: () -> Unit) {
        compose.waitForIdle() // 先让此前的输入、展开等变化完全落定，再暂停
        compose.mainClock.autoAdvance = false
        try {
            block()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun categoryTab_filtersList_andNewSparkJoinsThatCategory() {
        kotlinx.coroutines.runBlocking { records.save(SparkRecord(RecordMeta.new(clock), "生活里的一件事", category = "生活")) }
        show()
        compose.onAllNodesWithText("工作")[0].performClick() // 列表分类筛选
        assertShown("这个分类里还没有灵光。")
        compose.onNodeWithText("生活里的一件事").assertDoesNotExist()

        input.performTextInput("周会前想到的")
        compose.onNodeWithText("留下").performClick()
        assertShown("周会前想到的")
        assertShown("工作 · 今天 9:00")
        assertEquals("工作", records.snapshot.filterIsInstance<SparkRecord>().single { it.text == "周会前想到的" }.category)

        compose.onNodeWithText("全部").performScrollTo().performClick()
        assertShown("生活里的一件事")
    }

    @Test
    fun draftCategoryDoesNotFilterTheList() {
        show()
        compose.onNodeWithText("未分类", substring = true).performClick()
        compose.onNode(androidx.compose.ui.test.hasText("创意") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isPopup())).performClick()
        compose.onNodeWithText("创意  ⌄").assertIsDisplayed()
        input.performTextInput("新的想法")
        compose.onNodeWithText("留下").performClick()
        compose.waitForIdle()
        assertEquals("创意", records.snapshot.filterIsInstance<SparkRecord>().single().category)
    }

    @Test
    fun plusButton_bringsBackTheInput() {
        val spark = SparkRecord(RecordMeta.new(clock), "从搜索来的那条")
        kotlinx.coroutines.runBlocking { records.save(spark) }
        // 从搜索定位到某一条时不弹键盘，＋ 才会出现
        compose.setContent { TestTheme { SparkScreen(records, clock, onBack = {}, focusId = spark.meta.id) } }
        compose.onNodeWithContentDescription("写一条灵光").performClick()
        input.assertIsFocused()
    }

    /**
     * 键盘弹出的动画还在进行时，可见区域会继续变小，刚滚进来的条目又被挤出去：
     * 反复滚到它，直到它稳定地显示出来（最多等 5 秒）。
     */
    private fun assertShown(text: String) {
        compose.waitUntil(5_000) {
            runCatching {
                // 懒加载列表只组合屏幕上的条目：先让列表滚到它，再确认它显示出来
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
                compose.onNodeWithText(text).assertIsDisplayed()
            }.isSuccess
        }
    }
}
