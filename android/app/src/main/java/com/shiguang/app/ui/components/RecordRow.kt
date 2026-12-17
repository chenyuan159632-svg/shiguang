package com.shiguang.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/**
 * 时间线中的一条记录：左侧时刻与类型，右侧一行摘要（最多三行）。
 * 已完成的计划以删除线显示。[onClick] 为空时只读。
 */
@Composable
fun RecordRow(record: Record, time: String, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val done = record is PlanRecord && record.done
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.width(56.dp)) {
            Text(time, style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
            Text(stringResource(record.kind.label()), style = MaterialTheme.typography.labelSmall, color = ShiguangColors.Caramel)
        }
        Text(
            summaryOf(record),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = SerifFamily,
                textDecoration = if (done) TextDecoration.LineThrough else null,
            ),
            color = if (done) ShiguangColors.TextMuted else ShiguangColors.Umber,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
