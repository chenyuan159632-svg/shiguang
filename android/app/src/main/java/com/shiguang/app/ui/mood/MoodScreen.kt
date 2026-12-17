package com.shiguang.app.ui.mood

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.SwipeAction
import com.shiguang.app.ui.components.SwipeActions
import com.shiguang.app.ui.components.presetLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.Moods
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.EmptyText
import com.shiguang.app.ui.components.Feedback
import com.shiguang.app.ui.components.FeedbackTexts
import com.shiguang.app.ui.components.FocusRecordEffect
import com.shiguang.app.ui.components.FoldableText
import com.shiguang.app.ui.components.MoodArt
import com.shiguang.app.ui.components.FormActions
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTextField
import com.shiguang.app.ui.components.recordTimeLabel
import com.shiguang.app.ui.components.rememberFeedbackState
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * 情绪手记：先选一个心情（预设 12 个 + 自己补充过的，各有一只小狗），文字可写可不写。
 * 点一条可编辑或删除。
 */
@Composable
fun MoodScreen(
    records: RecordRepository,
    clock: AppClock,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
    onFocused: () -> Unit = {},
) {
    val all by remember(records) { records.observeKind(RecordKind.Mood) }.collectAsState(initial = null)
    val moods = all?.filterIsInstance<MoodRecord>()
    var mood by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val feedback = rememberFeedbackState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    FocusRecordEffect(
        focusId = focusId,
        listState = listState,
        key = moods,
        indexOf = { id -> moods?.indexOfFirst { it.meta.id == id }?.let { if (it < 0) -1 else 3 + it } },
        onExpand = { expandedId = it },
        onFocused = onFocused,
    )
    val today = rememberToday(clock)
    val texts = FeedbackTexts.current(saved = R.string.mood_saved)
    val changesSaved = stringResource(R.string.changes_saved)

    fun clearForm() {
        mood = null; note = ""; editingId = null
    }

    fun save() {
        val label = mood ?: return
        val original = editingId?.let { id -> moods?.firstOrNull { it.meta.id == id } }
        val record = if (original != null) Moods.edit(original, label, note, clock) else Moods.create(label, note, clock)
        record ?: return
        scope.launch {
            runCatching { records.save(record) }
                .onSuccess {
                    clearForm()
                    feedback.show(Feedback(if (original != null) changesSaved else texts.saved))
                }
                .onFailure { feedback.show(Feedback(texts.saveFailed, isError = true)) }
        }
    }

    fun startEditing(record: MoodRecord) {
        mood = record.mood; note = record.note; editingId = record.meta.id
        expandedId = null
        scope.launch { listState.animateScrollToItem(0) }
    }

    fun delete(record: MoodRecord) {
        scope.launch {
            runCatching { records.delete(record.meta.id) }
                .onSuccess {
                    expandedId = null
                    if (editingId == record.meta.id) clearForm()
                    feedback.show(Feedback(texts.deleted, undoLabel = texts.undo, undo = { scope.launch { records.save(record) } }))
                }
                .onFailure { feedback.show(Feedback(texts.deleteFailed, isError = true)) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "header") {
            ArtHeader(
                art = PageArt.Heart,
                title = stringResource(R.string.dest_mood),
                description = stringResource(R.string.mood_header_desc),
                onBack = onBack,
                modifier = Modifier.padding(horizontal = Spacing.sm),
            )
        }
        item(key = "form") {
            Column(Modifier.padding(top = Spacing.xs)) {
                Column(Modifier.fillMaxWidth()) {
                    MoodPicker(
                        labels = Moods.labels(moods.orEmpty()),
                        selected = mood,
                        onSelect = { mood = if (mood == it) null else it },
                        maxCustomLength = Moods.MAX_LABEL_LENGTH,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(mood?.let { words("此刻 · ", "Now · ") + presetLabel(it) } ?: stringResource(R.string.dest_mood_desc), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(monthDayWeekdayText(today), style = MaterialTheme.typography.labelMedium, color = ShiguangColors.TextMuted)
                    }
                    SoftTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = stringResource(R.string.mood_note_placeholder),
                        minLines = 3,
                        serif = true,
                    )
                    FormActions(
                        feedback = feedback,
                        editing = editingId != null,
                        saveLabel = stringResource(if (editingId != null) R.string.save_changes else R.string.mood_save),
                        canSave = mood != null,
                        onSave = ::save,
                        onCancel = ::clearForm,
                    )
                }
            }
        }
        item(key = "history-title") {
            Text(
                stringResource(R.string.mood_history),
                style = MaterialTheme.typography.titleMedium,
                color = ShiguangColors.Charcoal,
                modifier = Modifier.padding(start = Spacing.sm, top = Spacing.md),
            )
        }
        when {
            moods == null -> Unit
            moods.isEmpty() -> item(key = "empty") {
                EmptyText(stringResource(R.string.mood_empty), Modifier.padding(start = Spacing.sm))
            }
            else -> items(moods, key = { it.meta.id }) { record ->
                SwipeActions(
                    listOf(
                        SwipeAction(stringResource(R.string.action_edit)) { startEditing(record) },
                        SwipeAction(stringResource(R.string.action_delete), destructive = true) { delete(record) },
                    ),
                ) {
                MoodHistoryCard(
                    record = record,
                    time = recordTimeLabel(record.meta.day, record.meta.createdAt, today, clock.zone()),
                    expanded = expandedId == record.meta.id,
                    onToggle = { expandedId = if (expandedId == record.meta.id) null else record.meta.id },
                    onEdit = { startEditing(record) },
                    onDelete = { delete(record) },
                )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(Spacing.lg)) }
    }
}

/** 一条心情：左边小狗，右边心情、文字与时间；点按展开长文字与编辑 / 删除。 */
@Composable
private fun MoodHistoryCard(
    record: MoodRecord,
    time: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SoftCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.show_actions), role = Role.Button, onClick = onToggle)
                .padding(Spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(Radius.md))
                    .background(ShiguangColors.Wall)
                    .padding(Spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                MoodArt(record.mood, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(presetLabel(record.mood), style = MaterialTheme.typography.labelLarge, color = ShiguangColors.Caramel)
                if (record.note.isNotBlank()) {
                    FoldableText(
                        record.note,
                        expanded = expanded,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SerifFamily),
                        color = ShiguangColors.Umber,
                    )
                }
                Text(time, style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
            }
        }
        AnimatedVisibility(visible = expanded) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(end = Spacing.sm, bottom = Spacing.xs),
                horizontalArrangement = Arrangement.End,
            ) {
                QuietButton(stringResource(R.string.action_edit), onClick = onEdit)
                QuietButton(stringResource(R.string.action_delete), onClick = onDelete)
            }
        }
    }
}
