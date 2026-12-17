package com.shiguang.app.ui.mood

import com.shiguang.app.ui.components.presetLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import com.shiguang.app.ui.components.EqualRows
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.ui.components.MoodArt
import com.shiguang.app.ui.components.PaperTextField
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

private const val Columns = 4

/**
 * 心情选择：每行 4 个小狗格子，选中时焦糖色细框加暖色底。
 * 下方「＋ 自定义」展开一行输入，确认后作为新心情选中（是否保留由调用方决定）。
 */
@Composable
fun MoodPicker(
    labels: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    maxCustomLength: Int,
    modifier: Modifier = Modifier,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf("") }
    // 选中的是一个还没出现在列表里的新心情时，也把它显示出来
    val shown = if (selected != null && selected !in labels) labels + selected else labels

    Column(modifier) {
        EqualRows(Modifier.selectableGroup(), gap = Spacing.sm, minCell = 60.dp, maxColumns = Columns, measureLabels = false) {
            shown.forEach { label ->
                MoodTile(label, selected = label == selected, onClick = { onSelect(label) }, modifier = Modifier)
            }
        }
        QuietButton(
            stringResource(R.string.mood_custom),
            onClick = { adding = !adding },
            modifier = Modifier.padding(top = Spacing.xs),
        )
        if (adding) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            fun confirm() {
                val label = custom.trim().take(maxCustomLength)
                if (label.isNotEmpty()) {
                    onSelect(label)
                    custom = ""
                    adding = false
                }
            }
            Row(Modifier.padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PaperTextField(
                    value = custom,
                    onValueChange = { custom = it.take(maxCustomLength) },
                    placeholder = stringResource(R.string.mood_custom_placeholder),
                    onImeAction = ::confirm,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                )
                QuietButton(stringResource(R.string.mood_custom_confirm), onClick = ::confirm, enabled = custom.isNotBlank())
            }
        }
    }
}

@Composable
private fun MoodTile(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) ShiguangColors.Wall else ShiguangColors.Card)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) ShiguangColors.Caramel else ShiguangColors.Line,
                shape = shape,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.xs, vertical = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MoodArt(label, Modifier.fillMaxWidth().height(48.dp))
        Spacer(Modifier.height(Spacing.xs))
        Text(
            presetLabel(label),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) ShiguangColors.Caramel else ShiguangColors.Umber,
            textAlign = TextAlign.Center,
        )
    }
}
