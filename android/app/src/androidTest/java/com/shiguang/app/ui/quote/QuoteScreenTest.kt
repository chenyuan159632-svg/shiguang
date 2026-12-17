package com.shiguang.app.ui.quote

import com.shiguang.app.ui.TestTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.QuoteRecord
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class QuoteScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest()
    private val records = InMemoryRecordRepository()

    @Before
    fun setUp() = compose.setContent { TestTheme { QuoteScreen(records, clock, onBack = {}) } }

    private fun field(placeholder: String) = compose.onNodeWithText(placeholder)

    /** 键盘弹出时页面还在移动，点击可能落空：先收起键盘，再滚到按钮点。 */
    private fun save() {
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("收下").performScrollTo().performClick()
    }

    /**
     * 句子列表在页头、分栏、今日一句、表单、小标题之后，懒加载：先滚到第一条。
     * 今日一句有时会选中自己收下的句子，同一句可能出现两次：列表里的那条总是最后一个。
     */
    private fun scrollToList() {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
    }

    @Test
    fun optionalFields_appearOnlyAfterTheSentence() {
        compose.onNodeWithText("出处（可不填）").assertDoesNotExist()
        compose.onNodeWithText("收下").assertIsNotEnabled()
        field("那句打动你的话").performTextInput("凡是过往，皆为序章。")
        compose.onNodeWithText("出处（可不填）").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("你的感悟（可不填）").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun save_thenEdit_keepsTheSameRecord() {
        field("那句打动你的话").performTextInput("凡是过往，皆为序章。")
        field("出处（可不填）").performTextInput("莎士比亚《暴风雨》")
        save()

        scrollToList()
        compose.onNodeWithText("—— 莎士比亚《暴风雨》").assertIsDisplayed()
        field("出处（可不填）").assertDoesNotExist() // 表单已清空并收起
        val saved = records.snapshot.single() as QuoteRecord
        assertEquals(null, saved.reflection)

        // 编辑：内容回到表单，补上感悟
        compose.onAllNodesWithText("凡是过往，皆为序章。").onLast().performClick()
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithText("保存修改").assertExists() // 已进入编辑；键盘弹起时按钮可能被挡在下面
        field("你的感悟（可不填）").performTextReplacement("别回头太久")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("保存修改").performScrollTo().performClick()

        scrollToList()
        compose.onNodeWithText("别回头太久").assertIsDisplayed()
        val edited = records.snapshot.single() as QuoteRecord
        assertEquals(saved.meta.id, edited.meta.id)
        assertEquals(saved.meta.createdAt, edited.meta.createdAt)
        assertEquals("别回头太久", edited.reflection)
        assertEquals("莎士比亚《暴风雨》", edited.source)
    }

    @Test
    fun cancelEditing_leavesRecordUnchanged() {
        field("那句打动你的话").performTextInput("原句")
        save()
        val saved = records.snapshot.single()

        scrollToList()
        compose.onAllNodesWithText("原句").onLast().performClick()
        compose.onNodeWithText("编辑").performClick()
        compose.onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("原句")).performTextReplacement("改了一半")
        compose.onNodeWithText("取消").performClick()

        compose.onNodeWithText("收下").assertIsNotEnabled()
        assertEquals(saved, records.snapshot.single())
    }

    @Test
    fun dailyHeart_collectsOnce_intoMine() {
        compose.onNodeWithText("今日一句").assertIsDisplayed()
        compose.onNodeWithContentDescription("收下这句").performClick()

        val saved = records.snapshot.single() as QuoteRecord
        assertEquals(null, saved.category)
        // 收下后心形变成「已收下」，再点也不会重复收录或删除
        compose.onNodeWithContentDescription("已收下").performClick()
        assertEquals(1, records.snapshot.size)
    }

    @Test
    fun keywordSearchMatchesPartialSentencesWithoutTabs() {
        compose.onNodeWithText("我的").assertDoesNotExist()
        compose.onNodeWithContentDescription("添加分类").assertDoesNotExist()
        field("那句打动你的话").performTextInput("晚风很舒服")
        save()
        field("搜索金句、出处或感悟").performScrollTo().performTextInput("晚舒")
        compose.onNodeWithText("晚风很舒服").assertIsDisplayed()
        compose.onNodeWithText("找到 1 条").assertIsDisplayed()
        compose.onNodeWithText("清空搜索").performClick()
        compose.onNodeWithText("今日一句").assertIsDisplayed()
    }

    @Test
    fun searchMatchesSources() {
        field("那句打动你的话").performTextInput("摘录")
        field("出处（可不填）").performTextInput("海边日记")
        save()
        field("搜索金句、出处或感悟").performScrollTo().performTextInput("海边")
        compose.onNodeWithText("摘录").assertIsDisplayed()
        compose.onNodeWithText("—— 海边日记").assertIsDisplayed()
    }
}
