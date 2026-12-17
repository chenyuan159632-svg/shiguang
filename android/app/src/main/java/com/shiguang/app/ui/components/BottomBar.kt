package com.shiguang.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/** 底部四栏：首页、记录、回顾、探索。选中的一栏焦糖棕，其余淡色；固定在屏幕下方，让出系统导航条。 */
@Composable
fun BottomBar(current: Destination, onSelect: (Destination) -> Unit, modifier: Modifier = Modifier) {
    val tabs = listOf(
        Triple(Destination.Home, Glyph.Home, R.string.tab_home),
        Triple(Destination.Records, Glyph.Records, R.string.tab_records),
        Triple(Destination.Review, Glyph.Review, R.string.tab_review),
        Triple(Destination.Explore, Glyph.Explore, R.string.tab_explore),
    )
    Column(
        modifier
            .fillMaxWidth()
            .background(ShiguangColors.Card)
            .navigationBarsPadding(),
    ) {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEach { (destination, glyph, label) ->
                val selected = destination == current
                val color = if (selected) ShiguangColors.Caramel else ShiguangColors.TextMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 60.dp)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(destination) })
                        .padding(vertical = Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    GlyphIcon(glyph, size = 22.dp, color = color)
                    Text(stringResource(label), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = color)
                }
            }
        }
    }
}
