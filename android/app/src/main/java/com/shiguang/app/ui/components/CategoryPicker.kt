package com.shiguang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/** 表单里的分类选择：一排圆角小标签，选中的用焦糖色细框；再点一次取消（金句、灵光共用）。 */
@Composable
fun CategoryPicker(categories: List<String>, selected: String?, onSelect: (String) -> Unit) {
    EqualRows(Modifier.selectableGroup()) {
        categories.forEach { name ->
            val isSelected = name == selected
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 56.dp, minHeight = 36.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) ShiguangColors.Wall else ShiguangColors.Card)
                    .border(1.dp, if (isSelected) ShiguangColors.Caramel else ShiguangColors.Line, CircleShape)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(name) })
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    presetLabel(name), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isSelected) ShiguangColors.Caramel else ShiguangColors.Umber,
                )
            }
        }
    }
}
