package com.shiguang.app.ui.components

import java.time.LocalTime

/** 三根指针相对 12 点方向的顺时针角度（度）。 */
data class HandAngles(val hour: Float, val minute: Float, val second: Float)

/**
 * 由本地时间计算指针角度。三根指针都连续变化：
 * 秒针含纳秒部分，分针含秒，时针含分和秒，因此不会出现跳动。
 */
fun handAngles(time: LocalTime): HandAngles {
    val seconds = time.second + time.nano / 1_000_000_000.0
    val minutes = time.minute + seconds / 60.0
    val hours = time.hour % 12 + minutes / 60.0
    return HandAngles(
        hour = (hours * 30.0).toFloat(),
        minute = (minutes * 6.0).toFloat(),
        second = (seconds * 6.0).toFloat(),
    )
}
