package com.shiguang.app.ui.home


import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanType
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.RecordModules
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/** 今天各类记录的数量；跨午夜时随 [rememberToday] 切换到新的一天。 */
@Composable
fun rememberTodayCounts(records: RecordRepository, clock: AppClock): Map<RecordKind, Int> {
    val today = rememberToday(clock)
    val dayRecords by remember(records, today) { records.observeDay(today) }.collectAsState(initial = emptyList())
    return remember(dayRecords) { dayRecords.groupingBy { it.kind }.eachCount() }
}

/** 首页下方的入口区：「今日总览」卡片，列出各模块今天的数量。 */
@Composable
fun HomeEntries(
    todayCounts: Map<RecordKind, Int>,
    onOpen: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    TodayOverviewCard(todayCounts = todayCounts, onOpen = onOpen, enabled = true, modifier = modifier)
}

@Composable
private fun TodayOverviewCard(
    todayCounts: Map<RecordKind, Int>,
    onOpen: (Destination) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 标题行：整体进入今日总览
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(enabled = enabled, role = Role.Button) { onOpen(Destination.Today) }
                .padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.dest_today),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.1f),
                color = ShiguangColors.Charcoal,
            )
            Spacer(Modifier.weight(1f))
            Chevron(ChevronDirection.Right, size = 12.dp, color = ShiguangColors.TextMuted)
        }
        listOf(1,3,4,2).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { i ->
                    val (destination, glyph, kind) = RecordModules[i]
                    SoftCard(Modifier.weight(1f), tint = if (ShiguangColors.isDark) ShiguangColors.Card else androidx.compose.ui.graphics.Color(0xFFF9F1E6)) {
                        ModuleRow(destination, glyph, todayCounts[kind] ?: 0, enabled, onOpen)
                    }
                }
            }
        }
    }
}

/** 一行入口：图标、模块名、今天的数量（时光回顾没有数量）。 */
@Composable
private fun ModuleRow(
    destination: Destination,
    glyph: Glyph,
    count: Int?,
    enabled: Boolean,
    onOpen: (Destination) -> Unit,
) {
    val countState = count?.let { stringResource(R.string.home_count_state, it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button) { onOpen(destination) }
            .semantics { if (countState != null) stateDescription = countState }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(ShiguangColors.Wall),
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(glyph, size = 22.dp, color = when (destination) {
                Destination.Mood -> ShiguangColors.Rust
                Destination.Spark -> androidx.compose.ui.graphics.Color(0xFFC18A3C)
                else -> ShiguangColors.LeafDeep
            })
        }
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(destination.title!!),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
            color = ShiguangColors.Umber,
        )
        if (count != null) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (count > 0) ShiguangColors.Caramel else ShiguangColors.TextMuted,
            )
            Spacer(Modifier.width(Spacing.sm))
        }
        Chevron(ChevronDirection.Right, size = 10.dp, color = ShiguangColors.SandDeep)
    }
}

@Composable
internal fun PlanShortcuts(records: RecordRepository, clock: AppClock, openPlan: (PlanType?) -> Unit) {
    val open = { openPlan(null) }
    val today = rememberToday(clock)
    val entries by remember(records,today) { records.observeDay(today) }.collectAsState(initial = emptyList())
    val plans = entries.filterIsInstance<PlanRecord>().filter { it.type == PlanType.Daily }
    Row(Modifier.fillMaxWidth().clickable(onClick = open).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.dest_plan), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Text(words("今日已完成  ", "Done today  ") + "${plans.count { it.done }} / ", color = ShiguangColors.Caramel)
        Text(plans.size.toString(), Modifier.padding(end = 6.dp), color = ShiguangColors.Caramel)
        Chevron(ChevronDirection.Right, size = 12.dp)
    }
    EqualRows(Modifier.padding(bottom = 10.dp), gap = 6.dp, maxColumns = 4) {
        PlanType.entries.forEach { type ->
            SoftCard(tint = if (ShiguangColors.isDark) ShiguangColors.Card else androidx.compose.ui.graphics.Color(0xFFF8EFE2)) {
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { openPlan(type) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    com.shiguang.app.ui.components.JournalArt(type.ordinal,Modifier.size(58.dp))
                    Text(com.shiguang.app.ui.plan.planName(type), style = if (UiLanguage.english) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = ShiguangColors.Caramel)
                }
            }
        }
    }
    GoalStrip(records, clock, today)
    HomeMessage()
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal fun HomeMessage() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("home_words", android.content.Context.MODE_PRIVATE) }
    val fallback = words("今天，有什么小事值得记住？", "What made today memorable?", "今天，有什麼小事值得記住？")
    var saved by remember { mutableStateOf(prefs.getString("lines", null)) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val visible = remember { BringIntoViewRequester() }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    fun edit() {
        draft = saved.orEmpty()
        editing = true
    }
    fun save() {
        saved = draft.trim().ifEmpty { null }
        prefs.edit().putString("lines", saved).apply()
        editing = false
    }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(visible).background(
        if (ShiguangColors.isDark) ShiguangColors.Wall else androidx.compose.ui.graphics.Color(0xFFF3EDE2),
        androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (editing) {
                LaunchedEffect(Unit) { focus.requestFocus() }
                LaunchedEffect(keyboardHeight) { visible.bringIntoView() }
                Text(words("写给自己", "For you", "寫給自己"), style = MaterialTheme.typography.labelMedium, color = ShiguangColors.Walnut)
                SoftTextField(draft, { draft = it.take(4000) }, fallback, modifier = Modifier.focusRequester(focus),
                    minLines = 2, maxLines = 4, serif = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuietButton(stringResource(R.string.action_cancel), { editing = false }, Modifier.weight(1f))
                    AccentButton(words("保存", "Save", "儲存"), ::save, Modifier.weight(1f))
                }
            } else {
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = ::edit), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(words("写给自己", "For you", "寫給自己"), style = MaterialTheme.typography.labelMedium, color = ShiguangColors.Walnut)
                        Text(saved?.takeIf { it.isNotBlank() } ?: fallback,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.shiguang.app.ui.theme.SerifFamily),
                            color = ShiguangColors.Charcoal)
                    }
                    Text(stringResource(R.string.action_edit), Modifier.padding(start = 12.dp, end = 4.dp),
                        style = MaterialTheme.typography.labelLarge, color = ShiguangColors.Caramel)
                }
            }
        }
    }
}
