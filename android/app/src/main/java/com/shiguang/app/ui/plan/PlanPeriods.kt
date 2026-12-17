package com.shiguang.app.ui.plan

import com.shiguang.app.ui.components.*
import androidx.compose.material3.*
import com.shiguang.app.domain.record.Plans
import com.shiguang.app.ui.components.FeedbackTexts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanStatus
import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.today
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Feedback
import com.shiguang.app.ui.components.FeedbackLine
import com.shiguang.app.ui.components.FeedbackState
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.PageArtIcon
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTextField
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.Switcher
import com.shiguang.app.ui.components.monthDayText
import com.shiguang.app.ui.components.monthTitleText
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

/**
 * 周计划是独立的周期计划，不汇总或包含「今日计划」。
 */
@Composable
internal fun WeekPlans(
    records: RecordRepository,
    start: LocalDate,
    onWeekChange: (LocalDate) -> Unit,
    clock: AppClock, focus: String?,
    modifier: Modifier,
) {
    val week by remember(records) { records.observeKind(com.shiguang.app.domain.record.RecordKind.Plan) }.collectAsState(initial = null)

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.lg),
    ) {
        item(key = "week") {
            PeriodCard {
                Switcher(
                    label = stringResource(R.string.review_week_range, monthDayText(start), monthDayText(start.plusDays(6))),
                    prevLabel = stringResource(R.string.review_prev_week),
                    nextLabel = stringResource(R.string.review_next_week),
                    canGoNext = true,
                    onPrev = { onWeekChange(start.minusWeeks(1)) },
                    onNext = { onWeekChange(start.plusWeeks(1)) },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        val list = week
        if (list != null) {
            val weekly = list.filterIsInstance<PlanRecord>().forPeriod(PlanType.Weekly, start, start.plusDays(7))
            item(key = "banner") { PlanBanner(stringResource(R.string.plan_week_goal), weekly, R.drawable.spark_laptop) }
            item(key = "goal") { PeriodItems(weekly, records, clock, focus, R.string.plan_week_goal_empty) }
        }
    }
}

/**
 * 月计划是独立的周期计划，不汇总或包含「今日计划」。
 */
@Composable
internal fun MonthPlans(
    records: RecordRepository,
    month: YearMonth, clock: AppClock, focus: String?,
    onMonthChange: (YearMonth) -> Unit,
    modifier: Modifier,
) {
    val start = month.atDay(1)
    val monthRecords by remember(records) {
        records.observeKind(com.shiguang.app.domain.record.RecordKind.Plan)
    }.collectAsState(initial = null)

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.lg),
    ) {
        item(key = "month") {
            PeriodCard {
                Switcher(
                    label = monthTitleText(month),
                    prevLabel = stringResource(R.string.review_prev_month),
                    nextLabel = stringResource(R.string.review_next_month),
                    canGoNext = true,
                    onPrev = { onMonthChange(month.minusMonths(1)) },
                    onNext = { onMonthChange(month.plusMonths(1)) },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        monthRecords?.let { list ->
            val monthly = list.filterIsInstance<PlanRecord>().forPeriod(PlanType.Monthly, start, start.plusMonths(1))
            item(key = "banner") { PlanBanner(stringResource(R.string.plan_month_goal), monthly, R.drawable.spark_book) }
            item(key = "goal") { PeriodItems(monthly, records, clock, focus, R.string.plan_month_goal_empty) }
        }
    }
}

/** 新建计划：小狗、一句说明，下面四种计划类型的卡片。 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun NewPlan(initial: PlanType?, week: LocalDate, month: YearMonth, onCreated: (PlanType, LocalDate) -> Unit, records: RecordRepository, clock: AppClock, feedback: FeedbackState, onPickDaily: () -> Unit, modifier: Modifier) {
    var selected by rememberSaveable { mutableStateOf<PlanType?>(initial) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val today = rememberToday(clock)
    val saveError = FeedbackTexts.current(saved = R.string.plan_saved).saveFailed
    val createdText = stringResource(R.string.plan_created)
    fun range(type: PlanType): Pair<LocalDate, LocalDate> = when (type) {
        PlanType.Daily -> today to today
        PlanType.Weekly -> maxOf(today, week).let { it to it.plusDays(6) }
        PlanType.Monthly -> maxOf(today, month.atDay(1)).let { it to it.plusDays(29) }
        PlanType.Custom -> today to today.plusDays(89)
    }
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.lg),
    ) {
        item(key = "art") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(words("先从一件小事开始", "One step at a time", "先從一件小事開始"), style = MaterialTheme.typography.titleLarge.copy(fontFamily = SerifFamily))
                    Text(words("想做的事，给它留一点时间。", "Make time for what matters.", "想做的事，給它留一點時間。"), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
                }
                Image(painterResource(R.drawable.plan_dog_tea), null, Modifier.fillMaxWidth(.34f).heightIn(max = 80.dp))
            }
        }
        val types = listOf(
            Quad(PageArt.Sun, R.string.plan_type_daily, R.string.plan_type_daily_desc, PlanType.Daily),
            Quad(PageArt.Calendar, R.string.plan_type_weekly, R.string.plan_type_weekly_desc, PlanType.Weekly),
            Quad(PageArt.Calendar, R.string.plan_type_monthly, R.string.plan_type_monthly_desc, PlanType.Monthly),
            Quad(PageArt.Book, R.string.plan_type_custom, R.string.plan_type_custom_desc, PlanType.Custom),
        )
        types.chunked(2).forEachIndexed { row, pair ->
            item(key = "types-$row") {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    pair.forEach { (art, name, desc, type) ->
                        TypeCard(
                            art = art,
                            name = stringResource(name),
                            description = stringResource(desc),
                            selected = selected == type,
                            onClick = { if (type == PlanType.Daily) onPickDaily() else selected = type },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
        selected?.let { type ->
            item(key = "editor") {
                val defaultRange = range(type)
                var customStartText by rememberSaveable(type, today) { mutableStateOf(defaultRange.first.toString()) }
                var customEndText by rememberSaveable(type, today) { mutableStateOf(defaultRange.second.toString()) }
                val start = maxOf(today, LocalDate.parse(customStartText))
                val end = maxOf(start, LocalDate.parse(customEndText))
                SoftCard {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(stringResource(R.string.plan_quick_create), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal)
                        SoftTextField(title, { title = it }, placeholder = stringResource(R.string.plan_title_placeholder), maxLines = 2)
                        var picking by rememberSaveable { mutableStateOf(false) }
                        val create: () -> Unit = create@ {
                            if (title.isBlank() || start < clock.today() || end < start) return@create
                            val plan = PlanRecord(
                                meta = RecordMeta.new(clock, start), text = title.trim(), type = type,
                                startDate = start, endDate = end, status = PlanStatus.InProgress,
                                description = description.trim().takeIf { it.isNotEmpty() },
                            )
                            scope.launch {
                                runCatching { records.save(plan) }
                                    .onFailure { feedback.show(Feedback(saveError, isError = true)) }
                                    .onSuccess { title = ""; description = ""; selected = null; feedback.show(Feedback(createdText)); onCreated(type, start) }
                            }
                        }
                        val dates = "$start – $end"
                        NotebookRow(words("时间范围","Dates", "時間範圍"), Glyph.Review, dates) { picking = true }
                        Hairline()
                        SoftTextField(description, { description = it }, words("计划描述（选填）","Description (optional)", "計畫描述（選填）"), maxLines = 8)
                        AccentButton(stringResource(R.string.plan_create), create, enabled = title.isNotBlank(), modifier = Modifier.fillMaxWidth())
                        if (picking) PlanDates(start, end, today, today, { picking = false }) { first, last ->
                            customStartText = first.toString()
                            customEndText = last.toString()
                            picking = false
                        }
                    }
                }
            }
        }
        item(key = "feedback") { FeedbackLine(feedback) }

    }
}

@Composable
private fun TypeCard(art: PageArt, name: String, description: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    SoftCard(modifier, tint = if (selected) ShiguangColors.Wall else ShiguangColors.Card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PageArtIcon(art, size = 24.dp)
            Text(name, style = MaterialTheme.typography.titleSmall, color = ShiguangColors.Charcoal, textAlign = TextAlign.Center)
            Text(description, style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted, textAlign = TextAlign.Center)
        }
    }
}

private data class Quad(val art: PageArt, val name: Int, val desc: Int, val type: PlanType)


@Composable
internal fun planStatusText(status: PlanStatus): String = when (status) {
    PlanStatus.Completed -> stringResource(R.string.plan_status_completed)
    PlanStatus.Postponed -> stringResource(R.string.plan_status_postponed)
    PlanStatus.Abandoned -> stringResource(R.string.plan_status_abandoned)
    else -> stringResource(R.string.plan_status_in_progress)
}

@Composable
private fun PeriodCard(content: @Composable () -> Unit) {
    SoftCard {
        Box(Modifier.padding(Spacing.xs)) { content() }
    }
}

@Composable
internal fun PeriodItems(plans: List<PlanRecord>, records: RecordRepository, clock: AppClock, focus: String?, empty: Int?, compact: Boolean = false) {
    val scope = rememberCoroutineScope()
    val feedback = com.shiguang.app.ui.components.rememberFeedbackState()
    val text = FeedbackTexts.current(saved = R.string.plan_saved)
    var expanded by rememberSaveable(focus) { mutableStateOf(focus) }
    fun save(updated: PlanRecord) {
        scope.launch { runCatching { records.save(updated) }.onFailure { feedback.show(Feedback(text.saveFailed, isError = true)) } }
    }
    val day = rememberToday(clock)
    Column(Modifier.fillMaxWidth()) {
        if (plans.isEmpty() && empty != null) Text(stringResource(empty), Modifier.padding(Spacing.md), color = ShiguangColors.TextMuted)
        val buckets = plans.groupBy {
            when {
                compact -> 0
                it.done -> 3
                it.status == PlanStatus.Abandoned -> 4
                it.endDate < day -> 2
                it.startDate > day -> 1
                else -> 0
            }
        }.toSortedMap()
        buckets.forEach { (index, group) ->
            val label = listOf(words("进行中","Active", "進行中"), words("即将开始","Upcoming", "即將開始"), words("已到期","Overdue"),
                words("已完成","Completed"), words("已结束","Ended", "已結束"))[index]
            var show by rememberSaveable(index, focus, compact) { mutableStateOf(index < 3 || group.any { it.meta.id == focus }) }
            if (!compact) Text("$label   ${group.size}" + if (show) "  −" else "  +",
                Modifier.fillMaxWidth().clickable { show = !show }.padding(vertical = 12.dp), color = ShiguangColors.LeafDeep)
            if (show) group.sortedWith(compareBy({ it.meta.id != focus }, { it.endDate })).forEach { plan ->
                androidx.compose.runtime.key(plan.meta.id) {
                    PlanItem(plan, expanded == plan.meta.id,
                        { save(if (it) Plans.complete(plan, clock) else Plans.reopen(plan, clock)) },
                        { expanded = if (expanded == plan.meta.id) null else plan.meta.id }, clock, ::save,
                        action = {
                            QuietButton(stringResource(R.string.action_delete), {
                                scope.launch {
                                    runCatching { records.delete(plan.meta.id) }
                                        .onSuccess { feedback.show(Feedback(text.deleted, undoLabel = text.undo, undo = { scope.launch { records.save(plan) } })) }
                                        .onFailure { feedback.show(Feedback(text.deleteFailed, isError = true)) }
                                }
                            })
                        }, dayLabel = if (compact) planName(plan.type) + " · ${plan.endDate}" else "${plan.startDate} – ${plan.endDate}", records = records, compact = compact, currentDay = day)
                }
            }
        }
        FeedbackLine(feedback)
    }
}

@Composable
internal fun LongTermPlans(records: RecordRepository, clock: AppClock, focus: String?, modifier: Modifier) {
    val entries by remember(records) { records.observeKind(com.shiguang.app.domain.record.RecordKind.Plan) }
        .collectAsState(initial = emptyList())
    val plans = entries.filterIsInstance<PlanRecord>().filter { it.type == PlanType.Custom }
        .sortedWith(compareBy({ it.done }, { it.endDate }))
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item { PlanBanner(planName(PlanType.Custom), plans, R.drawable.mood_hopeful) }
        item {
            if (plans.isEmpty()) IllustratedNote(words("还没有长期计划", "No long-term plans yet", "還沒有長期計畫"),
                stringResource(R.string.plan_type_custom_desc), R.drawable.plan_dog_tea)
            else PeriodItems(plans, records, clock, focus, null)
        }
    }
}
