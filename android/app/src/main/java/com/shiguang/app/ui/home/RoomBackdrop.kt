package com.shiguang.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors

/**
 * 首页的房间：暖色墙面、窗光、右上方的小搁板与垂吊植物，
 * 下方一张浅木桌，桌上一摞书、一只杯子和一盆绿植。
 * 全部用矢量绘制，随尺寸缩放；静态画面，不参与逐帧重绘。
 */
@Composable
fun RoomBackdrop(deskHeight: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val deskTop = size.height - deskHeight.toPx()
        drawWall(deskTop)
        drawWindowLight(deskTop)
        drawShelfWithTrailingPlant(deskTop)
        drawDesk(deskTop)
        val surfaceY = deskTop + (size.height - deskTop) * 0.55f
        drawBooks(surfaceY)
        drawMug(Offset(size.width * 0.40f, surfaceY))
        drawPottedPlant(Offset(size.width * 0.83f, surfaceY), scale = 0.82f)
    }
}

private fun DrawScope.drawWall(deskTop: Float) {
    drawRect(
        Brush.verticalGradient(
            0f to ShiguangColors.Wall,
            1f to ShiguangColors.Paper,
            endY = deskTop,
        ),
    )
    // 左上方的一团柔光
    val glow = Offset(size.width * 0.18f, deskTop * 0.18f)
    drawCircle(
        Brush.radialGradient(
            0f to ShiguangColors.Daylight.copy(alpha = 0.85f),
            1f to Color.Transparent,
            center = glow,
            radius = size.width * 0.75f,
        ),
        radius = size.width * 0.75f,
        center = glow,
    )
}

/** 2×2 窗格的斜向光斑，从左上往右下渐隐。 */
private fun DrawScope.drawWindowLight(deskTop: Float) {
    val x0 = size.width * 0.04f
    val y0 = deskTop * 0.08f
    val paneW = size.width * 0.15f
    val paneH = deskTop * 0.22f
    val gap = 6.dp.toPx()
    val skew = 0.5f
    val brush = Brush.linearGradient(
        0f to ShiguangColors.Daylight.copy(alpha = 0.9f),
        1f to ShiguangColors.Daylight.copy(alpha = 0f),
        start = Offset(x0, y0),
        end = Offset(x0 + paneW * 2 + paneH * 2 * skew, y0 + paneH * 2.2f),
    )
    for (row in 0..1) {
        for (col in 0..1) {
            val top = y0 + row * (paneH + gap)
            val left = x0 + col * (paneW + gap) + (top - y0) * skew
            drawPath(parallelogram(left, top, paneW, paneH, skew), brush)
        }
    }
}

/** 右上方墙上的小木搁板，放一小盆垂吊植物。 */
private fun DrawScope.drawShelfWithTrailingPlant(deskTop: Float) {
    val shelfY = deskTop * 0.30f
    val left = size.width * 0.76f
    val right = size.width + 4.dp.toPx() // 伸出画面右缘，像是从墙边延伸过来
    val thick = 5.dp.toPx()
    drawRect(ShiguangColors.Umber.copy(alpha = 0.06f), Offset(left, shelfY + thick), Size(right - left, 6.dp.toPx()))
    drawRoundRect(ShiguangColors.WoodLight, Offset(left, shelfY), Size(right - left, thick), CornerRadius(2.dp.toPx()))
    drawLine(ShiguangColors.WoodLightEdge, Offset(left, shelfY + thick), Offset(right, shelfY + thick), 1.dp.toPx())

    // 小陶盆
    val potW = size.width * 0.075f
    val potH = potW * 0.8f
    val potCx = size.width * 0.85f
    drawPot(Offset(potCx, shelfY), potW, potH)
    // 两条垂下来的藤
    val leafLen = 9.dp.toPx()
    listOf(-0.35f to 1.0f, 0.4f to 0.75f).forEachIndexed { index, (dx, reach) ->
        val start = Offset(potCx + potW * dx, shelfY - potH * 0.85f)
        val end = Offset(start.x + potW * dx * 1.2f, shelfY + deskTop * 0.30f * reach)
        val vine = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(start.x + potW * (if (index == 0) -0.9f else 0.9f), (start.y + end.y) / 2, end.x, end.y)
        }
        drawPath(vine, ShiguangColors.LeafDeep, style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
        for (i in 1..5) {
            val t = i / 5.5f
            val x = lerpQuad(start.x, start.x + potW * (if (index == 0) -0.9f else 0.9f), end.x, t)
            val y = lerpQuad(start.y, (start.y + end.y) / 2, end.y, t)
            val angle = if (i % 2 == 0) 130f else 230f
            drawLeaf(Offset(x, y), angle, leafLen * (1f - t * 0.25f), leafLen * 0.45f, leafColor(i + index))
        }
    }
}

private fun DrawScope.drawDesk(deskTop: Float) {
    val w = size.width
    val surfaceH = (size.height - deskTop) * 0.55f
    val edgeTop = deskTop + surfaceH
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent,
            1f to ShiguangColors.Umber.copy(alpha = 0.07f),
            startY = deskTop - 8.dp.toPx(),
            endY = deskTop,
        ),
        topLeft = Offset(0f, deskTop - 8.dp.toPx()),
        size = Size(w, 8.dp.toPx()),
    )
    drawRect(
        Brush.verticalGradient(
            0f to ShiguangColors.WoodLightEdge,
            0.35f to ShiguangColors.WoodLight,
            1f to ShiguangColors.WoodLight,
            startY = deskTop,
            endY = edgeTop,
        ),
        topLeft = Offset(0f, deskTop),
        size = Size(w, surfaceH),
    )
    // 木纹
    val grain = ShiguangColors.WoodLightEdge.copy(alpha = 0.35f)
    listOf(0.30f, 0.58f, 0.82f).forEachIndexed { i, t ->
        val y = deskTop + surfaceH * t
        val path = Path().apply {
            moveTo(0f, y)
            quadraticTo(w * (0.35f + 0.15f * i), y + (if (i % 2 == 0) 2f else -2f).dp.toPx(), w, y)
        }
        drawPath(path, grain, style = Stroke(0.75.dp.toPx()))
    }
    // 窗光落在桌面上
    drawPath(parallelogram(w * 0.05f, deskTop, w * 0.38f, surfaceH, 0.8f), ShiguangColors.Daylight.copy(alpha = 0.18f))
    // 桌沿立面
    drawRect(ShiguangColors.WoodLightEdge, Offset(0f, edgeTop), Size(w, size.height - edgeTop))
    drawLine(ShiguangColors.Daylight.copy(alpha = 0.45f), Offset(0f, edgeTop), Offset(w, edgeTop), 1.dp.toPx())
}

/** 桌面左侧平放的三本书。 */
private fun DrawScope.drawBooks(base: Float) {
    val w = size.width
    val left0 = w * 0.07f
    val books = listOf(
        Book(0.25f, 11.dp, 0.dp, ShiguangColors.Walnut),
        Book(0.22f, 8.dp, 6.dp, ShiguangColors.PaperRaised),
        Book(0.20f, 9.dp, 2.dp, ShiguangColors.Caramel),
    )
    drawRoundRect(
        ShiguangColors.Umber.copy(alpha = 0.16f),
        topLeft = Offset(left0 + 3.dp.toPx(), base - 1.dp.toPx()),
        size = Size(w * books[0].widthFraction, 4.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx()),
    )
    var bottom = base
    books.forEach { book ->
        val h = book.thickness.toPx()
        val bookW = w * book.widthFraction
        val left = left0 + book.inset.toPx()
        val top = bottom - h
        drawRoundRect(book.color, Offset(left, top), Size(bookW, h), CornerRadius(1.5.dp.toPx()))
        val band = if (book.color == ShiguangColors.PaperRaised) ShiguangColors.SandDeep else ShiguangColors.Paper.copy(alpha = 0.35f)
        drawLine(band, Offset(left + bookW * 0.1f, top + h * 0.5f), Offset(left + bookW * 0.9f, top + h * 0.5f), 0.75.dp.toPx())
        bottom = top
    }
}

private data class Book(val widthFraction: Float, val thickness: Dp, val inset: Dp, val color: Color)

/** 一只米白色的杯子，冒着两缕热气。 */
private fun DrawScope.drawMug(base: Offset) {
    val mugW = 22.dp.toPx()
    val mugH = 24.dp.toPx()
    val left = base.x - mugW / 2
    val top = base.y - mugH
    drawRoundRect(ShiguangColors.Umber.copy(alpha = 0.14f), Offset(left + 2.dp.toPx(), base.y - 2.dp.toPx()), Size(mugW, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
    drawArc(
        ShiguangColors.SandDeep,
        startAngle = -90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(left + mugW - 5.dp.toPx(), top + mugH * 0.22f),
        size = Size(11.dp.toPx(), mugH * 0.45f),
        style = Stroke(2.dp.toPx()),
    )
    drawRoundRect(ShiguangColors.PaperRaised, Offset(left, top), Size(mugW, mugH), CornerRadius(3.dp.toPx(), 5.dp.toPx()))
    drawRoundRect(ShiguangColors.SandDeep, Offset(left, top), Size(mugW, mugH), CornerRadius(3.dp.toPx(), 5.dp.toPx()), style = Stroke(1.dp.toPx()))
    drawLine(ShiguangColors.Caramel.copy(alpha = 0.6f), Offset(left + 2.dp.toPx(), top + mugH * 0.62f), Offset(left + mugW - 2.dp.toPx(), top + mugH * 0.62f), 1.5.dp.toPx())
    val steam = ShiguangColors.Umber.copy(alpha = 0.16f)
    listOf(-0.18f, 0.16f).forEach { dx ->
        val x = base.x + mugW * dx
        val path = Path().apply {
            moveTo(x, top - 3.dp.toPx())
            cubicTo(x - 4.dp.toPx(), top - 8.dp.toPx(), x + 4.dp.toPx(), top - 12.dp.toPx(), x, top - 17.dp.toPx())
        }
        drawPath(path, steam, style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** 桌上一盆绿植：陶盆加一丛向上散开的叶子。 */
private fun DrawScope.drawPottedPlant(base: Offset, scale: Float) {
    val potW = size.width * 0.15f * scale
    val potH = potW * 0.85f
    val stemTop = Offset(base.x, base.y - potH * 0.9f)
    val leaves = listOf(
        -62f to 0.78f, -38f to 1.00f, -16f to 1.18f, 6f to 1.22f, 26f to 1.08f, 48f to 0.92f, 70f to 0.70f, -2f to 0.85f,
    )
    val unit = potW * 0.75f
    leaves.forEachIndexed { i, (angle, length) ->
        drawLeaf(stemTop, angle, unit * length, unit * length * 0.36f, leafColor(i))
    }
    drawPot(base, potW, potH)
}

private fun DrawScope.drawPot(base: Offset, potW: Float, potH: Float) {
    drawRoundRect(
        ShiguangColors.Umber.copy(alpha = 0.14f),
        Offset(base.x - potW * 0.45f + 2.dp.toPx(), base.y - 2.dp.toPx()),
        Size(potW * 0.9f, 4.dp.toPx()),
        CornerRadius(2.dp.toPx()),
    )
    val body = Path().apply {
        moveTo(base.x - potW / 2, base.y - potH * 0.82f)
        lineTo(base.x + potW / 2, base.y - potH * 0.82f)
        lineTo(base.x + potW * 0.36f, base.y)
        lineTo(base.x - potW * 0.36f, base.y)
        close()
    }
    drawPath(body, ShiguangColors.Pot)
    drawRoundRect(
        ShiguangColors.Pot,
        Offset(base.x - potW * 0.55f, base.y - potH),
        Size(potW * 1.1f, potH * 0.22f),
        CornerRadius(2.dp.toPx()),
    )
    drawLine(
        ShiguangColors.WoodLightEdge,
        Offset(base.x - potW * 0.5f, base.y - potH * 0.78f),
        Offset(base.x + potW * 0.5f, base.y - potH * 0.78f),
        1.dp.toPx(),
    )
}

/** 一片叶子：从 [base] 出发，[angle] 为 0 时朝上，顺时针为正。 */
private fun DrawScope.drawLeaf(base: Offset, angle: Float, length: Float, width: Float, color: Color) {
    rotate(angle, pivot = base) {
        val tip = Offset(base.x, base.y - length)
        val leaf = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x - width, base.y - length * 0.5f, tip.x, tip.y)
            quadraticTo(base.x + width, base.y - length * 0.5f, base.x, base.y)
            close()
        }
        drawPath(leaf, color)
        drawLine(ShiguangColors.Daylight.copy(alpha = 0.35f), base, Offset(tip.x, tip.y + length * 0.15f), 0.75.dp.toPx())
    }
}

private fun leafColor(i: Int) = when (i % 3) {
    0 -> ShiguangColors.Leaf
    1 -> ShiguangColors.LeafDeep
    else -> ShiguangColors.LeafLight
}

private fun lerpQuad(a: Float, b: Float, c: Float, t: Float): Float {
    val u = 1 - t
    return u * u * a + 2 * u * t * b + t * t * c
}

private fun parallelogram(left: Float, top: Float, width: Float, height: Float, skew: Float) = Path().apply {
    moveTo(left, top)
    lineTo(left + width, top)
    lineTo(left + width + height * skew, top + height)
    lineTo(left + height * skew, top + height)
    close()
}
