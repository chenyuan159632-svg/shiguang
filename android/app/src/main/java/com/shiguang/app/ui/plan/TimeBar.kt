package com.shiguang.app.ui.plan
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

import java.time.ZoneId

@Composable
internal fun TimeBar(plan: PlanRecord, day: LocalDate, zone: ZoneId) {
    val left = plan.endDate.toEpochDay() - day.toEpochDay()
    val until = plan.startDate.toEpochDay() - day.toEpochDay()
    val percent = plan.elapsedPercent(day)
    val done = plan.doneAt?.atZone(zone)?.toLocalDate()
    val caption = MaterialTheme.typography.labelMedium
    when {
        done != null -> {
            val early = plan.endDate.toEpochDay() - done.toEpochDay()
            Text(if (early > 0) words("提前 $early 天完成","Done ${dayCount(early)} early") else words("已完成 · $done","Done · $done"),
                style = caption, color = Ink.LeafDeep)
        }
        plan.status == PlanStatus.Abandoned -> Text(words("已结束","Ended", "已結束"),style = caption)
        until > 0 -> Text(words("$until 天后开始","Starts in ${dayCount(until)}", "$until 天后開始"),style = caption, color = Ink.TextMuted)
        else -> {
            ProgressBar(percent / 100f, tint = when {
                left < 0 -> Ink.TextMuted
                percent >= 80 -> Ink.WoodEdge
                else -> Ink.Leaf
            })
            Row(Modifier.fillMaxWidth()) {
                Text(words("时间已过 $percent%", "$percent% elapsed", "時間已過 $percent%"), Modifier.weight(1f), style = caption, color = Ink.TextMuted)
                Text(when {
                    left < 0 -> words("已到期","Overdue")
                    left == 0L -> words("今天截止","Due today")
                    else -> words("剩余 $left 天","${dayCount(left)} left", "剩餘 $left 天")
                }, style = caption, color = Ink.Caramel)
            }
        }
    }
}
