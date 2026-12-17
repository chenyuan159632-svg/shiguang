package com.shiguang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors

/** 细线圆圈勾选：未完成是空心圆，完成后填 [checkedColor]（默认深棕）并画一笔勾。触控区 48dp。 */
@Composable
fun CheckMark(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    checkedColor: Color = ShiguangColors.Umber,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val r = size.minDimension / 2f
            if (checked) {
                drawCircle(checkedColor, radius = r)
                val s = size.minDimension
                val stroke = 1.6.dp.toPx()
                drawLine(ShiguangColors.Paper, Offset(s * 0.28f, s * 0.52f), Offset(s * 0.44f, s * 0.67f), stroke, StrokeCap.Round)
                drawLine(ShiguangColors.Paper, Offset(s * 0.44f, s * 0.67f), Offset(s * 0.73f, s * 0.36f), stroke, StrokeCap.Round)
            } else {
                drawCircle(ShiguangColors.LineStrong, radius = r - 0.6.dp.toPx(), style = Stroke(1.2.dp.toPx()))
            }
        }
    }
}
