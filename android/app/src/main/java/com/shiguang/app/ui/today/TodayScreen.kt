package com.shiguang.app.ui.today

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.monthDayWeekdayText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.shiguang.app.R
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Plans
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.CheckMark
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.RecordRow
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.clockTimeLabel
import com.shiguang.app.ui.components.destination
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale


/** 今日总览：当天的计划（可直接勾选）与其余记录的时间线，各占一张卡片。 */
@Composable
fun TodayScreen(
    records: RecordRepository,
    clock: AppClock,
    onOpen: (Destination) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = rememberToday(clock)
    val all by remember(records, today) { records.observeDay(today) }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    Column(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .padding(horizontal = Spacing.md),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
    ) {
        ArtHeader(
            art = PageArt.Cup,
            title = stringResource(R.string.dest_today),
            description = monthDayWeekdayText(today),
            onBack = onBack,
            modifier = Modifier.padding(horizontal = Spacing.sm),
        )
        val list = all ?: return@Column // 首次读取中，不闪现空状态
        val plans = list.filterIsInstance<PlanRecord>().filter { it.type == com.shiguang.app.domain.record.PlanType.Daily }
        val others = list.filterNot { it is PlanRecord }

        SoftCard(Modifier.padding(top = Spacing.sm)) {
            SectionHeader(
                title = stringResource(R.string.today_plans),
                trailing = if (plans.isEmpty()) null else "${plans.count { it.done }} / ${plans.size}",
                onClick = { onOpen(Destination.Plan) },
            )
            Column(Modifier.padding(horizontal = Spacing.md)) {
                if (plans.isEmpty()) {
                    Hairline()
                    EmptyHint(stringResource(R.string.today_plans_none))
                } else {
                    plans.forEach { plan ->
                        Hairline()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CheckMark(
                                checked = plan.done,
                                onCheckedChange = { done ->
                                    val updated = if (done) Plans.complete(plan, clock) else Plans.reopen(plan, clock)
                                    scope.launch { runCatching { records.save(updated) } }
                                },
                                label = plan.text,
                                checkedColor = ShiguangColors.LeafDeep,
                            )
                            Text(
                                plan.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = SerifFamily,
                                    textDecoration = if (plan.done) TextDecoration.LineThrough else null,
                                ),
                                color = if (plan.done) ShiguangColors.TextMuted else ShiguangColors.Umber,
                            )
                        }
                    }
                }
            }
        }

        SoftCard(Modifier.padding(top = Spacing.md)) {
            SectionHeader(title = stringResource(R.string.today_records), trailing = stringResource(R.string.review_count, others.size))
            Column(Modifier.padding(horizontal = Spacing.md)) {
                if (others.isEmpty()) {
                    Hairline()
                    EmptyHint(stringResource(R.string.today_records_none))
                } else {
                    others.forEach { record ->
                        Hairline()
                        RecordRow(record, time = clockTimeLabel(record.meta.createdAt, clock.zone()), onClick = {
                            onOpen(record.kind.destination())
                        })
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.md))
        }
        QuickRecordButton(onOpen, Modifier.padding(vertical = 10.dp), wide = true)
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.md)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Caramel)
        }
        if (onClick != null) {
            Chevron(ChevronDirection.Right, size = 12.dp, color = ShiguangColors.TextMuted, modifier = Modifier.padding(start = Spacing.sm))
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
        color = ShiguangColors.TextMuted,
        modifier = Modifier.padding(vertical = Spacing.md),
    )
}
