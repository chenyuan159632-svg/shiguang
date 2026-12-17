package com.shiguang.app.ui.records

import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.ui.components.presetLabel
import com.shiguang.app.ui.components.fullDateText
import com.shiguang.app.ui.components.monthDayText
import com.shiguang.app.ui.components.weekdayText
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.ui.components.JournalArt
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.components.MoodArt
import com.shiguang.app.ui.components.QuickRecordButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTabs
import com.shiguang.app.ui.components.clockTimeLabel
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale


/** 筛选栏的顺序；null 为全部。 */
private val Filters: List<RecordKind?> = listOf(null) + RecordKind.entries

/**
 * 记录：集中查看全部已保存的内容。按类型筛选，按日期分组（新的在前），
 * 一天的计划合成一张汇总卡；点卡片进入那条记录所在的页面（复用现有的查看、编辑、删除）。
 * 右下角的 ＋ 是快速记录。
 */
@Composable
fun RecordsScreen(
    records: RecordRepository,
    clock: AppClock,
    attachments: AttachmentStore,
    onOpenRecord: (Record) -> Unit,
    onOpen: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    var calendar by rememberSaveable { mutableStateOf(false) }
    if (calendar) {
        androidx.activity.compose.BackHandler { calendar = false }
        com.shiguang.app.ui.review.RecordCalendar(records,clock,onOpen,{ calendar = false },modifier)
        return
    }
    val all by remember(records) { records.observeAll() }.collectAsState(initial = null)
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = kindName?.let { RecordKind.valueOf(it) }
    val today = rememberToday(clock)
    val feed = remember(all, kind) { all?.let { recordsFeed(it, kind) } }

    Box(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item(key = "header") { RecordsHeader(onCalendar = { calendar = true }, onSearch = { onOpen(Destination.Search) }) }
            item(key = "filters") {
                SoftTabs(
                    tabs = listOf(
                        stringResource(R.string.review_all),
                        stringResource(R.string.records_tab_plan),
                        stringResource(R.string.records_tab_spark),
                        stringResource(R.string.records_tab_quote),
                        stringResource(R.string.records_tab_mood),
                        stringResource(R.string.records_tab_essay),
                    ),
                    selected = Filters.indexOf(kind),
                    onSelect = { kindName = Filters[it]?.name },
                    modifier = Modifier.padding(bottom = Spacing.xs),
                )
            }
            when {
                feed == null -> Unit // 首次读取中，不闪现空状态
                all.isNullOrEmpty() -> item(key = "empty") { EmptyRecords() }
                feed.isEmpty() -> item(key = "kind-empty") {
                    Text(
                        stringResource(R.string.records_kind_empty),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                        color = ShiguangColors.TextMuted,
                        modifier = Modifier.padding(start = Spacing.sm, top = Spacing.md),
                    )
                }
                else -> feed.forEach { group ->
                    item(key = "day-${group.day}") { DayLabel(group.day, today) }
                    group.entries.forEach { entry ->
                        item(key = "entry-${entry.key}") {
                            when (entry) {
                            is FeedEntry.PlanDay -> PlanDayCard(entry, isToday = entry.day == today, onClick = { onOpenRecord(entry.plans.firstOrNull { !it.done } ?: entry.plans.first()) })
                            is FeedEntry.Single -> RecordCard(entry.record, attachments, clockTimeLabel(entry.record.meta.createdAt, clock.zone()), onClick = { onOpenRecord(entry.record) })
                            }
                        }
                    }
                }
            }
            // 给右下角的 ＋ 留出位置，最后一张卡片不被挡住
            item(key = "bottom") { Spacer(Modifier.height(96.dp)) }
        }
        QuickRecordButton(
            onOpen = onOpen,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Spacing.lg, bottom = Spacing.lg),
        )
    }
}

@Composable
private fun RecordsHeader(onCalendar: () -> Unit, onSearch: () -> Unit) {
    val searchLabel = stringResource(R.string.dest_search)
    Row(
        modifier = Modifier.padding(start = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                stringResource(R.string.dest_records),
                style = MaterialTheme.typography.headlineSmall,
                color = ShiguangColors.Charcoal,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.dest_records_desc), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
        }
        val calendarLabel = com.shiguang.app.ui.components.words("记录日历","Journal calendar", "記錄日曆")
        Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onCalendar)
            .semantics { contentDescription = calendarLabel }, contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.Review, size = 22.dp, color = ShiguangColors.Walnut)
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onSearch)
                .semantics { contentDescription = searchLabel },
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.Search, size = 22.dp, color = ShiguangColors.Walnut)
        }
    }
}

/** 日期分组：10月26日 · 今天 / 10月25日 · 昨天 / 10月24日 · 星期六。 */
@Composable
private fun DayLabel(day: LocalDate, today: LocalDate) {
    val suffix = when (day) {
        today -> stringResource(R.string.records_today)
        today.minusDays(1) -> stringResource(R.string.records_yesterday)
        else -> weekdayText(day)
    }
    val date = if (day.year == today.year) monthDayText(day) else fullDateText(day)
    Text(
        if (day == today || day == today.minusDays(1)) "$suffix · $date" else "$date · $suffix",
        style = MaterialTheme.typography.titleMedium.copy(fontFamily=SerifFamily),
        color = ShiguangColors.Walnut,
        modifier = Modifier
            .padding(start = Spacing.sm, top = Spacing.md)
            .semantics { heading() },
    )
}

/** 卡片外形：左边一个圆形图标位，中间内容，右上角时间或进度。 */
@Composable
private fun FeedCard(
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    trailing: String,
    content: @Composable () -> Unit,
) {
    val line = ShiguangColors.SandDeep.copy(alpha=.67f)
    Row(Modifier.fillMaxWidth().drawBehind {
        val x = 16.dp.toPx()
        drawLine(line, Offset(x,9.dp.toPx()),Offset(x,size.height+18.dp.toPx()),1.dp.toPx())
    }.clickable(role = Role.Button,onClick = onClick).padding(vertical = 9.dp)) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(ShiguangColors.Wall),contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
                Text(trailing,Modifier.align(Alignment.TopEnd),style = MaterialTheme.typography.labelMedium,color=ShiguangColors.TextMuted)
            }
        }
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(text, Modifier.fillMaxWidth(.65f), style = MaterialTheme.typography.titleSmall, color = ShiguangColors.Walnut)
}

@Composable
private fun CardBody(text: String, lines: Int = 2, serif: Boolean = true) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge.let { if (serif) it.copy(fontFamily = SerifFamily) else it },
        color = ShiguangColors.Umber,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 一天的计划：标题、还没完成的第一件（都完成了就是第一件）、「完成 x/y」。 */
@Composable
private fun PlanDayCard(entry: FeedEntry.PlanDay, isToday: Boolean, onClick: () -> Unit) {
    val lead = entry.plans.firstOrNull { !it.done } ?: entry.plans.first()
    val more = if (entry.plans.size > 1) stringResource(R.string.records_plan_more, entry.plans.size - 1) else ""
    FeedCard(
        onClick = onClick,
        leading = {
            if (entry.done == entry.plans.size) GlyphIcon(Glyph.Plan, size = 22.dp, color = ShiguangColors.Caramel)
            else GlyphIcon(Glyph.Review,size=19.dp,color=ShiguangColors.Walnut)
        },
        trailing = stringResource(R.string.records_plan_progress, entry.done, entry.plans.size),
    ) {
        CardTitle(stringResource(when (lead.type) {
            PlanType.Daily -> if (isToday) R.string.records_plan_today else R.string.records_plan_day
            PlanType.Weekly -> R.string.plan_type_weekly
            PlanType.Monthly -> R.string.plan_type_monthly
            PlanType.Custom -> R.string.plan_type_custom
        }))
        CardBody(lead.text + more, lines = 1, serif = false)
        com.shiguang.app.ui.plan.ProgressBar(entry.done.toFloat()/entry.plans.size,Modifier.fillMaxWidth(.82f))
    }
}

@Composable
private fun RecordCard(record: Record, store: AttachmentStore, time: String, onClick: () -> Unit) {
    when (record) {
        is PlanRecord -> Unit // 计划都在汇总卡里
        is SparkRecord -> FeedCard(onClick, { GlyphIcon(Glyph.Spark, size = 22.dp, color = ShiguangColors.Caramel) }, time) {
            CardTitle(stringResource(R.string.dest_spark))
            CardBody(record.text)
        }
        is QuoteRecord -> FeedCard(onClick, { GlyphIcon(Glyph.Quote, size = 22.dp, color = ShiguangColors.Caramel) }, time) {
            CardTitle(stringResource(R.string.dest_quote))
            CardBody("“${record.text}”")
            record.source?.let { Text("—— $it", style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted, maxLines = 1) }
        }
        is MoodRecord -> FeedCard(onClick, { GlyphIcon(Glyph.Mood, size=20.dp,color=ShiguangColors.Rust) }, time) {
            CardTitle(stringResource(R.string.dest_mood) + if (record.note.isBlank()) "" else " · " + presetLabel(record.mood))
            Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (record.note.isNotBlank()) CardBody(record.note)
                    else Text(presetLabel(record.mood),style=MaterialTheme.typography.bodyLarge)
                }
                if (record.mood == "平静") JournalArt(3,Modifier.size(76.dp))
                else MoodArt(record.mood,Modifier.size(68.dp))
            }
        }
        is EssayRecord -> FeedCard(onClick, { GlyphIcon(Glyph.Essay, size = 22.dp, color = ShiguangColors.Caramel) }, time) {
            CardTitle(stringResource(R.string.dest_essay))
            Text(
                record.title ?: stringResource(R.string.essay_untitled),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = SerifFamily),
                color = if (record.title != null) ShiguangColors.Charcoal else ShiguangColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (record.body.isNotBlank()) CardBody(record.body)
            record.attachments.firstOrNull(Attachments::isImage)?.let {
                com.shiguang.app.ui.essay.FeedPhoto(store.file(it),Modifier.fillMaxWidth().aspectRatio(2.25f))
            }
        }
    }
}

/** 一条记录都没有时：小狗加两行字，不放示例内容。 */
@Composable
private fun EmptyRecords() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Image(
            painter = painterResource(R.drawable.empty_dog),
            contentDescription = null, // 装饰
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(width = 200.dp, height = 126.dp),
        )
        Text(stringResource(R.string.records_empty_title), style = MaterialTheme.typography.titleMedium.copy(fontFamily = SerifFamily), color = ShiguangColors.Umber)
        Text(stringResource(R.string.records_empty_body), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
    }
}
