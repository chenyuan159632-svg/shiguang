package com.shiguang.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.ShiguangColors

/** 新设计的卡片：比纸面略亮的底色、圆角与很轻的暖色阴影。 */
@Composable
fun SoftCard(modifier: Modifier = Modifier, tint: androidx.compose.ui.graphics.Color = ShiguangColors.Card, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        modifier = modifier
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = ShiguangColors.Umber.copy(alpha = 0.20f),
                spotColor = ShiguangColors.Umber.copy(alpha = 0.14f),
            )
            .clip(shape)
            .background(tint).border(1.dp, ShiguangColors.Sand, shape),
        content = content,
    )
}
