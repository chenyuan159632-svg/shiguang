package com.shiguang.app.ui.plan
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.ui.theme.*
import com.shiguang.app.ui.components.*
import com.shiguang.app.domain.record.*
import com.shiguang.app.domain.time.AppClock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

@Composable
internal fun planName(type: PlanType) = stringResource(when (type) {
    PlanType.Daily -> R.string.plan_type_daily
    PlanType.Weekly -> R.string.plan_type_weekly
    PlanType.Monthly -> R.string.plan_type_monthly
    PlanType.Custom -> R.string.plan_type_custom
})

@Composable
internal fun PlanDates(start: LocalDate, end: LocalDate, earliest: LocalDate, earliestEnd: LocalDate, close: () -> Unit, single: Boolean = false, choose: (LocalDate, LocalDate) -> Unit) {
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(start).toString()) }
    val month = YearMonth.parse(monthText)
    var a by rememberSaveable { mutableStateOf(start.toEpochDay()) }
    var b by rememberSaveable { mutableStateOf<Long?>(end.toEpochDay()) }
    val last = b ?: a
    val valid = a >= earliest.toEpochDay() && last >= maxOf(a, earliestEnd.toEpochDay())
    val firstDate = LocalDate.ofEpochDay(a)
    val lastDate = LocalDate.ofEpochDay(last)
    NotebookPage(words("选择日期", "Select dates", "選擇日期"), close) {
        Text(if (single) words("选择新的截止日期","Select a new deadline", "選擇新的截止日期") else if (b != null) words("选择开始日期，最早为 $earliest", "Start on or after $earliest", "選擇開始日期，最早為 $earliest")
            else words("选择结束日期，最早为 ${maxOf(earliestEnd, firstDate)}", "End on or after ${maxOf(earliestEnd, firstDate)}", "選擇結束日期，最早為 ${maxOf(earliestEnd, firstDate)}"),
            color = ShiguangColors.TextMuted)
        SoftCard(Modifier.fillMaxWidth(), tint = ShiguangColors.Wall) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                (if (single) listOf(lastDate) else listOf(firstDate, lastDate)).forEachIndexed { i, d ->
                    if (i == 1) Text(" →  ", color = ShiguangColors.Caramel)
                    Column(Modifier.weight(1f)) {
                        Text(if (i == 0 && !single) words("开始日期","Start", "開始日期") else words("结束日期","End", "結束日期"), style = MaterialTheme.typography.labelMedium)
                        Text(d.toString(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        SoftCard {
            Switcher(monthTitleText(month), stringResource(R.string.review_prev_month), stringResource(R.string.review_next_month),
                true, { if (month > YearMonth.from(earliest)) monthText = month.minusMonths(1).toString() }, { monthText = month.plusMonths(1).toString() })
            Row { words("一二三四五六日","MTWTFSS").forEach { Box(Modifier.weight(1f).height(32.dp), contentAlignment = Alignment.Center) { Text(it.toString(), color = ShiguangColors.TextMuted) } } }
            val offset = month.atDay(1).dayOfWeek.value - 1
            repeat((offset + month.lengthOfMonth() + 6) / 7) { row ->
                Row {
                    repeat(7) { col ->
                        val day = row * 7 + col - offset + 1
                        if (day !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f)) else {
                            val n = month.atDay(day).toEpochDay()
                            val enabled = n >= earliest.toEpochDay() && (b != null || n >= maxOf(a, earliestEnd.toEpochDay()))
                            val edge = n == a || n == last
                            Box(Modifier.weight(1f).height(46.dp).padding(vertical = 3.dp)
                                .background(if (edge) ShiguangColors.Caramel else if (n in a..last) ShiguangColors.Wall else ShiguangColors.Card, RoundedCornerShape(if (edge) 12.dp else 0.dp))
                                .clickable(enabled = enabled) { if (single) { a = n; b = n } else if (b != null) { a = n; b = null } else b = n }, contentAlignment = Alignment.Center) {
                                Text(day.toString(), color = if (edge) ShiguangColors.Paper else if (!enabled) ShiguangColors.SandDeep else ShiguangColors.Umber)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (!single) ActionGroup {
            QuietButton(words("重选","Reset", "重選"), { a = earliest.toEpochDay(); b = earliestEnd.toEpochDay(); monthText = YearMonth.from(earliest).toString() }, compact = true)
            QuietButton(words("未来 7 天", "7 days", "未來 7 天"), { b = a + 6 }, enabled = a + 6 >= earliestEnd.toEpochDay(), compact = true)
            QuietButton(words("未来 30 天", "30 days", "未來 30 天"), { b = a + 29 }, enabled = a + 29 >= earliestEnd.toEpochDay(), compact = true)
            QuietButton(words("至月末", "Month end"), { b = YearMonth.from(firstDate).atEndOfMonth().toEpochDay() }, enabled = YearMonth.from(firstDate).atEndOfMonth() >= earliestEnd, compact = true)
        }
        AccentButton(if (single) words("确认延期","Confirm", "確認延期") else words("确认日期   ·   共 ${last-a+1} 天", "Confirm · ${dayCount(last-a+1)}", "確認日期   ·   共 ${last-a+1} 天"),
            { if (valid) choose(firstDate, lastDate) }, Modifier.fillMaxWidth(), enabled = valid)
        Spacer(Modifier.height(16.dp))
    }
}

internal fun List<PlanRecord>.forPeriod(type: PlanType, start: LocalDate, until: LocalDate) =
    filter { it.type == type && it.startDate < until && it.endDate >= start }
