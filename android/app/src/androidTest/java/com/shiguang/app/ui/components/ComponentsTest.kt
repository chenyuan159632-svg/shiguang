package com.shiguang.app.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsSelected
import org.junit.Assert.assertTrue
import com.shiguang.app.ui.TestTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun narrowEnglishControlsHaveRoomForLargeText() {
        val labels = listOf("All", "Plans", "Sparks", "Quotes", "Moods", "Journal")
        val actions = listOf("Reset", "7 days", "30 days", "Month end")
        compose.setContent {
            com.shiguang.app.ui.theme.ShiguangTheme(textScale = 1.35f) {
                Column(Modifier.width(264.dp)) {
                    SoftTabs(labels, 0, {})
                    ActionGroup { actions.forEach { QuietButton(it, {}, compact = true) } }
                    AccentButton("＋ Add Long-term plan", {})
                }
            }
        }
        (labels + actions + "＋ Add Long-term plan").forEach { label ->
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(results) }
            // Centered text may use a paragraph as wide as the whole tab. Check
            // visible glyphs against the actual clickable area, not the paragraph box.
            val bounds = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            val layout = results.single()
            assertTrue(label, !layout.didOverflowHeight && layout.size.height <= bounds.height + 1f)
            assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1))
            repeat(layout.lineCount) { line ->
                val lineWidth = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue("$label needs $lineWidth px in $bounds",
                    !layout.isLineEllipsized(line) && lineWidth <= bounds.width + 1f)
            }
        }
    }

    @Test
    fun tabsFillWidthAndRemainBalancedAfterSelection() {
        val items = listOf("全部", "计划", "灵光", "金句", "心情", "随笔")
        var narrow by mutableStateOf(false)
        var selected by mutableIntStateOf(0)
        compose.setContent {
            TestTheme {
                SoftTabs(items, selected, { selected = it },
                    Modifier.width(if (narrow) 244.dp else 332.dp).testTag("filters"))
            }
        }
        fun verify(rows: Int) {
            val bar = compose.onNodeWithTag("filters").fetchSemanticsNode().boundsInRoot
            val groups = items.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }.groupBy { it.top }
            assertEquals(rows, groups.size)
            groups.values.forEach { row ->
                assertEquals(6 / rows, row.size)
                assertTrue(row.maxOf { it.width } - row.minOf { it.width } <= 1.1f)
                val left = row.first().left - bar.left
                val right = bar.right - row.last().right
                assertTrue(kotlin.math.abs(left - right) < 1.1f && right < bar.width * .025f)
            }
        }
        verify(1)
        compose.onNodeWithText("随笔").performClick().assertIsSelected()
        verify(1)
        compose.runOnIdle { narrow = true }
        verify(2)
    }

    @Test
    fun paperTextField_showsPlaceholder_thenTypedText() {
        var text by mutableStateOf("")
        compose.setContent {
            TestTheme { PaperTextField(text, { text = it }, placeholder = "此刻想到什么") }
        }
        compose.onNodeWithText("此刻想到什么").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("窗外下雨了")
        assertEquals("窗外下雨了", text)
        compose.onNodeWithText("窗外下雨了").assertExists()
        compose.onNodeWithText("此刻想到什么").assertDoesNotExist()
    }

    @Test
    fun buttons_invokeOnClick_onlyWhenEnabled() {
        val clicks = mutableIntStateOf(0)
        compose.setContent {
            TestTheme {
                Column {
                    AccentButton("保存", onClick = { clicks.intValue++ })
                    QuietButton("取消", onClick = { clicks.intValue += 10 })
                    AccentButton("不可用", onClick = { clicks.intValue += 100 }, enabled = false)
                }
            }
        }
        compose.onNodeWithText("保存").assertHasClickAction().performClick()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("不可用").assertIsNotEnabled()
        assertEquals(11, clicks.intValue)
    }

}
