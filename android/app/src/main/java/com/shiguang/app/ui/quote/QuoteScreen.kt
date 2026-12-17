package com.shiguang.app.ui.quote

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.SwipeAction
import com.shiguang.app.ui.components.SwipeActions
import com.shiguang.app.ui.components.presetLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Quotes
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.CategoryPicker
import com.shiguang.app.ui.components.EmptyText
import com.shiguang.app.ui.components.Feedback
import com.shiguang.app.ui.components.FeedbackTexts
import com.shiguang.app.ui.components.FocusRecordEffect
import com.shiguang.app.ui.components.FoldableText
import com.shiguang.app.ui.components.FormActions
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.components.HeartIcon
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTabs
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
 * 金句收录：分栏「我的」是全部句子（顶上有今日一句），其后每个分类一栏，
 * 分类 = 生活 / 成长 / 治愈 + 用户自己添加的。各栏都能直接写下一句，默认归入当前分类。
 * 原文必填，填了原文后才出现「出处」「感悟」「分类」；点一条可编辑或删除。
 */
@Composable
fun QuoteScreen(
    records: RecordRepository,
    clock: AppClock,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
    onFocused: () -> Unit = {},
) {
    val quotes by remember(records) { records.observeKind(RecordKind.Quote) }.collectAsState(initial = null)
    val list = remember(quotes) { quotes?.filterIsInstance<QuoteRecord>()?.sortedByDescending { it.meta.createdAt } }
    var query by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var reflection by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val feedback = rememberFeedbackState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val today = rememberToday(clock)
    val texts = FeedbackTexts.current(saved = R.string.quote_saved)
    val changesSaved = stringResource(R.string.changes_saved)

    val terms = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val searching = terms.isNotEmpty()
    val shown = remember(list, query) {
        if (!searching) list else list?.filter { q ->
            val haystack = listOfNotNull(q.text, q.source, q.reflection).joinToString(" ").lowercase()
            terms.all { term -> haystack.contains(term) || term.isSubsequenceOf(haystack) }
        }
    }
    val collectedTexts = list?.mapTo(HashSet()) { it.text }.orEmpty()
    val builtIn = stringArrayResource(R.array.quote_daily_presets).asList()
    val daily = Quotes.daily(today, builtIn, list.orEmpty())
    val formIndex = 3
    FocusRecordEffect(
        focusId = focusId,
        listState = listState,
        key = shown,
        indexOf = { id -> shown?.indexOfFirst { it.meta.id == id }?.let { if (it < 0) -1 else 5 + it } },
        onExpand = { expandedId = it },
        onFocused = onFocused,
    )

    fun clearForm() {
        text = ""; source = ""; reflection = ""; editingId = null; category = null
    }

    fun save() {
        val original = editingId?.let { id -> list?.firstOrNull { it.meta.id == id } }
        val record = if (original != null) {
            Quotes.edit(original, text, source, reflection, clock, category)
        } else {
            Quotes.create(text, source, reflection, clock, category)
        } ?: return
        scope.launch {
            runCatching { records.save(record) }
                .onSuccess {
                    clearForm()
                    feedback.show(Feedback(if (original != null) changesSaved else texts.saved))
                }
                .onFailure { feedback.show(Feedback(texts.saveFailed, isError = true)) }
        }
    }

    /** 收下今日一句：只新增，不会因为再点一次而删除用户的记录。 */
    fun collect(sentence: String) {
        if (sentence in collectedTexts) return
        val record = Quotes.create(sentence, "", "", clock) ?: return
        scope.launch {
            runCatching { records.save(record) }
                .onSuccess { feedback.show(Feedback(texts.saved)) }
                .onFailure { feedback.show(Feedback(texts.saveFailed, isError = true)) }
        }
    }

    fun startEditing(quote: QuoteRecord) {
        query = ""
        text = quote.text; source = quote.source.orEmpty(); reflection = quote.reflection.orEmpty()
        category = quote.category
        editingId = quote.meta.id
        expandedId = null
        scope.launch {
            androidx.compose.runtime.withFrameNanos { }
            listState.scrollToItem(formIndex)
            focus.requestFocus()
        }
    }

    fun delete(quote: QuoteRecord) {
        scope.launch {
            runCatching { records.delete(quote.meta.id) }
                .onSuccess {
                    expandedId = null
                    if (editingId == quote.meta.id) clearForm()
                    feedback.show(Feedback(texts.deleted, undoLabel = texts.undo, undo = { scope.launch { records.save(quote) } }))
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
                art = PageArt.Book,
                title = stringResource(R.string.dest_quote),
                description = "",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = Spacing.sm),
            )
        }
        item(key = "search") {
            SoftTextField(query, { query = it; expandedId = null }, words("搜索金句、出处或感悟","Search quotes, sources or notes", "搜尋金句、出處或感悟"))
            if (searching) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(words("找到 ${shown.orEmpty().size} 条", "Results: ${shown.orEmpty().size}", "找到 ${shown.orEmpty().size} 條"), Modifier.weight(1f), color = ShiguangColors.TextMuted)
                QuietButton(words("清空搜索","Clear", "清空搜尋"), { query = "" })
            }
        }
        if (!searching) {
            item(key = "daily") {
                DailyQuoteCard(daily, collected = daily in collectedTexts, onCollect = { collect(daily) })
            }
        }
        if (!searching) item(key = "form") {
            SoftCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SoftTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = stringResource(R.string.quote_text_placeholder),
                        serif = true,
                        minLines = 2,
                        modifier = Modifier.focusRequester(focus),
                    )
                    // 先写下句子本身，出处与感悟随后出现，界面保持安静
                    if (text.isNotBlank() || editingId != null) {
                        SoftTextField(
                            value = source,
                            onValueChange = { source = it },
                            placeholder = stringResource(R.string.quote_source_placeholder),
                        )
                        SoftTextField(
                            value = reflection,
                            onValueChange = { reflection = it },
                            placeholder = stringResource(R.string.quote_reflection_placeholder),
                            minLines = 2,
                        )

                    }
                    FormActions(
                        feedback = feedback,
                        editing = editingId != null,
                        saveLabel = stringResource(if (editingId != null) R.string.save_changes else R.string.quote_save),
                        canSave = text.isNotBlank(),
                        onSave = ::save,
                        onCancel = ::clearForm,
                    )
                }
            }
        }
        item(key = "list-title") {
            Text(
                stringResource(R.string.quote_list),
                style = MaterialTheme.typography.titleMedium,
                color = ShiguangColors.Charcoal,
                modifier = Modifier.padding(start = Spacing.sm, top = Spacing.md),
            )
        }
        when {
            shown == null -> Unit
            shown.isEmpty() -> item(key = "empty") {
                EmptyText(
                    if (searching) words("没找到相关金句，试试更短的关键词。","No matches. Try a shorter keyword.", "沒找到相關金句，試試更短的關鍵詞。") else stringResource(R.string.quote_empty),
                    Modifier.padding(horizontal = Spacing.sm),
                )
            }
            else -> items(shown, key = { it.meta.id }) { quote ->
                SwipeActions(
                    listOf(
                        SwipeAction(stringResource(R.string.action_edit)) { startEditing(quote) },
                        SwipeAction(stringResource(R.string.action_delete), destructive = true) { delete(quote) },
                    ),
                ) {
                QuoteCard(
                    quote = quote,
                    time = recordTimeLabel(quote.meta.day, quote.meta.createdAt, today, clock.zone()),
                    expanded = expandedId == quote.meta.id,
                    onToggle = { expandedId = if (expandedId == quote.meta.id) null else quote.meta.id },
                    onEdit = { startEditing(quote) },
                    onDelete = { delete(quote) },
                )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(Spacing.lg)) }
    }
}

private fun String.isSubsequenceOf(value: String): Boolean {
    var cursor = 0
    for (char in this) {
        cursor = value.indexOf(char, cursor)
        if (cursor < 0) return false
        cursor++
    }
    return true
}

@Composable
private fun QuoteMark() {
    Text(
        "“",
        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = SerifFamily),
        color = ShiguangColors.Caramel,
        modifier = Modifier
            .height(24.dp)
            .clearAndSetSemantics {},
    )
}

/** 心形按钮：空心时点按收下；收下后实心，不再响应（删除仍在列表里操作）。 */
@Composable
private fun CollectHeart(collected: Boolean, onCollect: () -> Unit) {
    val label = stringResource(if (collected) R.string.quote_collected else R.string.quote_collect)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = !collected, role = Role.Button, onClick = onCollect)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        HeartIcon(filled = collected)
    }
}

/** 今日一句：每天一句，来自内置句子或自己收下的句子；暖色底与普通卡片区分开。 */
@Composable
private fun DailyQuoteCard(text: String, collected: Boolean, onCollect: () -> Unit) {
    SoftCard(Modifier.padding(top = Spacing.sm), tint = ShiguangColors.Honey) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.md, top = Spacing.md, bottom = Spacing.xs, end = Spacing.xs),
        ) {
            Text(
                stringResource(R.string.quote_daily),
                style = MaterialTheme.typography.labelLarge,
                color = ShiguangColors.Caramel,
            )
            Spacer(Modifier.height(Spacing.sm))
            QuoteMark()
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = SerifFamily),
                    color = ShiguangColors.Umber,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = Spacing.sm),
                )
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.mood_calm), null, Modifier.size(78.dp, 62.dp))
                CollectHeart(collected, onCollect)
            }
        }
    }
}

/** 一条金句：引号、衬线原文，其下出处、感悟、（分类与）时间；点按展开长文字与编辑 / 删除。 */
@Composable
private fun QuoteCard(
    quote: QuoteRecord,
    time: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SoftCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.show_actions), role = Role.Button, onClick = onToggle)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            QuoteMark()
            FoldableText(
                quote.text,
                expanded = expanded,
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SerifFamily),
                color = ShiguangColors.Charcoal,
            )
            quote.source?.let {
                Text("—— $it", style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
            }
            quote.reflection?.let {
                FoldableText(
                    it,
                    expanded = expanded,
                    collapsedLines = 3,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShiguangColors.Walnut,
                    modifier = Modifier
                        .padding(top = Spacing.xs)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(ShiguangColors.Wall)
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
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
