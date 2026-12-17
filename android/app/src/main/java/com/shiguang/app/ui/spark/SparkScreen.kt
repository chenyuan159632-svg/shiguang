package com.shiguang.app.ui.spark

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.SwipeAction
import com.shiguang.app.ui.components.SwipeActions
import com.shiguang.app.ui.components.presetLabel
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.record.Sparks
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.CategoryPicker
import com.shiguang.app.ui.components.EmptyText
import com.shiguang.app.ui.components.Feedback
import com.shiguang.app.ui.components.FeedbackLine
import com.shiguang.app.ui.components.FeedbackTexts
import com.shiguang.app.ui.components.FocusRecordEffect
import com.shiguang.app.ui.components.FoldableText
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.PlusButton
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

/** 灵光卡片左边的小狗：看书、敲电脑、趴在盒子里，按记录轮流出现，同一条总是同一只。 */
private val SparkArts = listOf(R.drawable.spark_book, R.drawable.spark_laptop, R.drawable.spark_box)

@DrawableRes
internal fun sparkArt(id: String): Int = SparkArts[Math.floorMod(id.hashCode(), SparkArts.size)]

/**
 * 灵光一现：打开即可输入（自动聚焦），写完点「留下」或键盘完成键保存。
 * 分栏「全部 / 生活 / 工作 / 创意」筛选列表；在某个分类里写下的灵光默认归入这个分类，表单里也可以改选或不选。
 * 列表最新在前；点一条显示「删除」，删除后 5 秒内可撤销。右下角 ＋ 回到输入框。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SparkScreen(
    records: RecordRepository,
    clock: AppClock,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
    onFocused: () -> Unit = {},
) {
    val sparks by remember(records) { records.observeKind(RecordKind.Spark) }.collectAsState(initial = null)
    var input by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 为「全部」，其余对应 Sparks.CATEGORIES
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val feedback = rememberFeedbackState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val today = rememberToday(clock)
    val text = FeedbackTexts.current(saved = R.string.spark_saved)

    // 只在第一次打开时自动聚焦（从搜索来定位某一条时不弹键盘）；输入框在懒加载列表里，要等它组合出来后再请求
    var autoFocused by rememberSaveable { mutableStateOf(focusId != null) }
    val listState = rememberLazyListState()
    val current = Sparks.CATEGORIES.getOrNull(tab - 1)
    val list = sparks?.filterIsInstance<SparkRecord>()?.filter { current == null || it.category == current }
    FocusRecordEffect(
        focusId = focusId,
        listState = listState,
        key = list,
        indexOf = { id -> list?.indexOfFirst { it.meta.id == id }?.let { if (it < 0) -1 else LIST_START + it } },
        onExpand = { expandedId = it },
        onFocused = onFocused,
    )

    fun save() {
        val spark = Sparks.create(input, clock, category) ?: return
        scope.launch {
            runCatching { records.save(spark) }
                .onSuccess { input = ""; feedback.show(Feedback(text.saved)) }
                .onFailure { feedback.show(Feedback(text.saveFailed, isError = true)) } // 保留输入，不丢内容
        }
    }

    fun delete(spark: SparkRecord) {
        scope.launch {
            runCatching { records.delete(spark.meta.id) }
                .onSuccess {
                    expandedId = null
                    feedback.show(Feedback(text.deleted, undoLabel = text.undo, undo = { scope.launch { records.save(spark) } }))
                }
                .onFailure { feedback.show(Feedback(text.deleteFailed, isError = true)) }
        }
    }

    fun selectTab(index: Int) {
        tab = index
        category = Sparks.CATEGORIES.getOrNull(index - 1)
    }

    Box(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item(key = "header") {
                ArtHeader(
                    art = PageArt.Bulb,
                    title = stringResource(R.string.dest_spark),
                    description = stringResource(R.string.spark_header_desc),
                    onBack = onBack,
                    modifier = Modifier.padding(horizontal = Spacing.sm),
                )
            }
            item(key = "form") {
                LaunchedEffect(Unit) {
                    if (!autoFocused) {
                        autoFocused = true
                        focus.requestFocus()
                    }
                }
                SoftCard(Modifier.padding(top = Spacing.xs)) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SoftTextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = stringResource(R.string.spark_placeholder),
                            serif = true,
                            minLines = 3, maxLines = 6,
                            onImeAction = ::save,
                            modifier = Modifier.focusRequester(focus),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.background(ShiguangColors.Sand, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
                                var menu by remember { mutableStateOf(false) }
                                val none = words("未分类", "Uncategorized", "未分類")
                                QuietButton((category?.let(::presetLabel) ?: none) + "  ⌄", { menu = true })
                                androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = ShiguangColors.Card) {
                                    androidx.compose.material3.DropdownMenuItem(text = { Text(none) }, onClick = { category = null; menu = false })
                                    Sparks.CATEGORIES.forEach { name ->
                                        androidx.compose.material3.DropdownMenuItem(text = { Text(presetLabel(name)) },
                                            onClick = { category = name; menu = false })
                                    }
                                }
                            }
                            FeedbackLine(feedback, modifier = Modifier.weight(1f))
                            AccentButton(stringResource(R.string.spark_save), onClick = ::save, enabled = input.isNotBlank())
                        }
                    }
                }
            }
            item(key = "list-title") {
                Text(
                    stringResource(R.string.spark_list),
                    style = MaterialTheme.typography.titleMedium,
                    color = ShiguangColors.Charcoal,
                    modifier = Modifier.padding(start = Spacing.sm, top = Spacing.md),
                )
            }
            item(key = "tabs") {
                SoftTabs(
                    tabs = listOf(stringResource(R.string.spark_tab_all)) + Sparks.CATEGORIES.map(::presetLabel),
                    selected = tab,
                    onSelect = ::selectTab,
                    modifier = Modifier.padding(top = Spacing.md),
                )
            }
            when {
                list == null -> Unit // 首次读取中，不闪现空状态
                list.isEmpty() -> item(key = "empty") {
                    EmptyText(
                        stringResource(if (current == null) R.string.spark_empty else R.string.spark_category_empty),
                        Modifier.padding(start = Spacing.sm),
                    )
                }
                else -> items(list, key = { it.meta.id }) { spark ->
                    SwipeActions(listOf(SwipeAction(stringResource(R.string.action_delete), destructive = true) { delete(spark) })) {
                    SparkCard(
                        spark = spark,
                        timeLabel = recordTimeLabel(spark.meta.day, spark.meta.createdAt, today, clock.zone()),
                        expanded = expandedId == spark.meta.id,
                        onToggle = { expandedId = if (expandedId == spark.meta.id) null else spark.meta.id },
                        onDelete = { delete(spark) },
                    )
                    }
                }
            }
            item(key = "bottom") { Spacer(Modifier.height(88.dp)) } // 给右下角的 ＋ 留出位置
        }
        // 键盘弹出时已经在写了，＋ 收起来，免得浮在键盘上方挡住「留下」
        if (!WindowInsets.isImeVisible) PlusButton(
            stringResource(R.string.spark_new),
            onClick = {
                scope.launch {
                    listState.animateScrollToItem(FORM_INDEX)
                    focus.requestFocus()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Spacing.lg, bottom = Spacing.lg),
        )
    }
}

/** 列表里的位置：页头、分栏、表单、列表标题，之后是灵光。 */
private const val FORM_INDEX = 1
private const val LIST_START = 4

/** 一条灵光：左边小狗，右边衬线文字与时间；点按展开长文字与「删除」。 */
@Composable
private fun SparkCard(
    spark: SparkRecord,
    timeLabel: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    SoftCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.show_actions), role = Role.Button, onClick = onToggle)
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(Radius.md))
                    .background(ShiguangColors.Wall)
                    .padding(Spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(sparkArt(spark.meta.id)),
                    contentDescription = null, // 装饰
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FoldableText(
                    spark.text,
                    expanded = expanded,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SerifFamily),
                    color = ShiguangColors.Umber,
                )
                Text(
                    spark.category?.let { stringResource(R.string.spark_meta, presetLabel(it), timeLabel) } ?: timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiguangColors.TextMuted,
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(end = Spacing.sm, bottom = Spacing.xs),
                horizontalArrangement = Arrangement.End,
            ) {
                QuietButton(stringResource(R.string.action_delete), onClick = onDelete)
            }
        }
    }
}
