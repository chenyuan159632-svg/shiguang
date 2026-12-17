package com.shiguang.app.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.today
import java.time.LocalDate

/**
 * 当前的本地日期。页面开着跨过午夜、用户改时间或时区时，由系统广播触发重新计算；
 * 不用计时循环，既不耗电，也不会让 UI 测试等不到空闲。
 */
@Composable
fun rememberToday(clock: AppClock): LocalDate {
    val context = LocalContext.current
    var today by remember(clock) { mutableStateOf(clock.today()) }
    DisposableEffect(context, clock) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                today = clock.today()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        today = clock.today() // 注册期间可能已跨天
        onDispose { context.unregisterReceiver(receiver) }
    }
    return today
}
