package com.shiguang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors

/** 细线箭头，与时钟同样的几何语言；不引入图标库。 */
enum class ChevronDirection { Left, Right }

@Composable
fun Chevron(
    direction: ChevronDirection,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    color: Color = ShiguangColors.Umber,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val (tipX, tailX) = when (direction) {
            ChevronDirection.Left -> w * 0.30f to w * 0.66f
            ChevronDirection.Right -> w * 0.70f to w * 0.34f
        }
        val stroke = 1.25.dp.toPx()
        drawLine(color, Offset(tailX, h * 0.16f), Offset(tipX, h * 0.5f), stroke, StrokeCap.Round)
        drawLine(color, Offset(tipX, h * 0.5f), Offset(tailX, h * 0.84f), stroke, StrokeCap.Round)
    }
}
