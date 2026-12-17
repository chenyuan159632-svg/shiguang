package com.shiguang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors
import java.time.Instant
import java.time.ZoneId

/**
 * 极简模拟时钟：细刻度、几何指针，光从左上方来，阴影落向右下。
 * [epochMillis] 只在绘制阶段读取，指针每帧重绘但不触发重组。
 */
@Composable
fun Clock(epochMillis: State<Long>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val time = Instant.ofEpochMilli(epochMillis.value).atZone(ZoneId.systemDefault()).toLocalTime()
        val angles = handAngles(time)
        val r = size.minDimension / 2f
        val c = center

        drawFace(c, r)
        drawTicks(c, r)

        // 指针投影：同一组指针向右下错开一点，极淡
        val shadowOffset = Offset(1.5.dp.toPx(), 2.5.dp.toPx())
        val shadow = ShiguangColors.Umber.copy(alpha = 0.10f)
        drawHands(c + shadowOffset, r, angles, shadow, shadow, shadow)
        drawHands(c, r, angles, ShiguangColors.Umber, ShiguangColors.Umber, ShiguangColors.Rust)

        drawCircle(ShiguangColors.Charcoal, radius = r * 0.03f, center = c)
        drawCircle(ShiguangColors.Rust, radius = r * 0.014f, center = c)
    }
}

private fun DrawScope.drawFace(c: Offset, r: Float) {
    // 墙上的柔和落影
    val shadowCenter = c + Offset(r * 0.04f, r * 0.07f)
    drawCircle(
        brush = Brush.radialGradient(
            0.86f to ShiguangColors.Umber.copy(alpha = 0.10f),
            1f to Color.Transparent,
            center = shadowCenter,
            radius = r * 1.06f,
        ),
        radius = r * 1.06f,
        center = shadowCenter,
    )
    drawCircle(ShiguangColors.PaperRaised, radius = r * 0.98f, center = c)
    drawCircle(ShiguangColors.LineStrong, radius = r * 0.98f, center = c, style = Stroke(1.dp.toPx()))
    drawCircle(ShiguangColors.Line, radius = r * 0.94f, center = c, style = Stroke(0.75.dp.toPx()))
}

private fun DrawScope.drawTicks(c: Offset, r: Float) {
    val outer = r * 0.88f
    for (i in 0 until 60) {
        val isHour = i % 5 == 0
        val length = if (isHour) r * 0.085f else r * 0.035f
        rotate(degrees = i * 6f, pivot = c) {
            drawLine(
                color = if (isHour) ShiguangColors.Umber else ShiguangColors.SandDeep,
                start = Offset(c.x, c.y - outer),
                end = Offset(c.x, c.y - outer + length),
                strokeWidth = if (isHour) 1.6.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Butt,
            )
        }
    }
}

private fun DrawScope.drawHands(
    c: Offset,
    r: Float,
    angles: HandAngles,
    hourColor: Color,
    minuteColor: Color,
    secondColor: Color,
) {
    drawHand(c, angles.hour, length = r * 0.50f, tail = r * 0.08f, width = r * 0.036f, hourColor)
    drawHand(c, angles.minute, length = r * 0.74f, tail = r * 0.10f, width = r * 0.022f, minuteColor)
    drawHand(c, angles.second, length = r * 0.82f, tail = r * 0.18f, width = maxOf(r * 0.008f, 1.dp.toPx()), secondColor)
}

private fun DrawScope.drawHand(c: Offset, degrees: Float, length: Float, tail: Float, width: Float, color: Color) {
    rotate(degrees = degrees, pivot = c) {
        drawLine(
            color = color,
            start = Offset(c.x, c.y + tail),
            end = Offset(c.x, c.y - length),
            strokeWidth = width,
            cap = StrokeCap.Round,
        )
    }
}
