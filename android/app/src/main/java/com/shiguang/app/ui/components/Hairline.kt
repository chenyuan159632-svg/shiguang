package com.shiguang.app.ui.components

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Stroke

/** 细分隔线：拾光里层级的主要表达方式，优先于阴影和色块。 */
@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = ShiguangColors.Line) {
    HorizontalDivider(modifier = modifier, thickness = Stroke.hairline, color = color)
}
