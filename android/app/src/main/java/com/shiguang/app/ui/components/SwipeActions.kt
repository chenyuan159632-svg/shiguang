package com.shiguang.app.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 划开后露出的一个操作。[destructive] 的（删除）用低饱和的锈红色。 */
class SwipeAction(val label: String, val destructive: Boolean = false, val onClick: () -> Unit)

/** 每个操作按钮的宽度。 */
private val ActionWidth = 76.dp

/**
 * 卡片往左或往右一划，划开的那一侧露出操作（编辑 / 删除），不用先展开长文字再滑到底部去找。
 * 划过一半就停在打开的位置，否则弹回；点了操作或再划回去就合上。点卡片本身的行为（展开 / 收起）不变。
 * 读屏时这些操作也作为卡片的自定义操作提供，不必做手势。
 */
@Composable
fun SwipeActions(actions: List<SwipeAction>, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val width = with(LocalDensity.current) { (ActionWidth * actions.size + Spacing.sm).toPx() }
    val offset = remember { Animatable(0f) }

    fun settle(velocity: Float = 0f) {
        val target = when {
            offset.value > width / 2 || velocity > 1200f && offset.value > 0f -> width
            offset.value < -width / 2 || velocity < -1200f && offset.value < 0f -> -width
            else -> 0f
        }
        scope.launch { offset.animateTo(target) }
    }

    fun close() {
        scope.launch { offset.animateTo(0f) }
    }

    Box(modifier.fillMaxWidth()) {
        // 底下的操作：只在卡片划开时露出来
        if (offset.value != 0f) {
            Row(
                Modifier
                    .matchParentSize()
                    .padding(horizontal = Spacing.xs),
                horizontalArrangement = if (offset.value > 0f) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEach { action ->
                    ActionButton(action, onClick = { close(); action.onClick() })
                }
            }
        }
        Box(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(-width, width)) }
                    },
                    onDragStopped = { velocity -> settle(velocity) },
                )
                .semantics {
                    customActions = actions.map { action -> CustomAccessibilityAction(action.label) { action.onClick(); true } }
                },
        ) {
            content()
            // 打开时点卡片先合上，而不是同时触发展开
            if (abs(offset.value) > 1f) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable(indication = null, interactionSource = null, onClick = ::close),
                )
            }
        }
    }
}

@Composable
private fun ActionButton(action: SwipeAction, onClick: () -> Unit) {
    Box(
        Modifier
            .width(ActionWidth)
            .fillMaxHeight()
            .padding(vertical = Spacing.sm, horizontal = Spacing.xs)
            .clip(RoundedCornerShape(Radius.md))
            .background(if (action.destructive) ShiguangColors.Rust else ShiguangColors.Caramel)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(action.label, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}
