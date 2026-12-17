package com.shiguang.app.ui.review

import com.shiguang.app.ui.components.presetLabel
import com.shiguang.app.ui.components.monthShortText
import com.shiguang.app.ui.components.monthDayText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import com.shiguang.app.ui.components.EqualRows
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.MoodArt
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.label
import com.shiguang.app.ui.components.Switcher
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale


/** 周视图：横幅与一句话、本周心情曲线、关键词、各类条数，下面是这一周的记录。 */
@Composable
internal fun WeekView(
    records: RecordRepository,
    clock: AppClock,
    start: LocalDate,
    today: LocalDate,
    scaleTabs: @Composable () -> Unit,
    onWeekChange: (LocalDate) -> Unit,
    onDayOpen: (LocalDate) -> Unit,
    onOpen: (Record) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val all by remember(records, start) { records.observeRange(start, start.plusDays(7)) }.collectAsState(initial = null)
    val weekdays = stringResource(R.string.review_weekdays).split(',')

    ReviewColumn(onBack, modifier, top = scaleTabs) {
        item(key = "week-switcher") {
            SoftCard(Modifier.padding(top = Spacing.sm)) {
                Box(Modifier.padding(Spacing.sm)) {
                    Switcher(
                        label = stringResource(R.string.review_week_range, monthDayText(start), monthDayText(start.plusDays(6))),
                        prevLabel = stringResource(R.string.review_prev_week),
                        nextLabel = stringResource(R.string.review_next_week),
                        canGoNext = canGoToNextWeek(start, today),
                        onPrev = { onWeekChange(start.minusWeeks(1)) },
                        onNext = { onWeekChange(start.plusWeeks(1)) },
                    )
                }
            }
        }
        item(key = "week-banner") { WeekBanner() }
        val list = all
        if (list != null) {
            item(key = "week-moods") {
                StatCard(stringResource(R.string.review_week_moods)) {
                    val moods = weekMoods(list, start)
                    if (moods.all { it.second == null }) {
                        QuietLine(stringResource(R.string.review_week_moods_empty))
                    } else {
                        MoodCurve(moods, weekdays, today)
                    }
                }
            }
            item(key = "week-keywords") {
                StatCard(stringResource(R.string.review_keywords)) {
                    val words = keywords(list)
                    if (words.isEmpty()) QuietLine(stringResource(R.string.review_keywords_empty)) else KeywordChips(words)
                }
            }
            item(key = "week-stats") {
                StatCard(stringResource(R.string.review_stats)) { KindCounts(countsByKind(list)) }
            }
            groupByDay(list).forEach { (date, dayRecords) ->
                item(key = "week-day-$date") {
                    SoftCard {
                        DayHeader(date, dayRecords.size, onClick = { onDayOpen(date) })
                        RecordRows(dayRecords, clock, onOpen)
                    }
                }
            }
        }
    }
}

/** 年视图：这一年的条数，十二个月各一格（条数与记得最多的心情），点一格进入那个月。 */
@Composable
internal fun YearView(
    records: RecordRepository,
    year: Int,
    today: LocalDate,
    scaleTabs: @Composable () -> Unit,
    onYearChange: (Int) -> Unit,
    onMonthOpen: (YearMonth) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val all by remember(records, year) {
        records.observeRange(LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1))
    }.collectAsState(initial = null)

    ReviewColumn(onBack, modifier, top = scaleTabs) {
        item(key = "year-switcher") {
            SoftCard(Modifier.padding(top = Spacing.sm)) {
                Box(Modifier.padding(Spacing.sm)) {
                    Switcher(
                        label = stringResource(R.string.review_year, year),
                        prevLabel = stringResource(R.string.review_prev_year),
                        nextLabel = stringResource(R.string.review_next_year),
                        canGoNext = canGoToNextYear(year, today),
                        onPrev = { onYearChange(year - 1) },
                        onNext = { onYearChange(year + 1) },
                    )
                }
            }
        }
        val list = all
        if (list != null) {
            item(key = "year-stats") {
                StatCard(stringResource(R.string.review_year_stats, list.size)) { KindCounts(countsByKind(list)) }
            }
            yearSummary(list, year).chunked(3).forEachIndexed { row, months ->
                item(key = "year-row-$row") {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        months.forEach { summary ->
                            MonthTile(
                                summary = summary,
                                future = summary.month > YearMonth.from(today),
                                onClick = { onMonthOpen(summary.month) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 窗边小狗的横幅，下面一句安静的话。 */
@Composable
private fun WeekBanner() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painter = painterResource(R.drawable.review_banner),
            contentDescription = null, // 装饰
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(Radius.lg)),
        )
        Text(
            stringResource(R.string.review_week_quote),
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SerifFamily),
            color = ShiguangColors.Walnut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
        )
    }
}

/** 统计卡片：标题加内容。 */
@Composable
private fun StatCard(title: String, content: @Composable () -> Unit) {
    SoftCard {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal)
            content()
        }
    }
}

@Composable
private fun QuietLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily), color = ShiguangColors.TextMuted)
}

/**
 * 心情曲线：一周七天，记过心情的日子画一只对应的小狗，高低按 [moodLevel]，相邻的小狗用一条线连起来。
 * 读屏读出每天的心情。
 */
@Composable
internal fun MoodCurve(moods: List<Pair<LocalDate, String?>>, weekdays: List<String>, today: LocalDate) {
    val weekdayFormat = stringResource(R.string.review_weekday)
    fun weekdayLabel(day: String) = weekdayFormat.format(day)
    val listSeparator = stringResource(R.string.list_separator)
    val description = moods.mapIndexedNotNull { i, (_, mood) -> mood?.let { "${weekdayLabel(weekdays[i])} ${presetLabel(it)}" } }.joinToString(listSeparator)
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(76.dp),
        ) {
            val column = maxWidth / 7
            val dog = 34.dp
            val top = dog / 2
            val span = maxHeight - dog
            fun yOf(level: Int) = top + span * ((5 - level) / 4f)
            val points = moods.mapIndexedNotNull { i, (_, mood) -> mood?.let { Triple(i, it, yOf(moodLevel(it))) } }
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                points.zipWithNext().forEach { (a, b) ->
                    drawLine(
                        ShiguangColors.Leaf.copy(alpha = 0.65f),
                        Offset((column * (a.first + 0.5f)).toPx(), a.third.toPx()),
                        Offset((column * (b.first + 0.5f)).toPx(), b.third.toPx()),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
            points.forEach { (i, mood, y) ->
                MoodArt(
                    mood,
                    Modifier
                        .offset(x = column * (i + 0.5f) - dog / 2, y = y - dog / 2)
                        .size(dog),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            moods.forEachIndexed { i, (date, _) ->
                Text(
                    weekdayLabel(weekdays[i]),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (date == today) ShiguangColors.Caramel else ShiguangColors.TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun KeywordChips(words: List<String>) {
    EqualRows(gap = Spacing.sm) {
        words.forEach {
            Text(
                presetLabel(it), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = ShiguangColors.Caramel,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ShiguangColors.Wall)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            )
        }
    }
}

/** 五类记录各一列：条数、类型名，下面一根按比例的小柱。 */
@Composable
private fun KindCounts(counts: List<Pair<RecordKind, Int>>) {
    val max = counts.maxOf { it.second }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        counts.forEach { (kind, n) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(n.toString(), style = MaterialTheme.typography.titleLarge.copy(fontFamily = SerifFamily), color = ShiguangColors.Umber)
                Text(stringResource(kind.label()), style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
                Spacer(Modifier.height(Spacing.xs))
                Box(
                    Modifier
                        .size(width = 14.dp, height = (4 + 32 * n / max).dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (n > 0) ShiguangColors.Caramel.copy(alpha = 0.7f) else ShiguangColors.Wall),
                )
            }
        }
    }
}

/** 一个月：月份、记得最多的心情小狗、条数；未来的月份变淡、不可点。 */
@Composable
private fun MonthTile(summary: MonthSummary, future: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SoftCard(modifier.alpha(if (future) 0.45f else 1f)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !future, role = Role.Button, onClick = onClick)
                .padding(vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                monthShortText(summary.month),
                style = MaterialTheme.typography.titleSmall,
                color = ShiguangColors.Charcoal,
            )
            Box(Modifier.size(width = 52.dp, height = 40.dp), contentAlignment = Alignment.Center) {
                if (summary.topMood != null) MoodArt(summary.topMood, Modifier.fillMaxSize())
            }
            Text(
                if (summary.count > 0) stringResource(R.string.review_count, summary.count) else "—",
                style = MaterialTheme.typography.labelMedium,
                color = if (summary.count > 0) ShiguangColors.Caramel else ShiguangColors.TextMuted,
            )
        }
    }
}
