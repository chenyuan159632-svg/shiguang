package com.shiguang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors

/** 各模块与顶栏的细线小图标。与时钟、箭头同一种线条语言，不引入图标库。 */
enum class Glyph { Plan, Spark, Quote, Mood, Essay, Review, Search, Settings, Plus, Home, Records, Explore, More }

@Composable
fun GlyphIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = ShiguangColors.Walnut,
) {
    Canvas(modifier.size(size)) {
        val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Glyph.Plan -> plan(color, stroke)
            Glyph.Spark -> spark(color, stroke)
            Glyph.Quote -> quote(color, stroke)
            Glyph.Mood -> mood(color, stroke)
            Glyph.Essay -> essay(color, stroke)
            Glyph.Review -> review(color, stroke)
            Glyph.Search -> search(color, stroke)
            Glyph.Settings -> settings(color, stroke)
            Glyph.Plus -> plus(color)
            Glyph.Home -> home(color, stroke)
            Glyph.Records -> records(color, stroke)
            Glyph.Explore -> explore(color, stroke)
            Glyph.More -> more(color)
        }
    }
}

private fun DrawScope.p(x: Float, y: Float) = Offset(size.width * x, size.height * y)

/** 圆角方框里一个勾。 */
private fun DrawScope.plan(color: Color, stroke: Stroke) {
    drawRoundRect(color, p(0.16f, 0.16f), Size(size.width * 0.68f, size.height * 0.68f), CornerRadius(size.width * 0.16f), style = stroke)
    val check = Path().apply {
        moveTo(p(0.33f, 0.52f).x, p(0.33f, 0.52f).y)
        lineTo(p(0.46f, 0.64f).x, p(0.46f, 0.64f).y)
        lineTo(p(0.68f, 0.38f).x, p(0.68f, 0.38f).y)
    }
    drawPath(check, color, style = stroke)
}

/** 一大一小两颗四角星。 */
private fun DrawScope.spark(color: Color, stroke: Stroke) {
    drawPath(star(p(0.44f, 0.56f), size.width * 0.34f), color, style = stroke)
    drawPath(star(p(0.78f, 0.22f), size.width * 0.12f), color, style = stroke)
}

private fun star(c: Offset, r: Float) = Path().apply {
    moveTo(c.x, c.y - r)
    quadraticTo(c.x, c.y, c.x + r, c.y)
    quadraticTo(c.x, c.y, c.x, c.y + r)
    quadraticTo(c.x, c.y, c.x - r, c.y)
    quadraticTo(c.x, c.y, c.x, c.y - r)
    close()
}

/** 一对引号：圆点加向下的尾巴。 */
private fun DrawScope.quote(color: Color, stroke: Stroke) {
    listOf(0.32f, 0.66f).forEach { x ->
        val c = p(x, 0.42f)
        val r = size.width * 0.10f
        drawCircle(color, radius = r, center = c)
        val tail = Path().apply {
            moveTo(c.x + r * 0.9f, c.y)
            quadraticTo(c.x + r * 0.9f, c.y + r * 2.4f, c.x - r * 0.6f, c.y + r * 3.0f)
        }
        drawPath(tail, color, style = stroke)
    }
}

/** 一颗心。 */
private fun DrawScope.mood(color: Color, stroke: Stroke) {
    val heart = Path().apply {
        moveTo(p(0.5f, 0.82f).x, p(0.5f, 0.82f).y)
        cubicTo(p(0.12f, 0.58f).x, p(0.12f, 0.58f).y, p(0.06f, 0.30f).x, p(0.06f, 0.30f).y, p(0.30f, 0.22f).x, p(0.30f, 0.22f).y)
        cubicTo(p(0.42f, 0.18f).x, p(0.42f, 0.18f).y, p(0.50f, 0.28f).x, p(0.50f, 0.28f).y, p(0.50f, 0.34f).x, p(0.50f, 0.34f).y)
        cubicTo(p(0.50f, 0.28f).x, p(0.50f, 0.28f).y, p(0.58f, 0.18f).x, p(0.58f, 0.18f).y, p(0.70f, 0.22f).x, p(0.70f, 0.22f).y)
        cubicTo(p(0.94f, 0.30f).x, p(0.94f, 0.30f).y, p(0.88f, 0.58f).x, p(0.88f, 0.58f).y, p(0.5f, 0.82f).x, p(0.5f, 0.82f).y)
        close()
    }
    drawPath(heart, color, style = stroke)
}

/** 一页纸，三行字。 */
private fun DrawScope.essay(color: Color, stroke: Stroke) {
    drawRoundRect(color, p(0.22f, 0.14f), Size(size.width * 0.56f, size.height * 0.72f), CornerRadius(size.width * 0.08f), style = stroke)
    listOf(0.36f to 0.66f, 0.50f to 0.66f, 0.64f to 0.52f).forEach { (y, end) ->
        drawLine(color, p(0.34f, y), p(end, y), stroke.width, StrokeCap.Round)
    }
}

/** 一面小钟：回看走过的时间。 */
private fun DrawScope.review(color: Color, stroke: Stroke) {
    drawCircle(color, radius = size.width * 0.34f, center = p(0.5f, 0.5f), style = stroke)
    drawLine(color, p(0.5f, 0.5f), p(0.5f, 0.30f), stroke.width, StrokeCap.Round)
    drawLine(color, p(0.5f, 0.5f), p(0.64f, 0.58f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.search(color: Color, stroke: Stroke) {
    drawCircle(color, radius = size.width * 0.26f, center = p(0.44f, 0.44f), style = stroke)
    drawLine(color, p(0.63f, 0.63f), p(0.84f, 0.84f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.settings(color: Color, stroke: Stroke) {
    val c = p(0.5f, 0.5f)
    drawCircle(color, radius = size.width * 0.26f, center = c, style = stroke)
    drawCircle(color, radius = size.width * 0.10f, center = c, style = stroke)
    for (i in 0 until 8) {
        val a = Math.toRadians(i * 45.0)
        val inner = size.width * 0.30f
        val outer = size.width * 0.40f
        drawLine(
            color,
            Offset(c.x + inner * kotlin.math.cos(a).toFloat(), c.y + inner * kotlin.math.sin(a).toFloat()),
            Offset(c.x + outer * kotlin.math.cos(a).toFloat(), c.y + outer * kotlin.math.sin(a).toFloat()),
            stroke.width * 1.4f,
            StrokeCap.Round,
        )
    }
}

private fun DrawScope.plus(color: Color) {
    val w = 2.dp.toPx()
    drawLine(color, p(0.5f, 0.12f), p(0.5f, 0.88f), w, StrokeCap.Round)
    drawLine(color, p(0.12f, 0.5f), p(0.88f, 0.5f), w, StrokeCap.Round)
}

/** 横排三个小圆点（更多）。 */
private fun DrawScope.more(color: Color) {
    val r = size.width * 0.07f
    listOf(0.22f, 0.5f, 0.78f).forEach { drawCircle(color, r, p(it, 0.5f)) }
}

/** 一间小屋：尖顶与门。 */
private fun DrawScope.home(color: Color, stroke: Stroke) {
    val roof = Path().apply {
        moveTo(p(0.16f, 0.48f).x, p(0.16f, 0.48f).y)
        lineTo(p(0.5f, 0.18f).x, p(0.5f, 0.18f).y)
        lineTo(p(0.84f, 0.48f).x, p(0.84f, 0.48f).y)
    }
    drawPath(roof, color, style = stroke)
    val walls = Path().apply {
        moveTo(p(0.26f, 0.40f).x, p(0.26f, 0.40f).y)
        lineTo(p(0.26f, 0.82f).x, p(0.26f, 0.82f).y)
        lineTo(p(0.74f, 0.82f).x, p(0.74f, 0.82f).y)
        lineTo(p(0.74f, 0.40f).x, p(0.74f, 0.40f).y)
    }
    drawPath(walls, color, style = stroke)
    drawLine(color, p(0.44f, 0.82f), p(0.44f, 0.62f), stroke.width, StrokeCap.Round)
    drawLine(color, p(0.44f, 0.62f), p(0.56f, 0.62f), stroke.width, StrokeCap.Round)
    drawLine(color, p(0.56f, 0.62f), p(0.56f, 0.82f), stroke.width, StrokeCap.Round)
}

/** 一本记事本：外框加两行字。 */
private fun DrawScope.records(color: Color, stroke: Stroke) {
    drawRoundRect(color, p(0.20f, 0.14f), Size(size.width * 0.60f, size.height * 0.72f), CornerRadius(size.width * 0.08f), style = stroke)
    drawLine(color, p(0.20f, 0.32f), p(0.80f, 0.32f), stroke.width, StrokeCap.Round)
    listOf(0.50f to 0.66f, 0.64f to 0.56f).forEach { (y, end) ->
        drawLine(color, p(0.32f, y), p(end, y), stroke.width, StrokeCap.Round)
    }
}

/** 一枚指南针：圆圈加一根斜向的菱形指针。 */
private fun DrawScope.explore(color: Color, stroke: Stroke) {
    drawCircle(color, radius = size.width * 0.34f, center = p(0.5f, 0.5f), style = stroke)
    val needle = Path().apply {
        moveTo(p(0.64f, 0.36f).x, p(0.64f, 0.36f).y)
        lineTo(p(0.55f, 0.55f).x, p(0.55f, 0.55f).y)
        lineTo(p(0.36f, 0.64f).x, p(0.36f, 0.64f).y)
        lineTo(p(0.45f, 0.45f).x, p(0.45f, 0.45f).y)
        close()
    }
    drawPath(needle, color, style = stroke)
}
