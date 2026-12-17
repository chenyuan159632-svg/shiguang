package com.shiguang.app.ui

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import com.shiguang.app.data.settings.ThemeMode
import com.shiguang.app.data.settings.Reminder
import com.shiguang.app.data.settings.TextSize
import com.shiguang.app.data.settings.TestSettings
import com.shiguang.app.data.attachments.TestAttachments
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.InMemoryRecordRepository
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AppNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    // 内存存储：测试绝不写入手机上的真实数据库
    private val records = InMemoryRecordRepository()
    private val clock = AppClockForTest() // 上海 2026-10-25 09:00
    private val settings = TestSettings.create()

    @Before
    fun setUp() {
        compose.setContent {
            // 固定时间：避免真实时钟逐帧重绘让测试等不到空闲
            TestTheme {
                ShiguangApp(
                    records = records,
                    clock = clock,
                    attachments = TestAttachments.store(),
                    settings = settings,
                    wallClock = { remember { mutableLongStateOf(0L) } },
                )
            }
        }
    }

    @Test
    fun homeMessageEditsInlineAndCancelKeepsTheHomePage() {
        compose.onNodeWithText("写给自己").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.onNodeWithText("首页寄语").assertDoesNotExist()
        compose.onNodeWithText("保存").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("今日总览").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeHasSeparatePlansAndOneReviewEntry() {
        compose.onNodeWithText("时光回顾").assertDoesNotExist()
        compose.onNodeWithText("回顾").assertIsDisplayed()
        for ((entry, marker) in listOf("周计划" to "本周目标", "月计划" to "本月目标", "长期计划" to "还没有长期计划")) {
            compose.onNodeWithText(entry).assertIsDisplayed().performClick()
            compose.onNodeWithText(marker).assertIsDisplayed()
            compose.onNodeWithContentDescription("返回").performClick()
        }
    }

    @Test
    fun everyEntry_opensItsPage_andBackButtonReturnsHome() {
        val pages = listOf("今日总览", "我的计划", "灵光一现", "金句收录", "情绪手记", "思想随笔")
        pages.forEach { title ->
            compose.onNodeWithText(title).performScrollTo().performClick()
            // 每个页面用一处独有的文字确认确实打开了它
            val marker = when (title) {
                "灵光一现" -> "此刻想到什么"
                "我的计划" -> "先从一件小事开始"
                "今日总览" -> "今天的记录"
                "金句收录" -> "那句打动你的话"
                "情绪手记" -> "今天的心情是什么？\n选一个最接近的吧。"
                "思想随笔" -> "写一篇"
                else -> error("未知页面：$title")
            }
            compose.onNodeWithText(marker).assertIsDisplayed()
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
        }
    }

    @Test
    fun spark_savedInTwoSteps_fromHome_andStillThereAfterReopening() {
        // 第 1 步：点入口，输入框已聚焦，直接输入
        compose.onNodeWithText("灵光一现").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).assertIsFocused().performTextInput("在路上想到的")
        // 第 2 步：键盘完成键。提示只停留片刻，暂停测试时钟的自动推进再检查，避免被「快进」掉
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.mainClock.advanceTimeBy(500)
        assertShown("已留下。")
        compose.mainClock.autoAdvance = true
        assertEquals(1, records.snapshot.size)

        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("灵光一现").performScrollTo().performClick()
        assertShown("在路上想到的")
    }

    private fun systemBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun systemBack_inReviewDay_returnsToMonth_notHome() {
        runBlocking { records.save(SparkRecord(RecordMeta.new(clock), "今天的一个念头")) }
        compose.onNodeWithText("回顾").performClick()
        compose.onNodeWithText("月").performClick()
        compose.onNodeWithContentDescription("10月25日").performClick()
        compose.onNodeWithText("10月25日 · 星期日").assertIsDisplayed()
        systemBack()
        compose.onNodeWithText("2026年10月").assertIsDisplayed()
        systemBack()
        compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
    }

    @Test
    fun systemBack_inEssayEditor_savesAndReturnsToList_notHome() {
        compose.onNodeWithText("思想随笔").performScrollTo().performClick()
        compose.onNodeWithText("写一篇").performClick()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("用返回键离开")
        systemBack()
        compose.onNodeWithText("写一篇").assertIsDisplayed()
        compose.onNodeWithText("用返回键离开").assertIsDisplayed()
        assertEquals(1, records.snapshot.size)
    }

    @Test
    fun searchResult_opensQuoteWithoutCategoryAndExpandsIt() {
        runBlocking { records.save(QuoteRecord(RecordMeta.new(clock), "书里有另一种生活", category = "读书")) }
        compose.onNodeWithContentDescription("搜索").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("另一种")
        compose.onNodeWithText("书里有另一种生活").performClick()

        compose.onNodeWithText("读书").assertDoesNotExist()
        compose.onNodeWithText("编辑").assertIsDisplayed() // 这一条已展开
    }

    @Test
    fun bottomTabs_switchPages_andBackFromATabReturnsHome() {
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("把写下的生活，重新找回来。").assertIsDisplayed()
        compose.onNodeWithText("回顾").performClick()
        compose.onNodeWithText("10月19日 – 10月25日").assertIsDisplayed()
        compose.onNodeWithText("探索").performClick()
        compose.onNodeWithText("探索更多生活的可能", substring = true).assertIsDisplayed()
        // 切换栏目不叠加返回栈：从任何一栏返回都回到首页
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
    }

    @Test
    fun recordsTab_opensTheRecordWhereItLives() {
        runBlocking { records.save(SparkRecord(RecordMeta.new(clock), "记录页里的一条")) }
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("记录页里的一条").performClick()
        compose.onNodeWithText("那些一闪而过的想法", substring = true).assertIsDisplayed()
        compose.onNodeWithText("删除").assertIsDisplayed() // 已展开，可直接编辑或删除
    }

    @Test
    fun gear_opensSettings_withBackup() {
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("在系统字号之上再放大，所有页面都会跟着变。").assertDoesNotExist()
        compose.onNodeWithText("每天汇总一次待办和目标，可自选时间。").assertDoesNotExist()
        compose.onNodeWithText("数据与备份").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("导出备份").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performScrollTo().performClick() // 设置页变长了，先滚回顶部
        compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
    }

    @Test
    fun reminder_isOffByDefault_andTurningOffIsRemembered() {
        settings.setReminder(Reminder(enabled = true, minuteOfDay = 8 * 60 + 30))
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("提醒时间 08:30").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("记录提醒").performClick() // 关掉不需要权限
        compose.onNodeWithText("提醒时间 08:30").assertDoesNotExist()
        assertEquals(false, TestSettings.reopen().reminder.value.enabled)
        assertEquals(false, TestSettings.create().reminder.value.enabled) // 新装的默认关闭
    }

    @Test
    fun themeMode_followsSystemByDefault_andDarkIsRemembered() {
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("跟随系统").assertIsSelected()
        compose.onNodeWithText("深色").performClick()
        assertEquals(ThemeMode.Dark, TestSettings.reopen().themeMode.value)
    }

    @Test
    fun recentlyDeleted_fromSettings_restoresARecord() {
        val spark = SparkRecord(RecordMeta.new(clock), "删掉又想要回来的念头")
        runBlocking {
            records.save(spark)
            records.delete(spark.meta.id)
        }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("最近删除").performScrollTo().performClick()
        compose.onNodeWithText("删掉又想要回来的念头").assertIsDisplayed()
        compose.onNodeWithText("恢复").performClick()
        compose.onNodeWithText("这里是空的。").assertIsDisplayed()
        assertEquals(spark, runBlocking { records.get(spark.meta.id) })
    }

    @Test
    fun backupReminder_showsLastExport_andWarnsAfter30Days() {
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("尚未导出").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { settings.setLastExportAt(clock.now().minus(java.time.Duration.ofDays(1))) }
        compose.onNodeWithText("上次导出：昨天").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { settings.setLastExportAt(clock.now().minus(java.time.Duration.ofDays(40))) }
        compose.onNodeWithText("上次导出：9月15日（已超 30 天）").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun hideInRecents_isOffByDefault_andRemembered() {
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("在最近任务里隐藏内容").performScrollTo().assertIsOff()
        compose.onNodeWithText("在最近任务里隐藏内容").performClick()
        compose.onNodeWithText("在最近任务里隐藏内容").assertIsOn()
        assertEquals(true, TestSettings.reopen().hideInRecents.value)
    }

    @Test
    fun textSize_isChosenInSettings_andRemembered() {
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("标准").assertIsSelected()
        compose.onNodeWithText("更大").performClick()
        compose.onNodeWithText("更大").assertIsSelected()
        assertEquals(TextSize.Larger, settings.textSize.value)
        assertEquals(TextSize.Larger, TestSettings.reopen().textSize.value) // 重新读出偏好设置仍是「更大」
    }

    @Test
    fun systemBack_returnsHome() {
        compose.onNodeWithText("灵光一现").performScrollTo().performClick()
        compose.onNodeWithText("那些一闪而过的想法", substring = true).assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
    }

    @Test
    fun overview_countsOnlyTodaysRecords_andFollowsNewOnes() {
        runBlocking {
            records.save(SparkRecord(RecordMeta.new(clock), "一"))
            records.save(SparkRecord(RecordMeta.new(clock), "二"))
            records.save(PlanRecord(RecordMeta.new(clock), "计划"))
            records.save(QuoteRecord(RecordMeta.new(clock, day = LocalDate.of(2026, 10, 24)), "昨天的句子"))
        }
        compose.onNodeWithText("灵光一现").assert(hasText("2"))
        compose.onNodeWithText("我的计划").assert(hasText("1"))
        compose.onNodeWithText("金句收录").assert(hasText("0")) // 昨天的不算

        runBlocking { records.save(QuoteRecord(RecordMeta.new(clock), "今天的句子")) }
        compose.onNodeWithText("金句收录").assert(hasText("1"))
    }

    @Test
    fun quickRecord_opensTheChosenPage_andBackReturnsHome() {
        compose.onNodeWithContentDescription("快速记录").performClick()
        compose.onNode(hasText("金句收录") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithText("那句打动你的话").assertIsDisplayed()
        systemBack()
        compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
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

    @Test fun exploreKeepsTopicsAndOpensQuestion() {
        compose.onNodeWithText("探索").performClick()
        compose.onNodeWithText("今日一问").assertIsDisplayed()
        compose.onNodeWithText("换一换",substring=true).performClick()
        compose.onNodeWithText("自我成长").performClick()
        compose.onNodeWithText("灵感卡片").assertIsDisplayed()
        compose.onNodeWithText("写下答案",substring=true).performClick()
        compose.onNodeWithText("今日一问").assertDoesNotExist()
    }

    @Test fun weekBringsBackMoodAndMomentsWithoutEmptyBars() {
        runBlocking {
            records.save(com.shiguang.app.domain.record.MoodRecord(RecordMeta.new(clock),"平静"))
            records.save(SparkRecord(RecordMeta.new(clock),"在窗前读书"))
        }
        compose.onNodeWithText("回顾").performClick()
        compose.onNodeWithText("这周的心情").performClick()
        compose.onNodeWithText("心情足迹").assertIsDisplayed()
        compose.onNodeWithContentDescription("周日 平静").assertExists()
        compose.onNodeWithText("每日计划").assertDoesNotExist()
        compose.onNodeWithText("值得记住的瞬间").assertIsDisplayed()
        compose.onNodeWithText("在窗前读书").performClick()
        compose.onNodeWithText("在窗前读书").assertExists()
    }

    @Test fun extraCompletionsDoNotInflateDailyRatio() {
        runBlocking {
            records.save(PlanRecord(RecordMeta.new(clock),"晨读",clock.now()))
            records.save(PlanRecord(RecordMeta.new(clock),"散步"))
            records.save(PlanRecord(RecordMeta.new(clock),"学琴",clock.now(),com.shiguang.app.domain.record.PlanType.Custom))
        }
        compose.onNodeWithText("回顾").performClick()
        compose.onNode(hasText("日") and isNotSelected()).performClick()
        compose.onNodeWithText("50%").assertIsDisplayed()
        compose.onNodeWithText("今天还完成了").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("学琴").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("今日计划全部完成啦！").assertDoesNotExist()
    }

    @Test fun dailyPerfectAndYearNavigation() {
        runBlocking { records.save(PlanRecord(RecordMeta.new(clock),"晨读",clock.now())) }
        compose.onNodeWithText("回顾").performClick()
        compose.onNodeWithText("年").performClick()
        compose.onNodeWithContentDescription("10月 · 1").performClick()
        compose.onNodeWithContentDescription("10月25日").performClick()
        compose.onNodeWithText("今日计划全部完成啦！").assertIsDisplayed()
        compose.onNodeWithText("1 / 1   ·   100%").assertIsDisplayed()
    }

    @Test fun dueGroupsOpenDetailsAndCompleteDirectly() {
        val type = com.shiguang.app.domain.record.PlanType.Weekly
        val a = PlanRecord(RecordMeta.new(clock),"读书",type = type)
        val b = PlanRecord(RecordMeta.new(clock),"散步",type = type)
        runBlocking { records.save(a); records.save(b) }
        compose.onNodeWithText("今天 2 项到期").performScrollTo().performClick()
        try {
            compose.onNodeWithText("读书").performScrollTo().performClick()
            compose.onNodeWithText("计划详情").assertIsDisplayed()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithContentDescription("读书").performScrollTo().performClick()
            compose.onNodeWithText("散步 · 今天截止").performScrollTo().assertIsDisplayed()
        } finally {
            compose.onAllNodesWithText("散步 · 今天截止").fetchSemanticsNodes().firstOrNull()?.let {
                compose.onNodeWithText("散步 · 今天截止").performClick()
            }
        }
    }
}
