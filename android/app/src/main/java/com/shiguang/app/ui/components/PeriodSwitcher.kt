package com.shiguang.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.theme.ShiguangColors

/** ‹ 标签 ›：不能翻到未来时，右箭头变淡且不可点。时光回顾与我的计划共用。 */
@Composable
fun Switcher(
    label: String,
    prevLabel: String,
    nextLabel: String,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    onLabel: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ArrowButton(ChevronDirection.Left, prevLabel, enabled = true, onClick = onPrev)
        Text(
            label,
            style = style,
            color = ShiguangColors.Charcoal,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .then(if (onLabel == null) Modifier else Modifier.clickable(onClick = onLabel))
                .semantics { heading() },
        )
        ArrowButton(ChevronDirection.Right, nextLabel, enabled = canGoNext, onClick = onNext)
    }
}

@Composable
private fun ArrowButton(direction: ChevronDirection, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .alpha(if (enabled) 1f else 0.25f),
        contentAlignment = Alignment.Center,
    ) {
        Chevron(direction, size = 16.dp)
    }
}
