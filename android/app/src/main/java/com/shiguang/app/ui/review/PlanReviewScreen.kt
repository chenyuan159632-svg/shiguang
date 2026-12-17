package com.shiguang.app.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.shiguang.app.domain.record.*
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.*
import com.shiguang.app.ui.theme.ShiguangColors as Ink
import java.time.LocalDate
import com.shiguang.app.domain.record.Record
import com.shiguang.app.data.attachments.AttachmentStore
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import com.shiguang.app.ui.essay.PhotoThumb

import com.shiguang.app.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import com.shiguang.app.ui.plan.planName
import com.shiguang.app.ui.plan.ProgressBar
import java.time.YearMonth
import java.time.ZoneId

private enum class Scale { Day, Week, Month, Year }

@Composable
fun ReviewScreen(records: RecordRepository, clock: AppClock, onBack: () -> Unit,
                 attachments: AttachmentStore, onRecord: (Record) -> Unit, search: () -> Unit,
                 modifier: Modifier = Modifier, initialDay: LocalDate? = null, onInitialDayUsed: () -> Unit = {}) {
    val today = rememberToday(clock)
    val zone = clock.zone()
    val entries by remember(records) { records.observeAll() }.collectAsState(initial = null)
    var scale by rememberSaveable { mutableStateOf(if (initialDay == null) Scale.Week else Scale.Day) }
    var anchor by rememberSaveable { mutableStateOf(initialDay?.toString()) }
    var history by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { if (initialDay != null) onInitialDayUsed() }
    val day = anchor?.let(LocalDate::parse) ?: today
    val start = when (scale) {
        Scale.Day -> day
        Scale.Week -> weekStart(day)
        Scale.Month -> day.withDayOfMonth(1)
        Scale.Year -> day.withDayOfYear(1)
    }
    fun step(n: Long) = when (scale) {
        Scale.Day -> start.plusDays(n)
        Scale.Week -> start.plusWeeks(n)
        Scale.Month -> start.plusMonths(n)
        Scale.Year -> start.plusYears(n)
    }
    val end = step(1).minusDays(1)
    fun go(d: LocalDate) { anchor = minOf(today,d).toString() }
    fun drill(s: Scale,d: LocalDate) { history += scale.ordinal; scale = s; go(d) }
    val back: () -> Unit = { if (history.isEmpty()) onBack() else { scale = Scale.entries[history.last().digitToInt()]; history = history.dropLast(1) } }
    BackHandler(enabled = history.isNotEmpty(), onBack = back)
    val r = remember(entries,start,end,today,zone) {
        PlanReview(entries.orEmpty().filterIsInstance<PlanRecord>(),start,end,today,zone)
    }
    val life = remember(entries,start,end,today) {
        entries.orEmpty().filter { it !is PlanRecord && it.meta.day in start..minOf(end,today) }
            .sortedWith(compareByDescending<Record> { it.meta.day }.thenByDescending { it.meta.createdAt })
    }
    val moods = life.filterIsInstance<MoodRecord>()
    val moments = life.filter { it !is MoodRecord || it.note.isNotBlank() }
        .sortedByDescending { it is EssayRecord && it.attachments.any(Attachments::isImage) }
    val label = when (scale) {
        Scale.Day -> if (day.year == today.year) monthDayWeekdayText(day) else fullDateText(day)
        Scale.Week -> if (start.year != end.year || start.year != today.year) "$start – $end" else stringResource(R.string.review_week_range,monthDayText(start),monthDayText(end))
        Scale.Month -> monthTitleText(YearMonth.from(day))
        Scale.Year -> day.year.toString() + words("年","")
    }
    val prev = listOf(R.string.review_prev_day,R.string.review_prev_week,R.string.review_prev_month,R.string.review_prev_year)
    val next = listOf(R.string.review_next_day,R.string.review_next_week,R.string.review_next_month,R.string.review_next_year)
    key(scale,start) {
        LazyColumn(modifier.fillMaxSize().background(Ink.Paper).safeDrawingPadding().padding(horizontal = 18.dp),
            contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                ArtHeader(PageArt.Calendar,stringResource(R.string.dest_review),"",back) {
                    if (day != today) QuietButton(words("今天","Today"), { anchor = null })
                    val searchLabel = stringResource(R.string.dest_search)
                    Box(Modifier.size(48.dp).clickable(onClick = search).semantics { contentDescription = searchLabel },
                        contentAlignment = Alignment.Center) { GlyphIcon(Glyph.Search, size = 22.dp, color = Ink.Walnut) }
                }
                Row(Modifier.fillMaxWidth()) {
                    val names = listOf(words("日","Day"),words("周","Week", "週"),words("月","Month"),words("年","Year"))
                    Scale.entries.forEach { s ->
                        val active = scale == s
                        Column(Modifier.weight(1f).clickable { scale = s; history = "" }
                            .semantics { selected = active }.heightIn(min = 48.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(names[s.ordinal], style = MaterialTheme.typography.titleMedium,
                                color = if (active) Ink.LeafDeep else Ink.TextMuted)
                            Spacer(Modifier.padding(top = 6.dp).size(26.dp,3.dp)
                                .background(if (active) Ink.LeafDeep else Ink.Paper,CircleShape))
                        }
                    }
                }
                Hairline()
                val context = androidx.compose.ui.platform.LocalContext.current
                Switcher(label,stringResource(prev[scale.ordinal]),stringResource(next[scale.ordinal]),end < today,
                    { go(step(-1)) }, { go(step(1)) }, MaterialTheme.typography.titleMedium,
                    onLabel = if (scale == Scale.Day) ({
                        android.app.DatePickerDialog(context,{ _, y,m,d -> go(LocalDate.of(y,m+1,d)) },
                            day.year,day.monthValue-1,day.dayOfMonth).apply {
                            datePicker.maxDate = today.atTime(23,59).atZone(zone).toInstant().toEpochMilli()
                        }.show()
                    }) else null)
            }
            if (entries == null) return@LazyColumn
            if (scale == Scale.Day) {
                item {
                    WeekDates(day,today,::go)
                    if (day in r.daily || life.isEmpty() && r.completed.isEmpty()) DailyResult(r.daily[day].orEmpty(),day == today)
                    else Lead(words("这一天的足迹","A day to remember", "這一天的足跡"), life, r)
                }
                items(r.daily[day].orEmpty().sortedByDescending { it.done }) { p -> ResultLine(p,"") }
                val extra = r.completed.filter { it.type != PlanType.Daily }
                if (extra.isNotEmpty()) {
                    item { Section(if (r.daily[day].isNullOrEmpty()) words("当天完成的其他计划","Other plans completed", "當天完成的其他計畫") else if (day == today) words("今天还完成了","Also completed", "今天還完成了") else words("这天还完成了","Also completed", "這天還完成了")) }
                    items(extra) { ResultLine(it,planName(it.type)) }
                }
            } else {
                item {
                    if (scale != Scale.Year) Lead(if (scale == Scale.Week) words("这一周的足迹","Your week", "這一週的足跡") else words("这个月的足迹","Your month", "這個月的足跡"), life,r)
                    when (scale) {
                        Scale.Week -> if (r.daily.isNotEmpty()) WeekPlot(r,today) { drill(Scale.Day,it) }
                            else WeekDates(day,today) { drill(Scale.Day,it) }
                        Scale.Month -> CalendarPlot(r,today,life.map { it.meta.day }.toSet()) { drill(Scale.Day,it) }
                        Scale.Year -> YearPlot(r,today,zone) { drill(Scale.Month,it) }
                        else -> Unit
                    }
                    if (scale == Scale.Month && r.daily.isNotEmpty()) Text(words("有今日计划 ${r.daily.size} 天  ·  全部完成 ${r.perfect} 天",
                        "Days planned: ${r.daily.size} · All done: ${r.perfect}", "有今日計畫 ${r.daily.size} 天  ·  全部完成 ${r.perfect} 天"),
                        Modifier.padding(vertical = 12.dp), color = Ink.TextMuted,style = MaterialTheme.typography.bodyMedium)
                    if (r.completed.isNotEmpty() || r.daily.isNotEmpty()) {
                    Section(when(scale) {
                        Scale.Week -> words("本周完成","Completed this week", "本週完成")
                        Scale.Month -> words("本月完成","Completed this month")
                        else -> words("全年完成","Completed this year")
                    })
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        PlanType.entries.forEach { type ->
                            if (type.ordinal > 0) Spacer(Modifier.padding(top=9.dp).size(1.dp,27.dp).background(Ink.Line))
                            Column(Modifier.weight(1f),horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(r.completed.count { it.type == type }.toString(),style = MaterialTheme.typography.headlineSmall,color = Ink.LeafDeep)
                                Text(planName(type),style = MaterialTheme.typography.labelMedium,textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                }
                val order = when(scale) {
                    Scale.Week -> listOf(PlanType.Weekly,PlanType.Monthly,PlanType.Custom)
                    Scale.Month -> listOf(PlanType.Monthly,PlanType.Custom,PlanType.Weekly)
                    else -> listOf(PlanType.Custom,PlanType.Monthly,PlanType.Weekly)
                }
                if (scale == Scale.Week) {
                    items(r.completed.filter { it.type != PlanType.Daily }) { plan ->
                        Hairline()
                        ResultLine(plan,planName(plan.type))
                    }
                    if (moods.isNotEmpty()) item {
                        var show by rememberSaveable { mutableStateOf(false) }
                        val main = moods.groupingBy { it.mood }.eachCount().maxBy { it.value }.key
                        Hairline()
                        Row(Modifier.fillMaxWidth().clickable { show = !show }.padding(vertical=10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),verticalAlignment = Alignment.CenterVertically) {
                            MoodArt(main,Modifier.size(42.dp))
                            Text(words("这周的心情","This week's mood", "這週的心情"),style=MaterialTheme.typography.titleSmall)
                            Text(presetLabel(main),Modifier.weight(1f),color=Ink.LeafDeep)
                            Text(if (show) "−" else "›",style=MaterialTheme.typography.titleLarge)
                        }
                        if (show) {
                            Text(words("心情足迹","Mood trail", "心情足跡"),style=MaterialTheme.typography.labelMedium)
                            MoodCurve(weekMoods(moods,start),stringResource(R.string.review_weekdays).split(","),today)
                        }
                    }
                } else order.forEach { type ->
                    val list = r.completed.filter { it.type == type }
                    if (list.isNotEmpty()) item {
                        val milestone = scale == Scale.Year && type == PlanType.Custom
                        ResultGroup(if (milestone) words("值得纪念的时刻","Milestones", "值得紀念的時刻") else planName(type),
                            list, milestone || scale == Scale.Week || scale == Scale.Month && type == PlanType.Monthly) {
                            monthDayText(it.doneAt!!.atZone(zone).toLocalDate())
                        }
                    }
                }
                val carry = when(scale) {
                    Scale.Week -> r.crossing(PlanType.Weekly)
                    Scale.Month -> r.crossing(PlanType.Monthly) + r.crossing(PlanType.Weekly)
                    else -> r.crossing(PlanType.Custom)
                }
                if (carry.isNotEmpty()) item {
                    ResultGroup(words("仍在路上","Carried forward"),carry,true, completed = false) {
                        val left = it.endDate.toEpochDay() - minOf(end,today).toEpochDay()
                        if (end < today) words("当时还剩 $left 天","${dayCount(left)} left then", "當時還剩 $left 天") else words("还剩 $left 天","${dayCount(left)} left", "還剩 $left 天")
                    }
                }
                if (r.missed.isNotEmpty()) item {
                    ResultGroup(words("到期时未完成","Past deadline", "到期時未完成"),r.missed,false, completed = false) {
                        val date = it.doneAt?.atZone(zone)?.toLocalDate()
                        if (date == null) monthDayText(it.endDate) + words("到期"," due")
                        else words("已于 $date 完成","Done $date", "已於 $date 完成")
                    }
                }
            }
            if (scale != Scale.Week && moods.isNotEmpty()) item {
                Section(words("心情足迹","Mood trail", "心情足跡"))
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    moods.groupBy { it.mood }.entries.sortedByDescending { it.value.size }.take(5).forEach { (name,list) ->
                        Column(Modifier.weight(1f).clickable { onRecord(list.first()) },horizontalAlignment = Alignment.CenterHorizontally) {
                            MoodArt(name,Modifier.size(46.dp))
                            Text(presetLabel(name),style = MaterialTheme.typography.labelMedium,maxLines = 1,overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (moments.isNotEmpty()) {
                item { Section(words("值得记住的瞬间","Moments to remember", "值得記住的瞬間")) }
                items(moments.take(if (scale == Scale.Day) 4 else 2)) { moment ->
                    MemoryLine(moment,attachments) { onRecord(moment) }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Hairline()
    Text(title,Modifier.padding(top = 14.dp),style = MaterialTheme.typography.titleMedium,color = Ink.Umber)
}

@Composable
private fun ResultGroup(title: String, plans: List<PlanRecord>, default: Boolean, completed: Boolean = true, label: (PlanRecord) -> String) {
    var expanded by rememberSaveable(title) { mutableStateOf(default) }
    Hairline()
    Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 12.dp)) {
        Text(title,Modifier.weight(1f),style = MaterialTheme.typography.titleMedium)
        Text(plans.size.toString() + if (expanded) "   −" else "   ＋",color = Ink.Caramel)
    }
    if (expanded) plans.forEach { ResultLine(it,label(it),completed) }
}

@Composable
private fun ResultLine(p: PlanRecord, label: String, check: Boolean = p.done) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).border(1.4.dp,if (check) Ink.LeafDeep else Ink.SandDeep,CircleShape),
            contentAlignment = Alignment.Center) {
            if (check) Text("✓",style=MaterialTheme.typography.labelMedium,color=Ink.LeafDeep)
        }
        Spacer(Modifier.width(10.dp))
        Text(p.text,Modifier.weight(1f).padding(end = 8.dp),style = MaterialTheme.typography.bodyLarge)
        if (label.isNotEmpty()) Text(label,Modifier.widthIn(max = 142.dp),color = Ink.TextMuted,style = MaterialTheme.typography.labelMedium)
    }
}

private fun weekday(i: Int) = words("一二三四五六日"[i].toString(),listOf("M","T","W","T","F","S","S")[i])

@Composable
private fun WeekDates(day: LocalDate,today: LocalDate,go: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        repeat(7) { i ->
            val d = weekStart(day).plusDays(i.toLong())
            Column(Modifier.weight(1f).clickable(enabled = d <= today) { go(d) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(weekday(i),style = MaterialTheme.typography.labelMedium,color = Ink.TextMuted)
                Box(Modifier.padding(top = 6.dp).size(34.dp).background(if (d == day) Ink.LeafDeep else Ink.Paper,CircleShape),contentAlignment = Alignment.Center) {
                    Text(d.dayOfMonth.toString(),color = when { d == day -> Ink.Paper; d > today -> Ink.LineStrong; else -> Ink.Charcoal })
                }
            }
        }
    }
}

@Composable
private fun DailyResult(list: List<PlanRecord>,today: Boolean) {
    val n = list.count { it.done }
    val perfect = n > 0 && n == list.size
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp),horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (perfect || list.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (perfect) Text("✧  ✦",color = Ink.Caramel)
                Image(painterResource(if (perfect) R.drawable.mood_happy else R.drawable.empty_dog),null,Modifier.size(100.dp))
                if (perfect) Text("✦  ✧",color = Ink.Caramel)
            }
        }
        val title = when {
            list.isEmpty() -> words("当天未安排今日计划","No plans for this day", "當天未安排今日計畫")
            perfect -> words(if (today) "今日计划全部完成啦！" else "这一天的计划全完成了！","All daily plans complete!",
                if (today) "今日計畫全部完成啦！" else "這一天的計畫全完成了！")
            else -> words("已完成 $n / ${list.size} 项","$n of ${list.size} done", "已完成 $n / ${list.size} 項")
        }
        Text(title,style = MaterialTheme.typography.titleLarge)
        if (list.isNotEmpty()) {
            val rate = n.toFloat() / list.size
            ProgressBar(rate)
            Text((if (perfect) "$n / $n   ·   " else "") + "${(rate*100).toInt()}%",color = Ink.LeafDeep)
        }
        Text(when {
            perfect -> words("认真生活的你，真棒。","A day well spent.", "認真生活的你，真棒。")
            list.isEmpty() -> words("偶尔慢下来，也是一种生活。","A little room to breathe.", "偶爾慢下來，也是一種生活。")
            n == 0 -> words("慢慢来，按自己的节奏走。","Take it at your pace.", "慢慢來，按自己的節奏走。")
            else -> words("每一点进步，都值得肯定。","Every step counts.", "每一點進步，都值得肯定。")
        },color = Ink.TextMuted,style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WeekPlot(r: PlanReview,today: LocalDate,open: (LocalDate) -> Unit) {
    Hairline()
    Text(words("每日计划","Daily plans", "每日計畫"),Modifier.padding(top=10.dp),style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        repeat(7) { i ->
            val d = r.start.plusDays(i.toLong())
            val list = r.daily[d].orEmpty()
            val rate = list.count { it.done }.toFloat()/list.size.coerceAtLeast(1)
            Column(Modifier.weight(1f).clickable(enabled = d <= today) { open(d) },
                horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (list.isEmpty()) "—" else "${(rate*100).toInt()}%",style = MaterialTheme.typography.labelSmall,color = Ink.TextMuted)
                Box(Modifier.fillMaxWidth(.72f).height(80.dp),contentAlignment = Alignment.BottomCenter) {
                    if (list.isNotEmpty()) Box(Modifier.fillMaxWidth().fillMaxHeight(rate).background(
                        when { rate == 1f -> Ink.Leaf
                               rate >= .7f -> Ink.Leaf.copy(alpha=.55f)
                               else -> Color(0xFFE4C6A1) }, RoundedCornerShape(9.dp)))
                }
                Text(weekday(i))
            }
        }
    }
}

@Composable
private fun CalendarPlot(r: PlanReview,today: LocalDate,days: Set<LocalDate>,open: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        repeat(7) { Text(weekday(it),Modifier.weight(1f),textAlign = TextAlign.Center,color = Ink.TextMuted) }
    }
    val base = weekStart(r.start)
    for (week in 0..((r.end.toEpochDay()-base.toEpochDay())/7).toInt()) {
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { i ->
                val d = base.plusDays(week*7L+i)
                if (d !in r.start..r.end) Spacer(Modifier.weight(1f))
                else {
                    val plans = r.daily[d].orEmpty()
                    val fill = when {
                        plans.isEmpty() -> Ink.Paper
                        plans.all { it.done } -> Ink.LeafDeep
                        plans.any { it.done } -> Ink.Leaf.copy(alpha = .27f)
                        else -> Ink.WoodEdge.copy(alpha = .38f)
                    }
                    val date = monthDayText(d)
                    Box(Modifier.weight(1f).height(46.dp).clickable(enabled = d <= today) { open(d) }
                        .semantics { contentDescription = date },contentAlignment = Alignment.Center) {
                        if (d in days) Spacer(Modifier.align(Alignment.BottomCenter).size(5.dp).background(Ink.Caramel,CircleShape))
                        Box(Modifier.size(35.dp).background(fill,CircleShape)
                            .then(if (d == today) Modifier.border(1.dp,Ink.Caramel,CircleShape) else Modifier),
                            contentAlignment = Alignment.Center) {
                            Text(d.dayOfMonth.toString(),color = when { d > today -> Ink.LineStrong; fill == Ink.LeafDeep -> Ink.Paper; else -> Ink.Charcoal })
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(Ink.LeafDeep to words("全部完成","All"),Ink.Leaf.copy(alpha=.27f) to words("部分完成","Some"),
            Ink.WoodEdge.copy(alpha=.38f) to words("未完成","None")).forEach { (color,name) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(10.dp).background(color,CircleShape))
                Text(name,Modifier.padding(start = 5.dp),style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun YearPlot(r: PlanReview,today: LocalDate,zone: ZoneId,open: (LocalDate) -> Unit) {
    Image(
        painterResource(R.drawable.year_walk), null,
        Modifier.fillMaxWidth().padding(bottom = 12.dp).aspectRatio(3f).clip(RoundedCornerShape(16.dp)),
        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
    )
    Text(words("这一年，一路走来","Your year", "這一年，一路走來"),style = MaterialTheme.typography.titleLarge)
    Text(words("你在 ${r.daily.size} 天里安排了计划，有 ${r.perfect} 天全部完成。",
        "Days planned: ${r.daily.size} · Days with all tasks done: ${r.perfect}", "你在 ${r.daily.size} 天裡安排了計畫，有 ${r.perfect} 天全部完成。"),Modifier.padding(vertical = 10.dp),color = Ink.TextMuted)
    val counts = r.completed.filter { it.type == PlanType.Daily }.groupingBy { it.doneAt!!.atZone(zone).monthValue }.eachCount()
    val max = counts.values.maxOrNull() ?: 1
    if (counts.isEmpty()) return
    Text(words("每月完成的今日计划","Daily tasks completed by month", "每月完成的今日計畫"),style = MaterialTheme.typography.labelLarge)
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        for (i in 1..12) {
            val month = r.start.withMonth(i)
            val n = counts[i] ?: 0
            val name = monthShortText(YearMonth.from(month))
            Column(Modifier.weight(1f).clickable(enabled = month <= today) { open(month) }
                .semantics { contentDescription = "$name · $n" },horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(14.dp,76.dp),contentAlignment = Alignment.BottomCenter) {
                    if (n > 0) Box(Modifier.fillMaxWidth().fillMaxHeight(n.toFloat()/max).background(Ink.Leaf,CircleShape))
                }
                Text(i.toString(),Modifier.padding(top = 6.dp),style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Lead(title: String,life: List<Record>,r: PlanReview) {
    val days = life.map { it.meta.day }.distinct().size
    val mood = life.filterIsInstance<MoodRecord>().groupingBy { it.mood }.eachCount().maxByOrNull { it.value }?.key
    val success = r.perfect > 0
    val text = when {
        success && r.end == r.start.plusDays(6) -> words("这一周，过得很踏实。","A week well spent.", "這一週，過得很踏實。")
        days > 0 -> words("记录了 $days 天","${dayCount(days)} recorded", "記錄了 $days 天") +
            (mood?.let { words(" · 最常感到 "," · ") + presetLabel(it) } ?: "")
        r.completed.isNotEmpty() -> words("有些心愿，已经实现了。","A little closer to your goals.", "有些心願，已經實現了。")
        else -> words("慢慢来，留一点时间给自己。","Take a moment for yourself.", "慢慢來，留一點時間給自己。")
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)
        .background(Color.Transparent,RoundedCornerShape(16.dp))
        .padding(start=12.dp,end=6.dp,top=6.dp,bottom=6.dp),verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (success) words("有 ${r.perfect} 天，计划全部完成","All tasks done on ${dayCount(r.perfect)}", "有 ${r.perfect} 天，計畫全部完成") else title,
                style=MaterialTheme.typography.titleMedium,color=Ink.Charcoal)
            Text(text,style=MaterialTheme.typography.bodySmall,color=Ink.Walnut)
        }
        JournalArt(if (success || r.completed.isNotEmpty()) 4 else 5,Modifier.size(72.dp))
    }
}

@Composable
private fun MemoryLine(record: Record,store: AttachmentStore,open: () -> Unit) {
    val photo = (record as? EssayRecord)?.attachments?.firstOrNull(Attachments::isImage)
    Row(Modifier.fillMaxWidth().clickable(onClick=open).padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),verticalAlignment = Alignment.CenterVertically) {
        if (photo != null) PhotoThumb(store.file(photo),0,open,size = 72.dp)
        else if (record is MoodRecord) MoodArt(record.mood,Modifier.size(56.dp))
        else Image(painterResource(if (record is SparkRecord) R.drawable.spark_laptop else R.drawable.spark_book),null,Modifier.size(62.dp))
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(summaryOf(record),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyLarge)
            Text(monthDayText(record.meta.day)+" · "+stringResource(record.kind.label()),style=MaterialTheme.typography.labelMedium,color=Ink.TextMuted)
        }
        Chevron(ChevronDirection.Right,size=12.dp)
    }
}
