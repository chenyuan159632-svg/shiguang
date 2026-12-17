package com.shiguang.app.ui.essay

import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.SwipeAction
import com.shiguang.app.ui.components.SwipeActions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.shiguang.app.R
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.EmptyText
import com.shiguang.app.ui.components.Feedback
import com.shiguang.app.ui.components.FeedbackLine
import com.shiguang.app.ui.components.FeedbackTexts
import com.shiguang.app.ui.components.FocusRecordEffect
import com.shiguang.app.ui.components.FoldableText
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.recordTimeLabel
import com.shiguang.app.ui.components.rememberFeedbackState
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.launch

private const val NEW_ESSAY = "new"

/** 思想随笔：列表（最新在前）；「写一篇」或「编辑」进入全屏编辑器。 */
@Composable
fun EssayScreen(
    records: RecordRepository,
    clock: AppClock,
    attachments: AttachmentStore,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
    onFocused: () -> Unit = {},
    newEssayTitle: String? = null,
    onNewEssayTitleUsed: () -> Unit = {},
) {
    val all by remember(records) { records.observeKind(RecordKind.Essay) }.collectAsState(initial = null)
    val essays = all?.filterIsInstance<EssayRecord>()
    // 正在编辑的随笔：null 为列表，NEW_ESSAY 为新随笔，其余为记录 id
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    // 从探索的写作主题进入：直接打开新随笔，标题预先填好（不动它就不会保存）
    var draftTitle by rememberSaveable { mutableStateOf<String?>(null) }
    // 刚在编辑器里删掉的一篇：回到列表后提示「已删除」并可撤销
    var justDeleted by remember { mutableStateOf<EssayRecord?>(null) }
    LaunchedEffect(newEssayTitle) {
        if (newEssayTitle != null) {
            draftTitle = newEssayTitle
            editing = NEW_ESSAY
            onNewEssayTitleUsed()
        }
    }

    val target = editing
    if (target != null) {
        if (target == NEW_ESSAY) {
            EssayEditor(
                initial = null,
                records = records,
                clock = clock,
                attachments = attachments,
                onClose = { editing = null; draftTitle = null },
                modifier = modifier,
                initialTitle = draftTitle,
                onDeleted = { justDeleted = it; editing = null; draftTitle = null },
            )
            return
        }
        if (essays == null) return // 进程恢复后等列表读出再打开编辑器
        val initial = essays.firstOrNull { it.meta.id == target }
        if (initial != null) {
            // 以 id 作 key：编辑器内部状态只在第一次打开时取初值，自动保存刷新列表不会打断输入
            key(target) {
                EssayEditor(
                    initial = initial,
                    records = records,
                    clock = clock,
                    attachments = attachments,
                    onClose = { editing = null },
                    modifier = modifier,
                    onDeleted = { justDeleted = it; editing = null },
                )
            }
            return
        }
        LaunchedEffect(target) { editing = null } // 记录已不存在，回到列表
    }

    EssayList(
        essays = essays,
        records = records,
        clock = clock,
        attachments = attachments,
        onBack = onBack,
        onNew = { editing = NEW_ESSAY },
        onEdit = { editing = it.meta.id },
        modifier = modifier,
        focusId = focusId,
        onFocused = onFocused,
        justDeleted = justDeleted,
        onDeletedShown = { justDeleted = null },
    )
}

@Composable
private fun EssayList(
    essays: List<EssayRecord>?,
    records: RecordRepository,
    clock: AppClock,
    attachments: AttachmentStore,
    onBack: () -> Unit,
    onNew: () -> Unit,
    onEdit: (EssayRecord) -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
    onFocused: () -> Unit = {},
    justDeleted: EssayRecord? = null,
    onDeletedShown: () -> Unit = {},
) {
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    FocusRecordEffect(
        focusId = focusId,
        listState = listState,
        key = essays,
        indexOf = { id -> essays?.indexOfFirst { it.meta.id == id }?.let { if (it < 0) -1 else 3 + it } },
        onExpand = { expandedId = it },
        onFocused = onFocused,
    )
    val feedback = rememberFeedbackState()
    val scope = rememberCoroutineScope()
    val today = rememberToday(clock)
    val texts = FeedbackTexts.current(saved = R.string.changes_saved)
    val untitled = stringResource(R.string.essay_untitled)
    val editLabel = stringResource(R.string.action_edit)
    val deleteLabel = stringResource(R.string.action_delete)
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    viewing?.let { PhotoViewer(attachments.file(it), onDismiss = { viewing = null }) }
    val player = rememberVoicePlayer()

    LaunchedEffect(justDeleted) {
        val essay = justDeleted ?: return@LaunchedEffect
        feedback.show(Feedback(texts.deleted, undoLabel = texts.undo, undo = { scope.launch { records.save(essay) } }))
        onDeletedShown()
    }

    fun delete(essay: EssayRecord) {
        scope.launch {
            runCatching { records.delete(essay.meta.id) }
                .onSuccess {
                    expandedId = null
                    feedback.show(Feedback(texts.deleted, undoLabel = texts.undo, undo = { scope.launch { records.save(essay) } }))
                }
                .onFailure { feedback.show(Feedback(texts.deleteFailed, isError = true)) }
        }
    }

    Column(modifier.fillMaxSize().background(ShiguangColors.Paper).safeDrawingPadding().padding(horizontal = Spacing.md)) {
    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "header") {
            ArtHeader(
                art = PageArt.Pen,
                title = stringResource(R.string.dest_essay),
                description = words("我的随笔   ·   共 ${essays.orEmpty().size} 篇", "My journal · ${essays.orEmpty().size}", "我的隨筆   ·   共 ${essays.orEmpty().size} 篇"),
                onBack = onBack,
                modifier = Modifier.padding(horizontal = Spacing.sm),
            )
        }
        item(key = "new") { FeedbackLine(feedback) }
        item(key = "list-title") {
            Text(
                stringResource(R.string.essay_list),
                style = MaterialTheme.typography.titleMedium,
                color = ShiguangColors.Charcoal,
                modifier = Modifier.padding(start = Spacing.sm, top = Spacing.md),
            )
        }
        when {
            essays == null -> Unit
            essays.isEmpty() -> item(key = "empty") {
                EmptyText(stringResource(R.string.essay_empty), Modifier.padding(start = Spacing.sm))
            }
            else -> items(essays, key = { it.meta.id }) { essay ->
                SwipeActions(
                    listOf(
                        SwipeAction(editLabel) { expandedId = null; onEdit(essay) },
                        SwipeAction(deleteLabel, destructive = true) { delete(essay) },
                    ),
                ) {
                EssayCard(
                    essay = essay, featured = essay == essays.first(),
                    attachments = attachments,
                    player = player,
                    onOpenPhoto = { viewing = it },
                    untitled = untitled,
                    time = recordTimeLabel(essay.meta.day, essay.meta.createdAt, today, clock.zone()),
                    expanded = expandedId == essay.meta.id,
                    onToggle = { expandedId = if (expandedId == essay.meta.id) null else essay.meta.id },
                    onEdit = { expandedId = null; onEdit(essay) },
                    onDelete = { delete(essay) },
                )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(Spacing.lg)) }
    }
    AccentButton(stringResource(R.string.essay_new), onNew, Modifier.fillMaxWidth().padding(vertical = 10.dp))
    }
}

/** 一篇随笔：衬线标题、正文（超过三行折叠）、照片、录音与时间；点按展开全文与编辑 / 删除。 */
@Composable
private fun EssayCard(
    featured: Boolean,
    essay: EssayRecord,
    attachments: AttachmentStore,
    player: VoicePlayer,
    onOpenPhoto: (String) -> Unit,
    untitled: String,
    time: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SoftCard {
        if (featured && essay.attachments.none(Attachments::isImage)) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.review_banner), null,
                Modifier.fillMaxWidth().height(136.dp).clickable(onClick = onToggle), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.show_actions), role = Role.Button, onClick = onToggle)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (featured && essay.attachments.any(Attachments::isImage)) PhotoStrip(essay.attachments.filter(Attachments::isImage), attachments, onOpen = onOpenPhoto)
            Text(
                essay.title ?: untitled,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = SerifFamily),
                color = if (essay.title != null) ShiguangColors.Charcoal else ShiguangColors.TextMuted,
            )
            if (essay.body.isNotBlank()) {
                FoldableText(
                    essay.body,
                    expanded = expanded,
                    collapsedLines = 3,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                    color = ShiguangColors.Umber,
                )
            }
            val photos = essay.attachments.filter(Attachments::isImage)
            val voices = essay.attachments.filterNot(Attachments::isImage)
            if (!featured && photos.isNotEmpty()) PhotoStrip(photos, attachments, onOpen = onOpenPhoto)
            if (voices.isNotEmpty()) VoiceList(voices, attachments, player)
            Text(time, style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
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
