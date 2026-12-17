package com.shiguang.app.ui.home

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.shiguang.app.ui.theme.ShiguangTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

// 使用固定时间驱动首页：真实时钟每帧重绘，测试框架永远等不到「空闲」
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val millis = mutableLongStateOf(epochMillis(LocalDateTime.of(2026, 10, 25, 9, 41, 30)))

    @Before
    fun setUp() {
        compose.setContent {
            ShiguangTheme { HomeScreen(millis, onOpen = {}) }
        }
    }

    @Test
    fun showsDateAndMotto() {
        compose.onNodeWithText("10月25日 · 星期日").assertIsDisplayed()
        compose.onNodeWithText("收藏此刻，也遇见新的自己。").assertIsDisplayed()
    }

    @Test
    fun clockDescription_followsTime_acrossMinuteAndDay() {
        compose.onNodeWithContentDescription("时钟，现在 9:41").assertIsDisplayed()

        millis.longValue = epochMillis(LocalDateTime.of(2026, 10, 25, 9, 42, 0))
        compose.onNodeWithContentDescription("时钟，现在 9:42").assertIsDisplayed()

        millis.longValue = epochMillis(LocalDateTime.of(2026, 10, 26, 0, 0, 5))
        compose.onNodeWithContentDescription("时钟，现在 0:00").assertIsDisplayed()
        compose.onNodeWithText("10月26日 · 星期一").assertIsDisplayed()
    }

    private fun epochMillis(time: LocalDateTime) = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
