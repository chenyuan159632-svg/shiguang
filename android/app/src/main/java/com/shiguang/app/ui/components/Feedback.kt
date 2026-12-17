package com.shiguang.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.shiguang.app.ui.theme.ShiguangColors
import kotlinx.coroutines.delay

/** 一条短暂的操作反馈；带 [undo] 时显示「撤销」。 */
data class Feedback(
    val message: String,
    val isError: Boolean = false,
    val undoLabel: String? = null,
    val undo: (() -> Unit)? = null,
) {
    val durationMillis: Long get() = if (undo != null) 5_000 else 2_500
}

@Stable
class FeedbackState {
    var current by mutableStateOf<Feedback?>(null)
        private set

    fun show(feedback: Feedback) {
        current = feedback
    }

    fun dismiss() {
        current = null
    }
}

/** 反馈停留片刻后自动消失；撤销的机会随之结束。 */
@Composable
fun rememberFeedbackState(): FeedbackState {
    val state = remember { FeedbackState() }
    val feedback = state.current
    LaunchedEffect(feedback) {
        if (feedback != null) {
            delay(feedback.durationMillis)
            state.dismiss()
        }
    }
    return state
}

@Composable
fun FeedbackLine(state: FeedbackState, modifier: Modifier = Modifier) {
    val feedback = state.current
    Box(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        AnimatedVisibility(visible = feedback != null, enter = fadeIn(), exit = fadeOut()) {
            if (feedback != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        feedback.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (feedback.isError) ShiguangColors.Rust else ShiguangColors.TextMuted,
                    )
                    if (feedback.undo != null && feedback.undoLabel != null) {
                        QuietButton(feedback.undoLabel, onClick = {
                            state.dismiss()
                            feedback.undo.invoke()
                        })
                    }
                }
            }
        }
    }
}
