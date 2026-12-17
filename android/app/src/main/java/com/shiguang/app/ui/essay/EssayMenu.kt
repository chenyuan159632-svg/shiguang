package com.shiguang.app.ui.essay

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.ZoneId

/** 编辑器右上角 ⋯：字数与时间、改日期、分享这篇、删除这篇。 */
@Composable
internal fun EssayMenu(
    canShare: Boolean,
    onInfo: () -> Unit,
    onChangeDate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.essay_more)
    Box {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { expanded = true }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.More, size = 20.dp, color = ShiguangColors.Walnut)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(Radius.md),
            containerColor = ShiguangColors.Card,
            shadowElevation = 6.dp,
        ) {
            listOf(
                Triple(R.string.essay_info, true, onInfo),
                Triple(R.string.essay_change_date, true, onChangeDate),
                Triple(R.string.essay_share, canShare, onShare),
                Triple(R.string.essay_delete, true, onDelete),
            ).forEach { (text, enabled, onClick) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = when {
                                !enabled -> ShiguangColors.TextMuted
                                text == R.string.essay_delete -> ShiguangColors.Rust
                                else -> ShiguangColors.Umber
                            },
                        )
                    },
                    enabled = enabled,
                    onClick = { expanded = false; onClick() },
                )
            }
        }
    }
}

/** 正文字数：不算空格与换行；中英文都按一个字符一个字。 */
internal fun charCount(text: String): Int = text.codePoints().filter { !Character.isWhitespace(it) }.count().toInt()

/** 字数与时间：正文字数、照片与录音个数、算在哪一天、创建与最后修改时间（没保存过的新随笔没有时间）。 */
@Composable
internal fun EssayInfoDialog(
    chars: Int,
    photos: Int,
    voices: Int,
    day: String,
    created: String?,
    updated: String?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ShiguangColors.Card,
        title = { Text(stringResource(R.string.essay_info), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                listOfNotNull(
                    stringResource(R.string.essay_info_chars, chars),
                    stringResource(R.string.essay_info_files, photos, voices),
                    stringResource(R.string.essay_info_day, day),
                    created?.let { stringResource(R.string.essay_info_created, it) },
                    updated?.let { stringResource(R.string.essay_info_updated, it) },
                ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber) }
            }
        },
        confirmButton = { QuietButton(stringResource(R.string.essay_photo_close), onClick = onDismiss) },
    )
}

/** 删除前确认一次；删除后回到列表，几秒内可以撤销。 */
@Composable
internal fun DeleteEssayDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ShiguangColors.Card,
        title = { Text(stringResource(R.string.essay_delete_title), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal) },
        text = { Text(stringResource(R.string.essay_delete_body), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber) },
        confirmButton = { QuietButton(stringResource(R.string.action_delete), onClick = onConfirm) },
        dismissButton = { QuietButton(stringResource(R.string.action_cancel), onClick = onDismiss) },
    )
}

/** 系统日期选择器：不能选今天之后的日子。 */
internal fun pickDay(context: Context, current: LocalDate, zone: ZoneId, today: LocalDate, onPick: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth -> onPick(LocalDate.of(year, month + 1, dayOfMonth)) },
        current.year,
        current.monthValue - 1,
        current.dayOfMonth,
    ).apply {
        datePicker.maxDate = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    }.show()
}

/**
 * 用系统分享发出标题与正文的纯文字（不带照片与录音）。
 * 这是拾光里唯一让内容离开手机的入口，只在用户从菜单里点了之后才发生，去向由用户在系统面板里选。
 */
internal fun shareEssay(context: Context, title: String, body: String, chooserTitle: String) {
    val text = listOf(title.trim(), body.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    if (title.isNotBlank()) send.putExtra(Intent.EXTRA_SUBJECT, title.trim())
    context.startActivity(Intent.createChooser(send, chooserTitle))
}
