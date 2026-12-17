package com.shiguang.app.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.ShiguangTheme
import com.shiguang.app.ui.theme.Spacing

/**
 * 纸面式输入：没有边框和底色，只有一条细线；聚焦时细线加深。
 * [minLines] > 1 时即为多行文本区（随笔、手记）。
 */
@Composable
fun PaperTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = if (minLines > 1) Int.MAX_VALUE else 1,
    serif: Boolean = false,
    imeAction: ImeAction = if (minLines > 1) ImeAction.Default else ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val textStyle: TextStyle = MaterialTheme.typography.bodyLarge.let {
        if (serif) it.copy(fontFamily = SerifFamily) else it
    }.copy(color = ShiguangColors.Umber)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = textStyle,
        minLines = minLines,
        maxLines = maxLines,
        singleLine = maxLines == 1,
        cursorBrush = SolidColor(ShiguangColors.Walnut),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = onImeAction?.let { action -> { action() } }),
        decorationBox = { inner ->
            Column {
                Box(Modifier.padding(vertical = Spacing.sm)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = textStyle, color = ShiguangColors.TextMuted.copy(alpha = 0.7f))
                    }
                    inner()
                }
                Hairline(color = if (focused) ShiguangColors.LineStrong else ShiguangColors.Line)
            }
        },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF4EFE6)
@Composable
private fun PaperTextFieldPreview() {
    ShiguangTheme {
        Column(Modifier.padding(Spacing.lg)) {
            var title by remember { mutableStateOf("") }
            PaperTextField(title, { title = it }, placeholder = "此刻想到什么")
            var body by remember { mutableStateOf("") }
            PaperTextField(body, { body = it }, placeholder = "慢慢写", minLines = 4, serif = true)
        }
    }
}
