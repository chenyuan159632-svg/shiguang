package com.shiguang.app.ui.essay

import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.performTouchInput
import java.io.ByteArrayInputStream
import com.shiguang.app.data.attachments.TestAttachments
import com.shiguang.app.ui.TestTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.InMemoryRecordRepository
import com.shiguang.app.domain.record.RecordMeta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EssayScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = AppClockForTest() // 上海 2026-10-25 09:00
    private val records = InMemoryRecordRepository()

    private val files = TestAttachments.store()

    private fun show() = compose.setContent { TestTheme { EssayScreen(records, clock, files, onBack = {}) } }
    private val title get() = compose.onAllNodes(hasSetTextAction())[0]
    private val body get() = compose.onAllNodes(hasSetTextAction())[1]

    @Test
    fun newEssay_autosaves_onceOnly_andShowsInList() {
        show()
        compose.onNodeWithText("还没有写过随笔。").assertIsDisplayed()
        compose.onNodeWithText("写一篇").performClick()

        body.performTextInput("第一段")
        // 停笔 0.8 秒后自动保存：等状态真正出现再断言，避免抢在保存之前检查
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("已保存 9:00").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("已保存 9:00").assertIsDisplayed()
        assertEquals(1, records.snapshot.size)
        body.performTextInput("，接着写")
        title.performTextInput("慢")
        compose.onNodeWithContentDescription("写完了，返回").performClick()

        compose.onNodeWithText("慢").assertIsDisplayed()
        val saved = records.snapshot.single() as EssayRecord // 多次保存仍只有一篇
        assertEquals("第一段，接着写", saved.body)
        assertEquals("慢", saved.title)
    }

    @Test
    fun emptyNewEssay_isNotSaved() {
        show()
        compose.onNodeWithText("写一篇").performClick()
        compose.onNodeWithContentDescription("写完了，返回").performClick()
        compose.onNodeWithText("还没有写过随笔。").assertIsDisplayed()
        assertTrue(records.snapshot.isEmpty())
    }

    @Test
    fun editExisting_updatesSameRecord() {
        val essay = EssayRecord(RecordMeta.new(clock), "旧的正文")
        runBlocking { records.save(essay) }
        show()
        compose.onNodeWithText("无题").assertIsDisplayed()

        compose.onNodeWithText("旧的正文").performClick()
        compose.onNodeWithText("编辑").performClick()
        title.performTextInput("有了标题")
        body.performTextReplacement("新的正文")
        compose.onNodeWithContentDescription("写完了，返回").performClick()

        compose.onNodeWithText("有了标题").assertIsDisplayed()
        val edited = records.snapshot.single() as EssayRecord
        assertEquals(essay.meta.id, edited.meta.id)
        assertEquals(essay.meta.createdAt, edited.meta.createdAt)
        assertEquals("新的正文", edited.body)
    }

    @Test
    fun failedSave_keepsEditorOpen_andSaysSo() {
        show()
        compose.onNodeWithText("写一篇").performClick()
        records.failSaves = true
        body.performTextInput("别弄丢我")
        compose.onNodeWithContentDescription("写完了，返回").performClick()

        compose.onNodeWithText("没能保存，内容还在。").assertIsDisplayed()
        compose.onNodeWithText("别弄丢我").assertIsDisplayed() // 仍在编辑器里

        records.failSaves = false
        compose.onNodeWithContentDescription("写完了，返回").performClick()
        compose.onNodeWithText("别弄丢我").assertIsDisplayed() // 回到列表，摘要可见
        assertEquals(1, records.snapshot.size)
    }

    @Test
    fun essayWithPhotos_showsThem_andTheViewerOpens() {
        val names = List(5) { files.write("png", ByteArrayInputStream(TINY_PNG)) }
        runBlocking { records.save(EssayRecord(RecordMeta.new(clock), "", title = "散步", attachments = names)) }
        show()
        compose.onNodeWithText("散步").assertIsDisplayed()
        compose.onNodeWithText("+2").assertIsDisplayed() // 列表里露出三张
        compose.onNodeWithContentDescription("第 1 张照片").performClick()
        compose.onNodeWithText("关闭").performClick()

        // 点标题本身：整张卡片的中心正好落在缩略图上
        compose.onNodeWithText("散步", useUnmergedTree = true).performClick()
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithContentDescription("第 5 张照片").assertExists()
        compose.onNodeWithContentDescription("第 2 张照片").performClick()
        compose.onNodeWithText("从随笔中移除").performClick()
        compose.waitUntil(5000) {
            (runBlocking { records.all() }.single() as EssayRecord).attachments == names - names[1]
        }
    }

    @Test
    fun voiceRecordings_areListed_underTheirEssay() {
        val voices = List(2) { files.write("m4a", ByteArrayInputStream(byteArrayOf(0))) }
        runBlocking { records.save(EssayRecord(RecordMeta.new(clock), "", title = "雨声", attachments = voices)) }
        show()
        compose.onNodeWithText("第 1 段录音").assertIsDisplayed()
        compose.onNodeWithText("第 2 段录音").assertIsDisplayed()
        compose.onNodeWithText("写一篇").performClick()
        compose.onNodeWithText("录音").assertIsDisplayed() // 编辑器底部有录音按钮
    }

    @Test
    fun menu_deleteFromEditor_thenUndoInList() {
        val essay = EssayRecord(RecordMeta.new(clock), "要删掉的一篇", title = "雨")
        runBlocking { records.save(essay) }
        show()
        compose.onNodeWithText("雨").performClick()
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithContentDescription("更多").performClick()
        compose.onNodeWithText("字数与时间").assertExists()
        compose.onNodeWithText("删除这篇").performClick()
        compose.onNodeWithText("删除这篇随笔？").assertIsDisplayed()
        compose.onNodeWithText("删除").performClick()

        compose.onNodeWithText("写一篇").assertIsDisplayed() // 回到列表
        compose.waitUntil(5000) { runBlocking { records.all() }.isEmpty() }
        compose.onNodeWithText("撤销").performClick()
        compose.waitUntil(5000) { runBlocking { records.all() } == listOf(essay) }
    }

    @Test
    fun menu_info_showsCharactersAndFiles() {
        runBlocking { records.save(EssayRecord(RecordMeta.new(clock), "今天 下雨", title = "雨")) }
        show()
        compose.onNodeWithText("雨").performClick()
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithContentDescription("更多").performClick()
        compose.onNodeWithText("字数与时间").performClick()
        compose.onNodeWithText("正文 4 字").assertIsDisplayed()
        compose.onNodeWithText("照片 0 张 · 录音 0 段").assertIsDisplayed()
        compose.onNodeWithText("算在 2026年10月25日").assertIsDisplayed()
    }

    @Test
    fun swipingACard_showsEditAndDelete_withoutExpanding() {
        runBlocking { records.save(EssayRecord(RecordMeta.new(clock), "很长的正文\n".repeat(40), title = "长文")) }
        show()
        compose.onNodeWithText("长文").performTouchInput { swipeLeft() } // 整张卡片从右划到左
        compose.onAllNodesWithText("编辑").onFirst().performClick() // 划开后露出的「编辑」
        compose.onAllNodes(hasSetTextAction())[1].assertExists() // 进入了编辑器
    }

    private companion object {
        /** 1×1 的 PNG。 */
        val TINY_PNG: ByteArray = android.util.Base64.decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==",
            android.util.Base64.DEFAULT,
        )
    }
}
