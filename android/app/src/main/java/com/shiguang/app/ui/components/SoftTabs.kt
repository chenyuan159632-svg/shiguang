package com.shiguang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import com.shiguang.app.ui.theme.ShiguangColors

/** 先按最宽选项决定行数，再把余项均摊到各行。每行独立等分，像素余数分配到各列。 */
@Composable
internal fun EqualRows(
    modifier: Modifier = Modifier,
    gap: Dp = 4.dp,
    minCell: Dp = 48.dp,
    maxColumns: Int = Int.MAX_VALUE,
    measureLabels: Boolean = true,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.fillMaxWidth()) { children, constraints ->
        if (children.isEmpty()) return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        val space = gap.roundToPx()
        val preferred = if (measureLabels) children.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }.coerceAtLeast(minCell.roundToPx()) else minCell.roundToPx()
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else
            maxOf(constraints.minWidth, (preferred + space) * children.size - space)
        val capacity = ((width + space) / (preferred + space)).coerceIn(1, maxColumns)
        val rows = (children.size + capacity - 1) / capacity
        val placements = mutableListOf<Triple<androidx.compose.ui.layout.Placeable, Int, Int>>()
        var offset = 0
        var top = 0
        repeat(rows) { row ->
            val count = children.size / rows + if (row < children.size % rows) 1 else 0
            val usable = width - space * (count - 1)
            val cells = List(count) { column ->
                val cellWidth = usable / count + if (column < usable % count) 1 else 0
                children[offset + column].measure(Constraints.fixedWidth(cellWidth))
            }
            val height = cells.maxOf { it.height }
            var left = 0
            cells.forEach { cell ->
                placements.add(Triple(cell, left, top + (height - cell.height) / 2))
                left += cell.width + space
            }
            offset += count
            top += height + space
        }
        layout(width, constraints.constrainHeight(top - space)) {
            placements.forEach { (cell, x, y) -> cell.placeRelative(x, y) }
        }
    }
}

@Composable
fun SoftTabs(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    EqualRows(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(ShiguangColors.Sand.copy(alpha = .65f)).padding(3.dp).selectableGroup(),
        gap = 2.dp,
    ) {
        tabs.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(17.dp))
                    .background(if (active) ShiguangColors.Card else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = 4.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (active) ShiguangColors.Caramel else ShiguangColors.TextMuted,
                    textAlign = TextAlign.Center)
            }
        }
        trailing?.invoke()
    }
}
