package com.shiguang.app.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

// 留出余量：120Hz 下稳定隔一帧更新（≈60 帧），避免卡在 16ms 边界上时而多跳一帧
private const val MinFrameIntervalMillis = 12L

/**
 * 设备墙钟时间（epoch 毫秒），逐帧更新（上限约 60 帧/秒）。
 *
 * - 每帧重新读取 System.currentTimeMillis()，因此用户改时间、改时区或从后台回来都立即校准。
 * - 应用不可见时 Compose 的帧时钟会暂停，循环随之挂起，不额外耗电。
 * - [stepMillis] 不为空时改为按该步长（如 1 秒）对齐更新，用于减少动效模式。
 *
 * 只在绘制阶段读取返回值，避免每帧触发重组。
 */
@Composable
fun rememberWallClockMillis(stepMillis: Long? = null): State<Long> {
    val millis = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(stepMillis) {
        while (true) {
            if (stepMillis != null) {
                delay(stepMillis - System.currentTimeMillis() % stepMillis)
            }
            withFrameMillis {
                val now = System.currentTimeMillis()
                // 高刷屏上限制到约 60 帧：秒针尖每帧移动不足 1px，已足够顺滑，多画只是耗电
                if (stepMillis != null || now - millis.longValue >= MinFrameIntervalMillis) {
                    millis.longValue = now
                }
            }
        }
    }
    return millis
}

/** 系统「移除动画」（动画时长缩放为 0）是否开启。 */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
