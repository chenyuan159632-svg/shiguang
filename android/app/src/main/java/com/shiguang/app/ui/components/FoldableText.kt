package com.shiguang.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.shiguang.app.R
import com.shiguang.app.ui.theme.ShiguangColors

/**
 * 长文字折叠：收起时最多 [collapsedLines] 行、末尾省略号，下方一个小小的「展开」；
 * [expanded] 时显示全文和「收起」。由所在卡片的点按切换，本身不处理点击。
 * 读屏始终读到全文。
 */
@Composable
fun FoldableText(
    text: String,
    expanded: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    collapsedLines: Int = 4,
) {
    // 收起时是否被截断；文字变了要重新判断
    var overflows by remember(text, collapsedLines) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            text,
            style = style,
            color = color,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        if (overflows) {
            Text(
                stringResource(if (expanded) R.string.fold_collapse else R.string.fold_expand),
                style = MaterialTheme.typography.labelMedium,
                color = ShiguangColors.Caramel,
            )
        }
    }
}
