package com.shiguang.app.ui.search

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.presetLabel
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.RecordSearch
import com.shiguang.app.domain.record.SearchHit
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTabs
import com.shiguang.app.ui.components.label
import com.shiguang.app.ui.components.recordTimeLabel
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/**
 * 搜索：在本机全部记录里找关键字（见 [RecordSearch]），可按类型筛选；
 * 结果最新在前，摘录里加亮关键字；点一条进入那条记录所在的页面并定位到它。
 */
@Composable
fun SearchScreen(
    records: RecordRepository,
    clock: AppClock,
    onOpen: (Record) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 进入时读一次全部记录；从模块返回时页面会重建，自然拿到最新内容
    var all by remember { mutableStateOf<List<Record>?>(null) }
    LaunchedEffect(records) { all = records.all() }
    var query by rememberSaveable { mutableStateOf("") }
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = kindName?.let { RecordKind.valueOf(it) }
    val today = rememberToday(clock)
    val hits = remember(all, query, kind) { all?.let { RecordSearch.search(it, query, kind, displayName = ::presetLabel) } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "bar") {
            SearchBar(query = query, onQueryChange = { query = it }, onBack = onBack)
        }
        item(key = "kinds") {
            SoftTabs(
                tabs = listOf(stringResource(R.string.review_all)) + RecordKind.entries.map { stringResource(it.label()) },
                selected = if (kind == null) 0 else kind.ordinal + 1,
                onSelect = { kindName = if (it == 0) null else RecordKind.entries[it - 1].name },
            )
        }
        item(key = "status") {
            val text = when {
                RecordSearch.terms(query).isEmpty() -> stringResource(R.string.search_hint)
                hits == null -> null
                hits.isEmpty() -> stringResource(R.string.search_no_result)
                else -> stringResource(R.string.search_count, hits.size)
            }
            if (text != null) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShiguangColors.TextMuted,
                    modifier = Modifier.padding(start = Spacing.sm, top = Spacing.xs),
                )
            }
        }
        items(hits.orEmpty(), key = { it.record.meta.id }) { hit ->
            ResultCard(
                hit = hit,
                time = recordTimeLabel(hit.record.meta.day, hit.record.meta.createdAt, today, clock.zone()),
                onClick = { onOpen(hit.record) },
            )
        }
        item(key = "bottom") { Spacer(Modifier.height(Spacing.lg)) }
    }
}

/** 顶部：返回，加一条圆角搜索框（放大镜、输入、清空）；打开页面即可输入。 */
@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val backLabel = stringResource(R.string.action_back)
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .offset(x = (-4).dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = backLabel },
            contentAlignment = Alignment.Center,
        ) {
            Chevron(ChevronDirection.Left, size = 18.dp)
        }
        Text(stringResource(R.string.dest_search), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        QuietButton(stringResource(R.string.action_cancel), onBack)
    }
    Row(Modifier.fillMaxWidth()) {
        SoftCard(Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .padding(start = Spacing.md, end = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphIcon(Glyph.Search, size = 20.dp, color = ShiguangColors.TextMuted)
                Spacer(Modifier.width(Spacing.sm))
                val style = MaterialTheme.typography.bodyLarge.copy(color = ShiguangColors.Umber)
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = style,
                    cursorBrush = SolidColor(ShiguangColors.Walnut),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(stringResource(R.string.search_placeholder), style = style, color = ShiguangColors.TextMuted)
                            }
                            inner()
                        }
                    },
                )
                if (query.isNotEmpty()) {
                    QuietButton(stringResource(R.string.search_clear), onClick = { onQueryChange("") })
                }
            }
        }
    }
}

/** 一条结果：左边类型的小图标，右边加亮的摘录，下面是类型与时间。 */
@Composable
private fun ResultCard(hit: SearchHit, time: String, onClick: () -> Unit) {
    SoftCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ShiguangColors.Wall),
                contentAlignment = Alignment.Center,
            ) {
                GlyphIcon(hit.record.kind.glyph(), size = 20.dp, color = ShiguangColors.Caramel)
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    highlighted(hit),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SerifFamily),
                    color = ShiguangColors.Umber,
                    maxLines = 3,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(hit.record.kind.label()), style = MaterialTheme.typography.labelSmall, color = ShiguangColors.Caramel)
                    Text(" · $time", style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
                }
            }
        }
    }
}

private fun highlighted(hit: SearchHit): AnnotatedString = buildAnnotatedString {
    append(hit.excerpt)
    hit.highlights.forEach { r ->
        addStyle(SpanStyle(color = ShiguangColors.Caramel, fontWeight = FontWeight.SemiBold, background = ShiguangColors.Wall), r.first, r.last + 1)
    }
}

private fun RecordKind.glyph(): Glyph = when (this) {
    RecordKind.Plan -> Glyph.Plan
    RecordKind.Spark -> Glyph.Spark
    RecordKind.Quote -> Glyph.Quote
    RecordKind.Mood -> Glyph.Mood
    RecordKind.Essay -> Glyph.Essay
}
