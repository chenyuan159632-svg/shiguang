package com.shiguang.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import com.shiguang.app.ui.theme.ShiguangTheme
import kotlinx.coroutines.awaitCancellation

/**
 * 测试用的外壳：主题 + 不弹出系统键盘。
 * 输入框照常获得焦点、能输入、能按完成键（都走语义操作）；只是不请求输入法，
 * 这样版面不随手机上装的键盘高低而变，断言不会因为条目被键盘挤到屏幕外而失败。
 * 键盘弹出时的实际版面在真机上手动核对。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TestTheme(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
        ShiguangTheme(content = content)
    }
}
