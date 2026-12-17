package com.shiguang.app.ui.trash

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.shiguang.app.R
import com.shiguang.app.TRASH_KEEP_DAYS
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.TrashedRecord
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.localDay
import com.shiguang.app.domain.time.today
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.EmptyText
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.dayLabel
import com.shiguang.app.ui.components.label
import com.shiguang.app.ui.components.summaryOf
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.temporal.ChronoUnit

/**
 * 最近删除：删掉的记录在这里保留 30 天，之后打开拾光时自动清除。
 * 每条可以恢复（放回原来的日子与模块）或彻底删除；也可以一次清空。彻底删除前都要确认。
 */
@Composable
fun TrashScreen(records: RecordRepository, clock: AppClock, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val trash by remember(records) { records.observeTrash() }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    // 等待确认的彻底删除：某一条的 id，或 EMPTY_ALL 表示清空
    var confirming by rememberSaveable { mutableStateOf<String?>(null) }
    val today = clock.today()

    confirming?.let { target ->
        ConfirmDialog(
            title = stringResource(if (target == EMPTY_ALL) R.string.trash_empty_title else R.string.trash_forever_title),
            onConfirm = {
                confirming = null
                scope.launch { if (target == EMPTY_ALL) records.emptyTrash() else records.deleteForever(target) }
            },
            onDismiss = { confirming = null },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "header") {
            ArtHeader(
                art = PageArt.Box,
                title = stringResource(R.string.dest_trash),
                description = "",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = Spacing.sm),
            )
        }
        item(key = "retention") {
            IllustratedNote(words("保留 ${TRASH_KEEP_DAYS.toInt()} 天", "Keep for ${TRASH_KEEP_DAYS.toInt()} days"),
                stringResource(R.string.trash_header_desc, TRASH_KEEP_DAYS.toInt()), R.drawable.empty_dog, warm = true)
        }
        val list = trash
        when {
            list == null -> Unit
            list.isEmpty() -> item(key = "empty") {
                EmptyText(stringResource(R.string.trash_nothing), Modifier.padding(start = Spacing.sm, top = Spacing.md))
            }
            else -> {
                item(key = "empty-all") {
                    Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.End) {
                        QuietButton(stringResource(R.string.trash_empty_all), onClick = { confirming = EMPTY_ALL })
                    }
                }
                items(list, key = { it.record.meta.id }) { entry ->
                    TrashCard(
                        entry = entry,
                        deletedOn = dayLabel(entry.deletedAt.localDay(clock.zone()), today),
                        daysLeft = (TRASH_KEEP_DAYS - ChronoUnit.DAYS.between(entry.deletedAt, clock.now())).coerceAtLeast(1).toInt(),
                        onRestore = { scope.launch { records.restore(entry.record.meta.id) } },
                        onDeleteForever = { confirming = entry.record.meta.id },
                    )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(Spacing.lg)) }
    }
}

private const val EMPTY_ALL = "*"

@Composable
private fun TrashCard(entry: TrashedRecord, deletedOn: String, daysLeft: Int, onRestore: () -> Unit, onDeleteForever: () -> Unit) {
    SoftCard {
        Column(Modifier.fillMaxWidth().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(entry.record.kind.label()), style = MaterialTheme.typography.labelMedium, color = ShiguangColors.Caramel)
            Text(
                summaryOf(entry.record),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                color = ShiguangColors.Umber,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                    stringResource(R.string.trash_deleted_on, deletedOn, daysLeft),
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiguangColors.TextMuted,
                    modifier = Modifier.fillMaxWidth(),
            )
            ActionGroup {
                QuietButton(stringResource(R.string.trash_restore), onClick = onRestore)
                QuietButton(stringResource(R.string.trash_delete_forever), onClick = onDeleteForever)
            }
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ShiguangColors.Card,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal) },
        text = { Text(stringResource(R.string.trash_forever_body), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber) },
        confirmButton = { QuietButton(stringResource(R.string.trash_delete_forever), onClick = onConfirm) },
        dismissButton = { QuietButton(stringResource(R.string.action_cancel), onClick = onDismiss) },
    )
}
