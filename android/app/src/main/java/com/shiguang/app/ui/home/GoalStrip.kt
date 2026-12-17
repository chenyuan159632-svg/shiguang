package com.shiguang.app.ui.home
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
import androidx.compose.ui.unit.dp
import com.shiguang.app.domain.record.*
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.*
import com.shiguang.app.ui.theme.ShiguangColors as Ink
import java.time.LocalDate

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.rotate
import com.shiguang.app.ui.plan.PeriodItems

@Composable
internal fun GoalStrip(records: RecordRepository, clock: AppClock, today: LocalDate) {
    val feed by remember(records) { records.observeKind(RecordKind.Plan) }.collectAsState(initial = emptyList())
    val goals = remember(feed, today) { agenda(feed.filterIsInstance<PlanRecord>(), today) }
    if (goals.featured == null && goals.overdue.isEmpty()) return
    val prefs = LocalContext.current.getSharedPreferences("plan_display", 0)
        .takeUnless { System.getProperty(com.shiguang.app.data.db.ShiguangDatabase.TEST_GUARD_PROPERTY) == "true" }
    var open by remember { mutableStateOf(prefs?.getBoolean("expanded", false) == true) }
    val groups = goals.urgent.groupBy { it.endDate }
    fun due(date: LocalDate) = when (date) {
        today -> words("今天","Today")
        today.plusDays(1) -> words("明天","Tomorrow")
        else -> words("后天","In 2 days", "後天")
    }
    val pick = goals.featured
    val name = pick?.text?.let { if (it.length <= 18) it else it.take(18) + "…" }
    val summary = when {
        pick == null -> words("已到期，待安排 · ${goals.overdue.size} 项", "${goals.overdue.size} overdue", "已到期，待安排 · ${goals.overdue.size} 項")
        goals.urgent.size > 1 -> groups.entries.joinToString("  ·  ") { (d,list) -> due(d) + " " + list.size + words(" 项","", " 項") } + words("到期"," due")
        goals.urgent.isNotEmpty() -> name + " · " + due(pick.endDate) + words("截止","")
        else -> {
            val n = pick.endDate.toEpochDay() - today.toEpochDay()
            name + words(" · 还剩 $n 天"," · ${dayCount(n)} left", " · 還剩 $n 天")
        }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(Ink.Leaf.copy(alpha = .09f),
        androidx.compose.foundation.shape.RoundedCornerShape(16.dp))) {
        Row(Modifier.fillMaxWidth().clickable {
            open = !open
            prefs?.edit()?.putBoolean("expanded",open)?.apply()
        }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlyphIcon(Glyph.Review, size = 18.dp, color = Ink.LeafDeep)
            Text(summary, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Ink.LeafDeep)
            Box(Modifier.rotate(if (open) -90f else 90f)) { Chevron(ChevronDirection.Right, size = 12.dp) }
        }
        if (open) {
            val sections = groups.map { (d,plans) -> due(d) + words("截止","") to plans } +
                listOf(words("进行中","Ongoing", "進行中") to goals.ongoing, words("已到期，待安排","Overdue") to goals.overdue)
            sections.filter { it.second.isNotEmpty() }.forEach { (title,list) ->
                key(title) {
                    Text("$title   ${list.size}",Modifier.padding(horizontal = 16.dp,vertical = 6.dp), color = Ink.Caramel,style = MaterialTheme.typography.labelLarge)
                    PeriodItems(list, records, clock, null, null, compact = true)
                }
            }
        }
    }
}
