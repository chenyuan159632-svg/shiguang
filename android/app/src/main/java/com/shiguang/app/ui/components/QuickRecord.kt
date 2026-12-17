package com.shiguang.app.ui.components

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.ShiguangColors

/** 五个记录模块的顺序、图标与对应的记录类型（首页总览、快速记录共用）。 */
val RecordModules = listOf(
    Triple(Destination.Plan, Glyph.Plan, RecordKind.Plan),
    Triple(Destination.Spark, Glyph.Spark, RecordKind.Spark),
    Triple(Destination.Quote, Glyph.Quote, RecordKind.Quote),
    Triple(Destination.Mood, Glyph.Mood, RecordKind.Mood),
    Triple(Destination.Essay, Glyph.Essay, RecordKind.Essay),
)

/** 快速记录：焦糖棕圆形按钮，点开后选择要记下什么，复用现有页面与返回栈。 */
@Composable
fun QuickRecordButton(onOpen: (Destination) -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        if (wide) AccentButton(words("＋ 记一笔", "+ Write", "＋ 記一筆"), { expanded = true }, Modifier.fillMaxWidth())
        else PlusButton(stringResource(R.string.home_quick_record), onClick = { expanded = true })
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(Radius.md),
            containerColor = ShiguangColors.Card,
            shadowElevation = 6.dp,
        ) {
            RecordModules.forEach { (destination, glyph, _) ->
                DropdownMenuItem(
                    text = {
                        Text(stringResource(destination.title!!), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Umber)
                    },
                    leadingIcon = { GlyphIcon(glyph, size = 18.dp, color = ShiguangColors.Caramel) },
                    onClick = {
                        expanded = false
                        onOpen(destination)
                    },
                )
            }
        }
    }
}

/** 焦糖棕圆形 ＋ 按钮，浮在页面右下角。 */
@Composable
fun PlusButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(56.dp)
            .shadow(8.dp, CircleShape, spotColor = ShiguangColors.CaramelDeep, ambientColor = ShiguangColors.CaramelDeep)
            .clip(CircleShape)
            .background(if (pressed) ShiguangColors.CaramelDeep else ShiguangColors.Caramel)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(Glyph.Plus, size = 20.dp, color = ShiguangColors.Paper)
    }
}
