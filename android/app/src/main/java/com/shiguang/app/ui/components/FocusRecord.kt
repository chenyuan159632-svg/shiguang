package com.shiguang.app.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * 从搜索结果进入页面时定位到那条记录：等列表读出来，展开它（显示全文与操作），
 * 滚到它所在的位置，再通过 [onFocused] 告诉外层已经处理，之后不再重复定位。
 * [indexOf] 返回记录在懒加载列表里的位置：null 表示列表还没准备好（稍后再试），-1 表示不在这一页。
 * [key] 是会影响位置的状态（列表内容、当前分栏等），变化时重新计算。
 */
@Composable
fun FocusRecordEffect(
    focusId: String?,
    listState: LazyListState,
    key: Any?,
    indexOf: (String) -> Int?,
    onExpand: (String) -> Unit,
    onFocused: () -> Unit,
) {
    LaunchedEffect(focusId, key) {
        val id = focusId ?: return@LaunchedEffect
        val index = indexOf(id) ?: return@LaunchedEffect
        if (index >= 0) {
            onExpand(id)
            listState.animateScrollToItem(index)
        }
        onFocused()
    }
}
