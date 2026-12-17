package com.shiguang.app.ui.search

import com.shiguang.app.ui.TestTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest()
    private val opened = mutableListOf<Record>()
    private val records = InMemoryRecordRepository(
        listOf(
            SparkRecord(RecordMeta.new(clock), "想去爬山，看看风景"),
            QuoteRecord(RecordMeta.new(clock), "山不在高", source = "陋室铭"),
            SparkRecord(RecordMeta.new(clock), "今天下雨了"),
        ),
    )

    @Before
    fun setUp() = compose.setContent {
        TestTheme { SearchScreen(records, clock, onOpen = { opened += it }, onBack = {}) }
    }

    private val box get() = compose.onNode(hasSetTextAction())

    @Test
    fun opensFocused_withAHint() {
        box.assertIsFocused()
        compose.onNodeWithText("输入关键字", substring = true).assertIsDisplayed()
    }

    @Test
    fun findsAcrossKinds_filtersByKind_andOpensTheModule() {
        box.performTextInput("山")
        compose.onNodeWithText("找到 2 条").assertIsDisplayed()
        compose.onNodeWithText("想去爬山，看看风景").assertIsDisplayed()
        compose.onNodeWithText("山不在高").assertIsDisplayed()

        compose.onAllNodesWithText("金句")[0].performClick() // [0] 是分栏；结果卡片上也有「金句」
        compose.onNodeWithText("找到 1 条").assertIsDisplayed()
        compose.onNodeWithText("想去爬山，看看风景").assertDoesNotExist()

        compose.onNodeWithText("山不在高").performClick()
        assertEquals("山不在高", (opened.single() as QuoteRecord).text)
    }

    @Test
    fun noMatch_saysSo() {
        box.performTextInput("大海")
        compose.onNodeWithText("没有找到相关的记录。").assertIsDisplayed()
    }
}
