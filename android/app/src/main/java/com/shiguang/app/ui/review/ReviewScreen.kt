package com.shiguang.app.ui.review

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.monthTitleText
import com.shiguang.app.ui.components.monthDayWeekdayText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.EmptyText
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.MoodArt
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.RecordRow
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTabs
import com.shiguang.app.ui.components.Switcher
import com.shiguang.app.ui.components.clockTimeLabel
import com.shiguang.app.ui.components.destination
import com.shiguang.app.ui.components.label
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.components.summaryOf
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 回看的时间尺度。 */
enum class ReviewScale { Week, Month, Year }


/**
 * 时光回顾：按周 / 月 / 年回看（周：心情曲线、关键词与统计；月：月历，记过心情的日子是一只小狗；
 * 年：十二个月的摘要），点某一天进入当天；月与日可按类型筛选。只读：点非计划记录进入对应模块。
 */
@Composable
fun RecordCalendar(
    records: RecordRepository,
    clock: AppClock,
    onOpen: (Destination) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialDay: LocalDate? = null,
    onInitialDayUsed: () -> Unit = {},
) {
    val today = rememberToday(clock)
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(initialDay ?: today).toString()) }
    // 从搜索点了一条过去的计划时，直接打开那一天
    var dayText by rememberSaveable { mutableStateOf(initialDay?.toString()) }
    LaunchedEffect(Unit) { if (initialDay != null) onInitialDayUsed() }
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    var scaleName by rememberSaveable { mutableStateOf(ReviewScale.Week.name) }
    var weekText by rememberSaveable { mutableStateOf(weekStart(today).toString()) }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val scale = ReviewScale.valueOf(scaleName)
    val month = YearMonth.parse(monthText)
    val kind = kindName?.let { RecordKind.valueOf(it) }
    val day = dayText?.let { LocalDate.parse(it) }

    val filters: @Composable () -> Unit = {
        KindFilters(selected = kind, onSelect = { kindName = it?.name })
    }
    val open: (Record) -> Unit = { record -> onOpen(record.kind.destination()) }

    if (day != null) {
        BackHandler { dayText = null }
        DayView(
            records = records,
            clock = clock,
            day = day,
            today = today,
            kind = kind,
            filters = filters,
            onDayChange = { dayText = it.toString() },
            onOpen = open,
            onBack = { dayText = null },
            modifier = modifier,
        )
    } else {
        val scaleTabs: @Composable () -> Unit = {
            SoftTabs(
                tabs = listOf(
                    words("日","Day"),
                    stringResource(R.string.review_scale_week),
                    stringResource(R.string.review_scale_month),
                    stringResource(R.string.review_scale_year),
                ),
                selected = scale.ordinal + 1,
                onSelect = { if (it == 0) dayText = today.toString() else scaleName = ReviewScale.entries[it - 1].name },
                modifier = Modifier.padding(top = Spacing.md),
            )
        }
        val openDay: (LocalDate) -> Unit = { dayText = it.toString(); monthText = YearMonth.from(it).toString() }
        when (scale) {
            ReviewScale.Week -> WeekView(
                records = records,
                clock = clock,
                start = LocalDate.parse(weekText),
                today = today,
                scaleTabs = scaleTabs,
                onWeekChange = { weekText = it.toString() },
                onDayOpen = openDay,
                onOpen = open,
                onBack = onBack,
                modifier = modifier,
            )
            ReviewScale.Month -> MonthView(
                records = records,
                clock = clock,
                month = month,
                today = today,
                kind = kind,
                filters = filters,
                scaleTabs = scaleTabs,
                onMonthChange = { monthText = it.toString() },
                onDayOpen = openDay,
                onOpen = open,
                onBack = onBack,
                modifier = modifier,
            )
            ReviewScale.Year -> YearView(
                records = records,
                year = year,
                today = today,
                scaleTabs = scaleTabs,
                onYearChange = { year = it },
                onMonthOpen = { monthText = it.toString(); scaleName = ReviewScale.Month.name },
                onBack = onBack,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun MonthView(
    records: RecordRepository,
    clock: AppClock,
    month: YearMonth,
    today: LocalDate,
    kind: RecordKind?,
    filters: @Composable () -> Unit,
    scaleTabs: @Composable () -> Unit,
    onMonthChange: (YearMonth) -> Unit,
    onDayOpen: (LocalDate) -> Unit,
    onOpen: (Record) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val all by remember(records, month) {
        records.observeRange(month.atDay(1), month.plusMonths(1).atDay(1))
    }.collectAsState(initial = null)
    val shown = all?.ofKind(kind)
    // 每天最后记下的心情，月历上画成那只小狗；只看别的类型时不显示
    val moods = if (kind == null || kind == RecordKind.Mood) {
        all.orEmpty().filterIsInstance<MoodRecord>()
            .groupBy { it.meta.day }
            .mapValues { (_, list) -> list.maxBy { it.meta.createdAt }.mood }
    } else {
        emptyMap()
    }

    // 月历上选中的一天：点日期先在下方看一眼这天的摘要，再点摘要进入这一天。默认是今天（如果在这个月里）
    var selectedText by rememberSaveable(month) {
        mutableStateOf(today.takeIf { YearMonth.from(it) == month }?.toString())
    }
    val selected = selectedText?.let { LocalDate.parse(it) }

    ReviewColumn(onBack, modifier, top = scaleTabs) {
        item(key = "calendar") {
            SoftCard(Modifier.padding(top = Spacing.md)) {
                Column(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm)) {
                    Switcher(
                        label = monthTitleText(month),
                        prevLabel = stringResource(R.string.review_prev_month),
                        nextLabel = stringResource(R.string.review_next_month),
                        canGoNext = canGoToNextMonth(month, today),
                        onPrev = { onMonthChange(month.minusMonths(1)) },
                        onNext = { onMonthChange(month.plusMonths(1)) },
                    )
                    val counts = shown.orEmpty().groupingBy { it.meta.day }.eachCount()
                    MonthCalendar(month, today, counts, moods, selected, onSelect = { selectedText = it.toString() })
                }
            }
        }
        if (!shown.isNullOrEmpty()) item(key = "month-count") {
            val days = shown.map { it.meta.day }.distinct().size
            IllustratedNote(words("$days 个记录日", "Active days · $days", "$days 個記錄日"),
                words("共 ${shown.size} 条记录", "Entries: ${shown.size}", "共 ${shown.size} 條記錄"), R.drawable.mood_calm)
        }
        if (selected != null && shown != null) {
            item(key = "summary") {
                val dayRecords = shown.filter { it.meta.day == selected }.sortedBy { it.meta.createdAt }
                DaySummaryCard(selected, dayRecords, moods[selected], onOpen = { onDayOpen(selected) })
            }
        }
        item(key = "filters") { filters() }
        when {
            shown == null -> Unit
            shown.isEmpty() -> item(key = "empty") {
                EmptyText(stringResource(R.string.review_month_empty), Modifier.padding(start = Spacing.sm))
            }
            else -> groupByDay(shown).forEach { (date, dayRecords) ->
                item(key = "day-$date") {
                    SoftCard {
                        DayHeader(date, dayRecords.size, onClick = { onDayOpen(date) })
                        RecordRows(dayRecords, clock, onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayView(
    records: RecordRepository,
    clock: AppClock,
    day: LocalDate,
    today: LocalDate,
    kind: RecordKind?,
    filters: @Composable () -> Unit,
    onDayChange: (LocalDate) -> Unit,
    onOpen: (Record) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val all by remember(records, day) { records.observeDay(day) }.collectAsState(initial = null)
    val shown = all?.ofKind(kind)

    ReviewColumn(onBack, modifier) {
        item(key = "switcher") {
            SoftCard(Modifier.padding(top = Spacing.md)) {
                Box(Modifier.padding(Spacing.sm)) {
                    Switcher(
                        label = monthDayWeekdayText(day),
                        prevLabel = stringResource(R.string.review_prev_day),
                        nextLabel = stringResource(R.string.review_next_day),
                        canGoNext = canGoToNextDay(day, today),
                        onPrev = { onDayChange(day.minusDays(1)) },
                        onNext = { onDayChange(day.plusDays(1)) },
                    )
                }
            }
        }
        item(key = "filters") { filters() }
        when {
            shown == null -> Unit
            shown.isEmpty() -> item(key = "empty") {
                EmptyText(stringResource(R.string.review_day_empty), Modifier.padding(start = Spacing.sm))
            }
            else -> item(key = "records") {
                SoftCard { RecordRows(shown, clock, onOpen, divideFirst = false) }
            }
        }
    }
}

@Composable
internal fun ReviewColumn(
    onBack: () -> Unit,
    modifier: Modifier,
    top: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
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
                art = PageArt.Calendar,
                title = words("记录日历","Journal calendar", "記錄日曆"),
                description = "",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = Spacing.sm),
            )
        }
        if (top != null) item(key = "scale") { top() }
        content()
        item(key = "bottom") { Spacer(Modifier.height(Spacing.xl)) }
    }
}

/** 卡片里的一组记录，细线分隔。 */
@Composable
internal fun RecordRows(list: List<Record>, clock: AppClock, onOpen: (Record) -> Unit, divideFirst: Boolean = true) {
    Column(Modifier.padding(horizontal = Spacing.md)) {
        list.forEachIndexed { index, record ->
            if (index > 0 || divideFirst) Hairline()
            RecordRow(
                record = record,
                time = clockTimeLabel(record.meta.createdAt, clock.zone()),
                // 过去的计划只读，不跳转到「今日计划」
                onClick = if (record is PlanRecord) null else ({ onOpen(record) }),
            )
        }
    }
}

@Composable
private fun KindFilters(selected: RecordKind?, onSelect: (RecordKind?) -> Unit) {
    SoftTabs(
        tabs = listOf(stringResource(R.string.review_all)) + RecordKind.entries.map { stringResource(it.label()) },
        selected = if (selected == null) 0 else selected.ordinal + 1,
        onSelect = { onSelect(if (it == 0) null else RecordKind.entries[it - 1]) },
        modifier = Modifier.padding(vertical = Spacing.xs),
    )
}

@Composable
private fun MonthCalendar(
    month: YearMonth,
    today: LocalDate,
    counts: Map<LocalDate, Int>,
    moods: Map<LocalDate, String>,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
) {
    val weekdays = stringResource(R.string.review_weekdays).split(',')
    Column(Modifier.padding(top = Spacing.sm)) {
        Row(Modifier.fillMaxWidth()) {
            weekdays.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiguangColors.TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        monthGrid(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (date != null) DayCell(date, today, counts[date] ?: 0, moods[date], date == selected, onClick = { onSelect(date) })
                    }
                }
            }
        }
    }
}

/** 一天：日期数字（今天是焦糖色圆底，选中的一天是焦糖色细圈），下面是那天心情的小狗，或有记录时的一个小点。 */
@Composable
private fun DayCell(date: LocalDate, today: LocalDate, count: Int, mood: String?, selected: Boolean, onClick: () -> Unit) {
    val future = date > today
    val isToday = date == today
    val description = if (count > 0) {
        stringResource(R.string.review_day_cell_with_records, date.monthValue, date.dayOfMonth, count)
    } else {
        stringResource(R.string.review_day_cell, date.monthValue, date.dayOfMonth)
    }
    Column(
        modifier = Modifier
            .size(width = 48.dp, height = 50.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = !future, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                this.selected = selected
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isToday) ShiguangColors.Caramel else if (count > 0) ShiguangColors.Wall else ShiguangColors.Card)
                .then(if (selected && !isToday) Modifier.border(1.dp, ShiguangColors.Caramel, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                color = when {
                    isToday -> ShiguangColors.Card
                    future -> ShiguangColors.SandDeep
                    count > 0 -> ShiguangColors.Charcoal
                    else -> ShiguangColors.TextMuted
                },
            )
        }
        Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
            when {
                mood != null -> MoodArt(mood, Modifier.size(width = 30.dp, height = 22.dp))
                count > 0 -> Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(ShiguangColors.Caramel),
                )
            }
        }
    }
}

/**
 * 选中那一天的摘要：左边是这天最后记下的心情小狗（没记心情就是趴着的小狗），
 * 右边是日期、这天写下的第一句和条数；点按进入这一天。没有记录时只安静地说一句。
 */
@Composable
private fun DaySummaryCard(date: LocalDate, dayRecords: List<Record>, mood: String?, onOpen: () -> Unit) {
    val first = dayRecords.firstOrNull()
    SoftCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (first != null) {
                        Modifier.clickable(onClickLabel = stringResource(R.string.review_open_day), role = Role.Button, onClick = onOpen)
                    } else {
                        Modifier
                    },
                )
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(ShiguangColors.Wall)
                    .padding(Spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                if (mood != null) {
                    MoodArt(mood, Modifier.fillMaxSize())
                } else {
                    Image(
                        painter = painterResource(R.drawable.empty_dog),
                        contentDescription = null, // 装饰
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.review_day_cell, date.monthValue, date.dayOfMonth),
                    style = MaterialTheme.typography.titleMedium,
                    color = ShiguangColors.Charcoal,
                )
                Text(
                    first?.let(::summaryOf) ?: stringResource(R.string.review_day_empty),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                    color = if (first != null) ShiguangColors.Umber else ShiguangColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (first != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.review_day_summary_count, dayRecords.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = ShiguangColors.TextMuted,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            stringResource(R.string.review_open_day),
                            style = MaterialTheme.typography.labelMedium,
                            color = ShiguangColors.Caramel,
                        )
                        Chevron(ChevronDirection.Right, size = 10.dp, color = ShiguangColors.Caramel, modifier = Modifier.padding(start = Spacing.xs))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DayHeader(date: LocalDate, count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            monthDayWeekdayText(date),
            style = MaterialTheme.typography.titleMedium,
            color = ShiguangColors.Charcoal,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.review_count, count), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Caramel)
        Chevron(ChevronDirection.Right, size = 12.dp, color = ShiguangColors.TextMuted, modifier = Modifier.padding(start = Spacing.sm))
    }
}
