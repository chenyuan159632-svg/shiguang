package com.shiguang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors

/** 页面题图：标题旁一个有颜色的小插画（比细线图标更有分量）。 */
enum class PageArt { Book, Heart, Bulb, Sun, Pen, Calendar, Cup, Box }

@Composable
fun PageArtIcon(art: PageArt, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Canvas(modifier.size(size)) {
        when (art) {
            PageArt.Book -> book()
            PageArt.Bulb -> bulb()
            PageArt.Sun -> sun()
            PageArt.Pen -> pen()
            PageArt.Calendar -> calendar()
            PageArt.Cup -> cup()
            PageArt.Box -> box()
            PageArt.Heart -> {
                drawPath(heartPath(), ShiguangColors.Blush)
                // 左上一点高光，让它像一个软软的贴纸
                drawOval(
                    ShiguangColors.Daylight.copy(alpha = 0.55f),
                    topLeft = p(0.24f, 0.28f),
                    size = Size(this.size.width * 0.14f, this.size.height * 0.09f),
                )
            }
        }
    }
}

/** 心形：[filled] 时为实心柔红，否则是一圈细线。 */
@Composable
fun HeartIcon(filled: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        if (filled) {
            drawPath(heartPath(), ShiguangColors.Blush)
        } else {
            drawPath(heartPath(), ShiguangColors.TextMuted, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.p(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.heartPath() = Path().apply {
    moveTo(p(0.5f, 0.86f).x, p(0.5f, 0.86f).y)
    cubicTo(p(0.12f, 0.62f).x, p(0.12f, 0.62f).y, p(0.04f, 0.38f).x, p(0.04f, 0.38f).y, p(0.16f, 0.24f).x, p(0.16f, 0.24f).y)
    cubicTo(p(0.28f, 0.10f).x, p(0.28f, 0.10f).y, p(0.44f, 0.14f).x, p(0.44f, 0.14f).y, p(0.5f, 0.28f).x, p(0.5f, 0.28f).y)
    cubicTo(p(0.56f, 0.14f).x, p(0.56f, 0.14f).y, p(0.72f, 0.10f).x, p(0.72f, 0.10f).y, p(0.84f, 0.24f).x, p(0.84f, 0.24f).y)
    cubicTo(p(0.96f, 0.38f).x, p(0.96f, 0.38f).y, p(0.88f, 0.62f).x, p(0.88f, 0.62f).y, p(0.5f, 0.86f).x, p(0.5f, 0.86f).y)
    close()
}

/** 一本摊开的书：焦糖色封面托着两页米白纸，页上几道细线。 */
private fun DrawScope.book() {
    val cover = Path().apply {
        moveTo(p(0.04f, 0.30f).x, p(0.04f, 0.30f).y)
        lineTo(p(0.04f, 0.84f).x, p(0.04f, 0.84f).y)
        quadraticTo(p(0.30f, 0.80f).x, p(0.30f, 0.80f).y, p(0.5f, 0.90f).x, p(0.5f, 0.90f).y)
        quadraticTo(p(0.70f, 0.80f).x, p(0.70f, 0.80f).y, p(0.96f, 0.84f).x, p(0.96f, 0.84f).y)
        lineTo(p(0.96f, 0.30f).x, p(0.96f, 0.30f).y)
        close()
    }
    drawPath(cover, ShiguangColors.Caramel)
    listOf(-1f, 1f).forEach { side ->
        fun x(t: Float) = 0.5f + side * t
        val page = Path().apply {
            moveTo(p(0.5f, 0.84f).x, p(0.5f, 0.84f).y)
            lineTo(p(0.5f, 0.26f).x, p(0.5f, 0.26f).y)
            quadraticTo(p(x(0.20f), 0.14f).x, p(x(0.20f), 0.14f).y, p(x(0.40f), 0.20f).x, p(x(0.40f), 0.20f).y)
            lineTo(p(x(0.40f), 0.78f).x, p(x(0.40f), 0.78f).y)
            quadraticTo(p(x(0.20f), 0.72f).x, p(x(0.20f), 0.72f).y, p(0.5f, 0.84f).x, p(0.5f, 0.84f).y)
            close()
        }
        drawPath(page, ShiguangColors.Card)
        drawPath(page, ShiguangColors.WoodLightEdge, style = Stroke(width = 1.dp.toPx()))
        listOf(0.36f, 0.48f, 0.60f).forEach { y ->
            drawLine(
                ShiguangColors.SandDeep,
                start = p(x(0.08f), y),
                end = p(x(0.32f), y - 0.03f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
    drawLine(ShiguangColors.CaramelDeep, p(0.5f, 0.26f), p(0.5f, 0.86f), strokeWidth = 1.2.dp.toPx())
}

/** 一只亮着的灯泡：暖白玻璃、焦糖色轮廓与几道光，浅木色灯座。 */
private fun DrawScope.bulb() {
    val outline = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    val glass = Path().apply {
        moveTo(p(0.38f, 0.66f).x, p(0.38f, 0.66f).y)
        cubicTo(p(0.38f, 0.56f).x, p(0.38f, 0.56f).y, p(0.24f, 0.50f).x, p(0.24f, 0.50f).y, p(0.24f, 0.36f).x, p(0.24f, 0.36f).y)
        cubicTo(p(0.24f, 0.20f).x, p(0.24f, 0.20f).y, p(0.36f, 0.12f).x, p(0.36f, 0.12f).y, p(0.5f, 0.12f).x, p(0.5f, 0.12f).y)
        cubicTo(p(0.64f, 0.12f).x, p(0.64f, 0.12f).y, p(0.76f, 0.20f).x, p(0.76f, 0.20f).y, p(0.76f, 0.36f).x, p(0.76f, 0.36f).y)
        cubicTo(p(0.76f, 0.50f).x, p(0.76f, 0.50f).y, p(0.62f, 0.56f).x, p(0.62f, 0.56f).y, p(0.62f, 0.66f).x, p(0.62f, 0.66f).y)
        close()
    }
    drawPath(glass, ShiguangColors.Daylight)
    drawPath(glass, ShiguangColors.Caramel, style = outline)
    // 灯丝
    val filament = Path().apply {
        moveTo(p(0.44f, 0.60f).x, p(0.44f, 0.60f).y)
        lineTo(p(0.44f, 0.44f).x, p(0.44f, 0.44f).y)
        quadraticTo(p(0.5f, 0.36f).x, p(0.5f, 0.36f).y, p(0.56f, 0.44f).x, p(0.56f, 0.44f).y)
        lineTo(p(0.56f, 0.60f).x, p(0.56f, 0.60f).y)
    }
    drawPath(filament, ShiguangColors.Caramel, style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round))
    // 灯座两道
    listOf(0.70f, 0.78f).forEach { y ->
        drawLine(ShiguangColors.WoodLightEdge, p(0.39f, y), p(0.61f, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
    }
    drawLine(ShiguangColors.WoodLightEdge, p(0.45f, 0.86f), p(0.55f, 0.86f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    // 光芒
    listOf(
        p(0.12f, 0.36f) to p(0.04f, 0.36f),
        p(0.88f, 0.36f) to p(0.96f, 0.36f),
        p(0.20f, 0.14f) to p(0.14f, 0.08f),
        p(0.80f, 0.14f) to p(0.86f, 0.08f),
        p(0.5f, 0.06f) to p(0.5f, 0.01f),
    ).forEach { (a, b) -> drawLine(ShiguangColors.Caramel, a, b, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round) }
}

/** 一轮小太阳：浅木色圆面、焦糖色细边，八道短短的光。 */
private fun DrawScope.sun() {
    val c = p(0.5f, 0.5f)
    val r = size.minDimension * 0.22f
    drawCircle(ShiguangColors.WoodLight, radius = r, center = c)
    drawCircle(ShiguangColors.Caramel, radius = r, center = c, style = Stroke(width = 1.6.dp.toPx()))
    repeat(8) { i ->
        val a = Math.toRadians(i * 45.0)
        val dx = kotlin.math.cos(a).toFloat()
        val dy = kotlin.math.sin(a).toFloat()
        val inner = size.minDimension * 0.32f
        val outer = size.minDimension * (if (i % 2 == 0) 0.46f else 0.41f)
        drawLine(
            ShiguangColors.Caramel,
            Offset(c.x + dx * inner, c.y + dy * inner),
            Offset(c.x + dx * outer, c.y + dy * outer),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** 一支斜放的钢笔，笔尖下一道墨迹。 */
private fun DrawScope.pen() {
    // 墨迹
    val ink = Path().apply {
        moveTo(p(0.10f, 0.86f).x, p(0.10f, 0.86f).y)
        cubicTo(p(0.24f, 0.78f).x, p(0.24f, 0.78f).y, p(0.30f, 0.94f).x, p(0.30f, 0.94f).y, p(0.46f, 0.86f).x, p(0.46f, 0.86f).y)
    }
    drawPath(ink, ShiguangColors.Walnut, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
    // 笔杆：从右上到左下的一条粗圆角线，末端笔帽
    drawLine(ShiguangColors.Caramel, p(0.84f, 0.12f), p(0.38f, 0.58f), strokeWidth = size.minDimension * 0.17f, cap = StrokeCap.Round)
    drawLine(ShiguangColors.CaramelDeep, p(0.84f, 0.12f), p(0.74f, 0.22f), strokeWidth = size.minDimension * 0.17f, cap = StrokeCap.Round)
    // 笔尖
    val nib = Path().apply {
        moveTo(p(0.32f, 0.54f).x, p(0.32f, 0.54f).y)
        lineTo(p(0.42f, 0.64f).x, p(0.42f, 0.64f).y)
        lineTo(p(0.20f, 0.78f).x, p(0.20f, 0.78f).y)
        close()
    }
    drawPath(nib, ShiguangColors.WoodLightEdge)
    drawLine(ShiguangColors.Walnut, p(0.34f, 0.62f), p(0.22f, 0.76f), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
}

/** 一页小台历：焦糖色顶栏、两个圆环，纸面上几排小点，其中一格圈出来。 */
private fun DrawScope.calendar() {
    val page = androidx.compose.ui.geometry.RoundRect(
        left = size.width * 0.12f, top = size.height * 0.18f,
        right = size.width * 0.88f, bottom = size.height * 0.88f,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.10f),
    )
    val pagePath = Path().apply { addRoundRect(page) }
    drawPath(pagePath, ShiguangColors.Card)
    drawPath(pagePath, ShiguangColors.WoodLightEdge, style = Stroke(width = 1.4.dp.toPx()))
    // 顶栏
    val band = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = size.width * 0.12f, top = size.height * 0.18f,
                right = size.width * 0.88f, bottom = size.height * 0.36f,
                topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.10f),
                topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.10f),
            ),
        )
    }
    drawPath(band, ShiguangColors.Caramel)
    // 圆环
    listOf(0.34f, 0.66f).forEach { x ->
        drawLine(ShiguangColors.Walnut, p(x, 0.10f), p(x, 0.24f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
    // 日期小点
    for (row in 0 until 3) {
        for (col in 0 until 4) {
            val c = p(0.25f + col * 0.167f, 0.48f + row * 0.13f)
            drawCircle(ShiguangColors.SandDeep, radius = size.minDimension * 0.025f, center = c)
        }
    }
    drawCircle(ShiguangColors.Caramel, radius = size.minDimension * 0.07f, center = p(0.583f, 0.61f), style = Stroke(width = 1.4.dp.toPx()))
}

/** 一杯冒着热气的茶：米白杯身、焦糖色细边与杯柄，两缕热气。 */
private fun DrawScope.cup() {
    val body = Path().apply {
        moveTo(p(0.18f, 0.40f).x, p(0.18f, 0.40f).y)
        lineTo(p(0.70f, 0.40f).x, p(0.70f, 0.40f).y)
        lineTo(p(0.66f, 0.80f).x, p(0.66f, 0.80f).y)
        quadraticTo(p(0.65f, 0.88f).x, p(0.65f, 0.88f).y, p(0.56f, 0.88f).x, p(0.56f, 0.88f).y)
        lineTo(p(0.32f, 0.88f).x, p(0.32f, 0.88f).y)
        quadraticTo(p(0.23f, 0.88f).x, p(0.23f, 0.88f).y, p(0.22f, 0.80f).x, p(0.22f, 0.80f).y)
        close()
    }
    val outline = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    drawPath(body, ShiguangColors.Card)
    drawPath(body, ShiguangColors.Caramel, style = outline)
    // 杯柄
    val handle = Path().apply {
        moveTo(p(0.69f, 0.50f).x, p(0.69f, 0.50f).y)
        cubicTo(p(0.90f, 0.48f).x, p(0.90f, 0.48f).y, p(0.90f, 0.74f).x, p(0.90f, 0.74f).y, p(0.67f, 0.72f).x, p(0.67f, 0.72f).y)
    }
    drawPath(handle, ShiguangColors.Caramel, style = outline)
    // 杯身一道浅木色
    drawLine(ShiguangColors.WoodLight, p(0.26f, 0.60f), p(0.62f, 0.60f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    // 热气
    listOf(0.36f, 0.52f).forEach { x ->
        val steam = Path().apply {
            moveTo(p(x, 0.32f).x, p(x, 0.32f).y)
            cubicTo(p(x - 0.06f, 0.24f).x, p(x - 0.06f, 0.24f).y, p(x + 0.06f, 0.18f).x, p(x + 0.06f, 0.18f).y, p(x, 0.08f).x, p(x, 0.08f).y)
        }
        drawPath(steam, ShiguangColors.SandDeep, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** 一只浅木收纳盒：盒盖略宽，正面一张小标签。 */
private fun DrawScope.box() {
    val outline = Stroke(width = 1.4.dp.toPx())
    fun rect(l: Float, t: Float, r: Float, b: Float, radius: Float) = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = size.width * l, top = size.height * t, right = size.width * r, bottom = size.height * b,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * radius),
            ),
        )
    }
    val body = rect(0.16f, 0.40f, 0.84f, 0.86f, 0.06f)
    drawPath(body, ShiguangColors.WoodLight)
    drawPath(body, ShiguangColors.WoodLightEdge, style = outline)
    val lid = rect(0.10f, 0.26f, 0.90f, 0.42f, 0.05f)
    drawPath(lid, ShiguangColors.Caramel)
    val label = rect(0.38f, 0.54f, 0.62f, 0.68f, 0.03f)
    drawPath(label, ShiguangColors.Card)
    drawLine(ShiguangColors.SandDeep, p(0.42f, 0.61f), p(0.58f, 0.61f), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
}
