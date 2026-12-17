package com.shiguang.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/**
 * 新设计的书写区：暖色圆角底，没有下划线（已改造的页面使用，其余仍用 [PaperTextField]）。
 * 给了 [onImeAction] 时键盘右下角是「完成」，按下即调用它（如灵光一现直接保存）。
 * [keyboardType] 让邮箱这类输入直接出对应的键盘；[masked] 用于密码，只显示圆点。
 */
@Composable
fun SoftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = if (minLines > 1) Int.MAX_VALUE else 1,
    serif: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    masked: Boolean = false,
    onImeAction: (() -> Unit)? = null,
) {
    val style = MaterialTheme.typography.bodyLarge.let {
        if (serif) it.copy(fontFamily = SerifFamily) else it
    }.copy(color = ShiguangColors.Umber)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style,
        minLines = minLines,
        maxLines = maxLines,
        singleLine = maxLines == 1,
        cursorBrush = SolidColor(ShiguangColors.Caramel),
        visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            capitalization = if (masked) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            keyboardType = keyboardType,
            imeAction = if (onImeAction != null) ImeAction.Done else ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(onDone = onImeAction?.let { action -> { action() } }),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(ShiguangColors.Card)
            .border(androidx.compose.ui.unit.Dp(1f), ShiguangColors.SandDeep, RoundedCornerShape(Radius.md))
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = ShiguangColors.TextMuted)
                inner()
            }
        },
    )
}
