package com.shiguang.app.ui.components

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shiguang.app.R
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/** 保存状态独占一行，避免长提示挤压操作按钮。 */
@Composable
fun FormActions(
    feedback: FeedbackState,
    editing: Boolean,
    saveLabel: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    FeedbackLine(feedback)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (editing) QuietButton(stringResource(R.string.action_cancel), onClick = onCancel)
        AccentButton(saveLabel, onClick = onSave, enabled = canSave, modifier = Modifier.weight(1f))
    }
}

/** 列表为空时的一句安静的说明。 */
@Composable
fun EmptyText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
        color = ShiguangColors.TextMuted,
        modifier = modifier.padding(top = Spacing.md),
    )
}
