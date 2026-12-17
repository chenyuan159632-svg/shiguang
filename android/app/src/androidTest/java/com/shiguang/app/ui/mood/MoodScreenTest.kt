package com.shiguang.app.ui.mood

import com.shiguang.app.ui.TestTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.Moods
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MoodScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest()
    private val records = InMemoryRecordRepository()

    @Before
    fun setUp() = compose.setContent { TestTheme { MoodScreen(records, clock, onBack = {}) } }

    /** 记录列表在表单卡片下方，懒加载：先滚到第一条历史记录（页头、表单、标题之后）。 */
    private fun scrollToHistory() {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
    }

    @Test
    fun presets_areShown_andALabelIsRequired() {
        Moods.PRESETS.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("记下").assertIsNotEnabled()
        compose.onNodeWithText("平静").performClick()
        compose.onNodeWithText("平静").assertIsSelected()
        compose.onNodeWithText("记下").assertIsEnabled()
    }

    @Test
    fun saveWithNote_showsInList() {
        compose.onNodeWithText("满足").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("晚饭很好吃")
        // 键盘弹出时页面还在移动，点击可能落空：先收起键盘，再滚到按钮点
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("记下").performScrollTo().performClick()

        scrollToHistory()
        compose.onNodeWithText("晚饭很好吃").assertIsDisplayed()
        val saved = records.snapshot.single() as MoodRecord
        assertEquals("满足", saved.mood)
        assertEquals("晚饭很好吃", saved.note)
    }

    @Test
    fun customLabel_isUsed_thenOfferedNextTime() {
        compose.onNodeWithText("＋ 自定义").performClick()
        compose.onNodeWithText("一个词").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("想家") // 自定义输入框在心情文字框之上
        compose.onNodeWithText("用这个").performClick()
        compose.onNodeWithText("想家").assertIsSelected()
        compose.onNodeWithText("记下").performClick()

        assertEquals("想家", (records.snapshot.single() as MoodRecord).mood)
        scrollToHistory()
        // 列表里的这条 + 标签区新出现的「想家」
        assertEquals(2, compose.onAllNodesWithText("想家").fetchSemanticsNodes().size)
    }

    @Test
    fun edit_changesLabel_keepsRecord() {
        compose.onNodeWithText("疲惫").performClick()
        compose.onNodeWithText("记下").performClick()
        val saved = records.snapshot.single() as MoodRecord

        scrollToHistory()
        compose.onAllNodesWithText("疲惫")[1].performClick() // 列表中的那条
        compose.onNodeWithText("编辑").performClick()
        compose.onAllNodesWithText("疲惫")[0].assertIsSelected() // 标签区的那个
        compose.onNodeWithText("期待").performClick()
        compose.onNodeWithText("保存修改").performClick()

        val edited = records.snapshot.single() as MoodRecord
        assertEquals(saved.meta.id, edited.meta.id)
        assertEquals("期待", edited.mood)
    }
}
