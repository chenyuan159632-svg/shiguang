package com.shiguang.app.ui.plan

import com.shiguang.app.domain.time.today
import com.shiguang.app.ui.components.*
import com.shiguang.app.domain.record.PlanType
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Plans
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.touched
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.CheckMark
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Feedback
import com.shiguang.app.ui.components.FeedbackLine
import com.shiguang.app.ui.components.FeedbackState
import com.shiguang.app.ui.components.FeedbackTexts
import com.shiguang.app.ui.components.FocusRecordEffect
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.PageArtIcon
import com.shiguang.app.ui.components.PlusButton
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTabs
import com.shiguang.app.ui.components.SoftTextField
import com.shiguang.app.ui.components.Switcher
import com.shiguang.app.ui.components.dayLabel
import com.shiguang.app.ui.components.monthDayWeekdayText
import com.shiguang.app.ui.components.rememberFeedbackState
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** 「我的计划」顶部的四个入口。名称会存进页面状态。 */
internal enum class PlanTab { Today, Week, Month, LongTerm, New }

/**
 * 我的计划：顶部是紧凑的页头与「今日 / 周计划 / 月计划 / 新建」四个入口。
 * 「今日」就是原来的今日计划（添加、勾选、删除可撤销、之前没完成的可挪到今天），多了按天翻看；
 */
@Composable
fun PlanScreen(
    records: RecordRepository,
    clock: AppClock,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    focusId: String? = null,
    onFocused: () -> Unit = {},
    initialType: PlanType? = PlanType.Daily,
) {
    val today = rememberToday(clock)
    var tab by rememberSaveable { mutableStateOf(initialType?.let { PlanTab.entries[it.ordinal] } ?: PlanTab.New) }
    // 不存日期时就是「今天」：过了零点自动跟着变
    var dayText by rememberSaveable { mutableStateOf<String?>(null) }
    val day = dayText?.let(LocalDate::parse) ?: today
    var weekText by rememberSaveable { mutableStateOf<String?>(null) }
    val weekStart = weekText?.let(LocalDate::parse) ?: weekStartOf(today)
    var monthText by rememberSaveable { mutableStateOf<String?>(null) }
    val month = monthText?.let(YearMonth::parse) ?: YearMonth.from(today)
    // ⋯ 菜单里的两种查看方式：只改变今日这一页怎么排，不改动记录
    var hideDone by rememberSaveable { mutableStateOf(false) }
    var doneLast by rememberSaveable { mutableStateOf(false) }
    // 右下角 ＋ 或「新建 → 今日计划」发出的「想添一件」，由今日页接住
    var wantsAdd by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    val feedback = rememberFeedbackState()

    var newType by rememberSaveable { mutableStateOf<PlanType?>(null) }
    var focusPlan by rememberSaveable { mutableStateOf<String?>(null) }
    var dailyFocus by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        val plan = records.get(id) as? PlanRecord ?: run { onFocused(); return@LaunchedEffect }
        when (plan.type) {
            PlanType.Daily -> { dayText = plan.meta.day.takeUnless { it == today }?.toString(); dailyFocus = id; tab = PlanTab.Today }
            PlanType.Weekly -> { weekText = weekStartOf(plan.meta.day).toString(); tab = PlanTab.Week }
            PlanType.Monthly -> { monthText = YearMonth.from(plan.meta.day).toString(); tab = PlanTab.Month }
            PlanType.Custom -> { newType = null; tab = PlanTab.LongTerm }
        }
        if (plan.type != PlanType.Daily) { focusPlan = plan.meta.id; onFocused() }
    }
    fun openDay(target: LocalDate) {
        dayText = if (target == today) null else target.toString()
        tab = PlanTab.Today
    }

    Box(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.md),
        ) {
            val backFromEditor = tab == PlanTab.New && newType != null
            val closeEditor = {
                tab = PlanTab.entries[newType?.ordinal ?: 0]
                newType = null
            }
            androidx.activity.compose.BackHandler(enabled = backFromEditor) { closeEditor() }
            PlanHeader(
                onBack = if (backFromEditor) closeEditor else onBack,
                onSearch = onSearch,
                menu = if (tab == PlanTab.Today) {
                    {
                        PlanMenu(
                            hideDone = hideDone,
                            doneLast = doneLast,
                            onHideDone = { hideDone = !hideDone },
                            onDoneLast = { doneLast = !doneLast },
                        )
                    }
                } else {
                    null
                },
            )
            val body = Modifier
                .weight(1f)
                .fillMaxWidth()
            when (tab) {
                PlanTab.Today -> if (focusId == null || dailyFocus != null) TodayPlans(
                    records = records,
                    clock = clock,
                    today = today,
                    day = day,
                    onDayChange = ::openDay,
                    hideDone = hideDone,
                    doneLast = doneLast,
                    feedback = feedback,
                    wantsAdd = wantsAdd,
                    onShowAdd = { showAdd = it },
                    onAddHandled = { wantsAdd = false },
                    focusId = dailyFocus,
                    onFocused = { dailyFocus = null; onFocused() },
                    modifier = body,
                )
                PlanTab.Week -> WeekPlans(
                    records = records,
                    start = weekStart,
                    onWeekChange = { weekText = if (it == weekStartOf(today)) null else it.toString() },
                    clock = clock, focus = focusPlan,
                    modifier = body,
                )
                PlanTab.Month -> MonthPlans(
                    records = records,
                    month = month, clock = clock, focus = focusPlan,
                    onMonthChange = { monthText = if (it == YearMonth.from(today)) null else it.toString() },
                    modifier = body,
                )
                PlanTab.LongTerm -> LongTermPlans(records, clock, focusPlan, body)
                PlanTab.New -> NewPlan(
                    records = records,
                    clock = clock,
                    feedback = feedback,
                    initial = newType, week = weekStart, month = month,
                    onCreated = { type, start ->
                        if (type == PlanType.Weekly) weekText = weekStartOf(start).toString()
                        if (type == PlanType.Monthly) monthText = YearMonth.from(start).toString()
                        if (type == PlanType.Custom) tab = PlanTab.LongTerm
                        if (newType != null) {
                            newType = null
                            if (type == PlanType.Weekly) tab = PlanTab.Week
                            if (type == PlanType.Monthly) tab = PlanTab.Month
                        }
                    },
                    onPickDaily = {
                        newType = null
                        openDay(today)
                        wantsAdd = true
                    },
                    modifier = body,
                )
            }
            if (tab != PlanTab.New && (tab != PlanTab.Today || showAdd)) {
                val label = when (tab) {
                    PlanTab.Week -> R.string.plan_type_weekly
                    PlanTab.Month -> R.string.plan_type_monthly
                    PlanTab.LongTerm -> R.string.plan_type_custom
                    else -> R.string.plan_add_more
                }
                val addLabel = stringResource(label)
                AccentButton(if (tab == PlanTab.Today) addLabel else stringResource(R.string.plan_add_type, addLabel), {
                    if (tab == PlanTab.Today) wantsAdd = true else {
                        newType = PlanType.entries[tab.ordinal]
                        tab = PlanTab.New
                    }
                }, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm).semantics { if (tab == PlanTab.Today) contentDescription = addLabel })
            }
        }
    }
}

/** 一周从星期一开始。 */
internal fun weekStartOf(day: LocalDate): LocalDate = day.minusDays((day.dayOfWeek.value - 1).toLong())

/** 今日：按天翻看的计划清单。列表里的位置：0 日期，1 横幅，2 清单卡片。 */
@Composable
private fun TodayPlans(
    records: RecordRepository,
    clock: AppClock,
    today: LocalDate,
    day: LocalDate,
    onDayChange: (LocalDate) -> Unit,
    hideDone: Boolean,
    doneLast: Boolean,
    feedback: FeedbackState,
    wantsAdd: Boolean,
    onShowAdd: (Boolean) -> Unit,
    onAddHandled: () -> Unit,
    focusId: String?,
    onFocused: () -> Unit,
    modifier: Modifier,
) {
    val dayRecords by remember(records, day) { records.observeDay(day) }.collectAsState(initial = null)
    val openPlans by remember(records, today) {
        records.observeOpenPlans(from = today.minusDays(Plans.CARRY_OVER_DAYS), until = today)
    }.collectAsState(initial = emptyList())
    val earlier = openPlans.filter { it.type == PlanType.Daily }
    val plans = dayRecords?.filterIsInstance<PlanRecord>()?.filter { it.type == PlanType.Daily }

    var input by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    val showInput = adding || plans?.isEmpty() == true || input.isNotEmpty()
    androidx.compose.runtime.SideEffect { onShowAdd(plans != null && !showInput) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showEarlier by rememberSaveable { mutableStateOf(false) }
    // 输入框出现后再请求聚焦（它在懒加载列表里，要先组合出来）
    var pendingFocus by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val text = FeedbackTexts.current(saved = R.string.plan_added)
    val movedText = stringResource(R.string.plan_moved)
    // 从搜索来定位某一条时不弹键盘
    var focusDecided by rememberSaveable { mutableStateOf(focusId != null) }
    val listState = rememberLazyListState()
    FocusRecordEffect(
        focusId = focusId,
        listState = listState,
        key = plans,
        indexOf = { id -> plans?.let { list -> if (list.any { it.meta.id == id }) LIST_INDEX else -1 } },
        onExpand = { expandedId = it },
        onFocused = onFocused,
    )
    // 今天还没有计划时直接进入输入；已有计划时先让人看清单，不弹键盘
    LaunchedEffect(plans) {
        if (plans != null && !focusDecided) {
            focusDecided = true
            if (plans.isEmpty() && day == today) pendingFocus = true
        }
    }
    LaunchedEffect(wantsAdd, plans != null) {
        if (wantsAdd && plans != null) {
            onAddHandled()
            adding = true
            listState.animateScrollToItem(LIST_INDEX)
            pendingFocus = true
        }
    }

    fun persist(plan: PlanRecord, onSuccess: () -> Unit = {}) {
        scope.launch {
            runCatching { records.save(plan) }
                .onSuccess { onSuccess() }
                .onFailure { feedback.show(Feedback(text.saveFailed, isError = true)) }
        }
    }

    fun add() {
        val plan = Plans.create(input, clock, day) ?: return
        persist(plan) { input = ""; feedback.show(Feedback(text.saved)) }
    }

    fun toggle(plan: PlanRecord, done: Boolean) =
        persist(if (done) Plans.complete(plan, clock) else Plans.reopen(plan, clock))

    fun delete(plan: PlanRecord) {
        scope.launch {
            runCatching { records.delete(plan.meta.id) }
                .onSuccess {
                    expandedId = null
                    feedback.show(Feedback(text.deleted, undoLabel = text.undo, undo = { scope.launch { records.save(plan) } }))
                }
                .onFailure { feedback.show(Feedback(text.deleteFailed, isError = true)) }
        }
    }

    fun goTo(target: LocalDate) {
        adding = false
        expandedId = null
        onDayChange(target)
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.md),
    ) {
        item(key = "day") {
            SoftCard {
                Column(Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs)) {
                    Switcher(
                        label = monthDayWeekdayText(day),
                        prevLabel = stringResource(R.string.review_prev_day),
                        nextLabel = stringResource(R.string.review_next_day),
                        canGoNext = true,
                        onPrev = { goTo(day.minusDays(1)) },
                        onNext = { goTo(day.plusDays(1)) },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (day != today) {
                        QuietButton(
                            stringResource(R.string.plan_back_today),
                            onClick = { goTo(today) },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
        item(key = "banner") { PlanBanner(stringResource(if (day == today) R.string.plan_today_list else R.string.plan_day_list), plans.orEmpty(), R.drawable.plan_dog_tea) }
        if (plans != null) { // 首次读取中，不闪现空状态
            item(key = "list") {
                SoftCard {

                    if (showInput) {
                        // 输入区第一次出现后立即获取焦点。用 showInput 作 key，避免滚动动画
                        // 和焦点请求的时序竞争，使「再添一件」与「新建→今日计划」都能直接输入。
                        LaunchedEffect(showInput) {
                            focus.requestFocus()
                            pendingFocus = false
                        }
                        Column(Modifier.padding(Spacing.md)) {
                            SoftTextField(
                                value = input,
                                onValueChange = { input = it },
                                placeholder = stringResource(R.string.plan_placeholder),
                                maxLines = 3,
                                onImeAction = ::add,
                                modifier = Modifier.focusRequester(focus),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FeedbackLine(feedback, modifier = Modifier.weight(1f))
                                AccentButton(stringResource(R.string.plan_add), onClick = ::add, enabled = input.isNotBlank())
                            }
                        }
                    } else {
                        FeedbackLine(feedback, modifier = Modifier.padding(horizontal = Spacing.md))
                    }
                    val shown = plans
                        .filter { !(hideDone && it.done) }
                        .let { list -> if (doneLast) list.sortedBy { it.done } else list } // 稳定排序，各组内保持原顺序
                    if (shown.isEmpty()) {
                        Text(
                            stringResource(if (plans.isEmpty()) R.string.plan_empty else R.string.plan_all_done_hidden),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                            color = ShiguangColors.TextMuted,
                            modifier = Modifier.padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.md),
                        )
                    }
                    shown.forEach { plan ->
                        PlanItem(
                            plan = plan, records = records,
                            expanded = expandedId == plan.meta.id,
                            onToggleDone = { toggle(plan, it) },
                            onToggleExpanded = { expandedId = if (expandedId == plan.meta.id) null else plan.meta.id },
                            clock = clock,
                            onSave = { updated -> persist(updated) },
                            action = { QuietButton(stringResource(R.string.action_delete), onClick = { delete(plan) }) },
                        )
                    }
                }
            }
        }
        if (day == today && earlier.isNotEmpty()) {
            item(key = "earlier") {
                SoftCard {
                    EarlierHeader(count = earlier.size, expanded = showEarlier, onToggle = { showEarlier = !showEarlier })
                    if (showEarlier) {
                        earlier.forEach { plan ->
                            PlanItem(
                                plan = plan,
                                dayLabel = dayLabel(plan.meta.day, today),
                                expanded = true,
                                onToggleDone = { toggle(plan, it) },
                                onToggleExpanded = {},
                                clock = clock,
                                onSave = { updated -> persist(updated) },
                                action = {
                                    QuietButton(stringResource(R.string.plan_move_today), onClick = {
                                        persist(Plans.moveToToday(plan, clock)) { feedback.show(Feedback(movedText)) }
                                    })
                                },
                            )
                        }
                    }
                }
            }
        }
        item(key = "motto") {
            Text(
                stringResource(R.string.plan_motto),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                color = ShiguangColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.lg),
            )
        }
    }
}

/** 今日页里清单卡片的位置（见 [TodayPlans]）。 */
private const val LIST_INDEX = 2

/** 紧凑页头：返回、小太阳与标题，右边搜索和 ⋯。 */
@Composable
private fun PlanHeader(onBack: () -> Unit, onSearch: () -> Unit, menu: (@Composable () -> Unit)?) {
    val backLabel = stringResource(R.string.action_back)
    val searchLabel = stringResource(R.string.dest_search)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = Spacing.xs, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .offset(x = (-12).dp) // 让箭头与正文左缘对齐，触控区仍为 48dp
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = backLabel },
            contentAlignment = Alignment.Center,
        ) {
            Chevron(ChevronDirection.Left, size = 18.dp)
        }

        Text(
            stringResource(R.string.dest_plan),
            style = MaterialTheme.typography.headlineSmall,
            color = ShiguangColors.Charcoal,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        menu?.invoke()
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

/** 窗边小狗的横幅（今日、月计划共用）。 */
@Composable
internal fun PlanBanner(title: String, plans: List<PlanRecord>, art: Int) {
    SoftCard(Modifier.fillMaxWidth(), tint = ShiguangColors.Wall) {
        Row(Modifier.fillMaxWidth().padding(end = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ListHeader(title, plans.count { it.done }, plans.size) }
            Image(painterResource(art), null, modifier = Modifier.size(86.dp), contentScale = ContentScale.Fit)
        }
    }
}

/** 右上角 ⋯：隐藏已完成、已完成的排到后面；再点一次恢复。 */
@Composable
private fun PlanMenu(hideDone: Boolean, doneLast: Boolean, onHideDone: () -> Unit, onDoneLast: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.plan_more)
    Box {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { expanded = true }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.More, size = 20.dp, color = ShiguangColors.Walnut)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(Radius.md),
            containerColor = ShiguangColors.Card,
            shadowElevation = 6.dp,
        ) {
            listOf(
                (if (hideDone) R.string.plan_show_done else R.string.plan_hide_done) to onHideDone,
                (if (doneLast) R.string.plan_order_added else R.string.plan_done_last) to onDoneLast,
            ).forEach { (text, onClick) ->
                DropdownMenuItem(
                    text = { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = ShiguangColors.Umber) },
                    onClick = { expanded = false; onClick() },
                )
            }
        }
    }
}

/** 清单卡片顶部：「今日安排」，右边「已完成 x / y」，下面一条细细的进度条。 */
@Composable
private fun ListHeader(title: String, done: Int, total: Int) {
    Column(Modifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = ShiguangColors.Charcoal,
                modifier = Modifier.weight(1f),
            )
            if (total > 0) {
                Text(
                    stringResource(R.string.plan_progress, done, total),
                    style = MaterialTheme.typography.labelMedium,
                    color = ShiguangColors.Caramel,
                )
            }
        }
        if (total > 0) ProgressBar(done.toFloat() / total, Modifier.padding(top = Spacing.sm))
    }
}

/** 细细的进度条：墙色底、叶绿进度。 */
@Composable
internal fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, tint: androidx.compose.ui.graphics.Color = ShiguangColors.Leaf) {
    Box(
        modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(ShiguangColors.Line),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(4.dp)
                .clip(CircleShape)
                .background(tint),
        )
    }
}

@Composable
internal fun PlanItem(
    plan: PlanRecord,
    expanded: Boolean,
    onToggleDone: (Boolean) -> Unit,
    onToggleExpanded: () -> Unit,
    clock: AppClock,
    onSave: (PlanRecord) -> Unit,
    action: @Composable () -> Unit,
    dayLabel: String? = null,
    records: RecordRepository? = null,
    compact: Boolean = false,
    currentDay: LocalDate? = null,
) {
    Column(Modifier.padding(horizontal = Spacing.md)) {
        Hairline()
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckMark(
                checked = plan.done,
                onCheckedChange = onToggleDone,
                label = plan.text,
                checkedColor = ShiguangColors.LeafDeep,
                modifier = Modifier.padding(end = Spacing.xs),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(onClickLabel = stringResource(R.string.show_actions), role = Role.Button, onClick = onToggleExpanded)
                    .padding(vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    plan.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = SerifFamily,
                        textDecoration = if (plan.done) TextDecoration.LineThrough else null,
                    ),
                    color = if (plan.done) ShiguangColors.TextMuted else ShiguangColors.Umber,
                )
                if (dayLabel != null) {
                    Text(dayLabel, style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
                }
                if (!compact && plan.type != PlanType.Daily) TimeBar(plan, currentDay ?: clock.today(), clock.zone())
            }
        }
        if (expanded && records == null) action()
        if (expanded && records != null) {
            var note by rememberSaveable(plan.meta.id) { mutableStateOf(plan.note.orEmpty()) }
            var editing by rememberSaveable { mutableStateOf(false) }
            var title by rememberSaveable(plan.meta.id) { mutableStateOf(plan.text) }
            var description by rememberSaveable(plan.meta.id) { mutableStateOf(plan.description.orEmpty()) }
            fun draft() = plan.copy(text = title.trim().ifBlank { plan.text }, description = description.trim().ifEmpty { null },
                note = note.trim().ifEmpty { null })
            NotebookPage(stringResource(R.string.plan_details), onToggleExpanded, footer = {
                AccentButton(stringResource(if (plan.done) R.string.plan_resume else R.string.plan_mark_complete), {
                    onSave(if (plan.done) Plans.reopen(draft(), clock) else Plans.complete(draft(), clock))
                    onToggleExpanded()
                }, Modifier.fillMaxWidth())
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(planName(plan.type) + "   ·   " + planStatusText(plan.status), Modifier.weight(1f), color = ShiguangColors.Caramel)
                    QuietButton(stringResource(if (editing) R.string.save_changes else R.string.action_edit), {
                        if (editing) onSave(draft().touched(clock) as PlanRecord)
                        editing = !editing
                    })
                }
                if (editing) SoftTextField(title, { title = it }, stringResource(R.string.plan_title_placeholder), maxLines = 3)
                else Text(plan.text, style = MaterialTheme.typography.headlineSmall)
                IllustratedNote(monthDayText(plan.startDate) + " – " + monthDayText(plan.endDate),
                    plan.startDate.year.toString() + "  ·  " + (plan.endDate.toEpochDay() - plan.startDate.toEpochDay() + 1).let { words("$it 天", dayCount(it)) }, R.drawable.mood_hopeful)
                if (plan.type != PlanType.Daily) {
                    var datesOpen by rememberSaveable { mutableStateOf(false) }
                    val today = rememberToday(clock)
                    TimeBar(plan, today, clock.zone())
                    val earliest = maxOf(today, plan.startDate)
                    val earliestEnd = maxOf(earliest, plan.endDate)
                    var extend by rememberSaveable { mutableStateOf(false) }
                    if (!plan.done) SoftCard {
                        if (plan.startDate < today) {
                            NotebookRow(words("延长截止日期","Extend deadline", "延長截止日期"), Glyph.Review, plan.endDate.toString()) { extend = true }
                            Hairline()
                        }
                        NotebookRow(words("调整日期", "Change dates", "調整日期"), Glyph.Review, words("仅可顺延", "Later only", "僅可順延")) { datesOpen = true }
                    }
                    if (extend) PlanDates(earliestEnd, earliestEnd, earliestEnd, earliestEnd, { extend = false }, single = true) { _, last ->
                        extend = false
                        if (last > plan.endDate) {
                            onSave(Plans.postpone(draft(), plan.startDate, last, clock))
                            onToggleExpanded()
                        }
                    }
                    if (datesOpen) PlanDates(earliest, earliestEnd, earliest, earliestEnd, { datesOpen = false }) { first, last ->
                        datesOpen = false
                        if (first != plan.startDate || last != plan.endDate) {
                            val shifted = Plans.postpone(draft(), first, last, clock)
                            onSave(if (plan.done) shifted.copy(status = plan.status) else shifted)
                            onToggleExpanded()
                        }
                    }
                }
                plan.originalStartDate?.let { Text(stringResource(R.string.plan_original_range, it.toString(), plan.originalEndDate?.toString().orEmpty())) }
                Text(words("计划描述","Description", "計畫描述"), style = MaterialTheme.typography.titleMedium)
                if (editing) SoftTextField(description, { description = it }, stringResource(R.string.plan_description_placeholder), minLines = 3, maxLines = 12)
                else SoftCard(Modifier.fillMaxWidth()) { Text(plan.description ?: "—", Modifier.padding(16.dp)) }
                if (!plan.done && plan.type == PlanType.Daily) {
                    SoftCard(Modifier.fillMaxWidth()) {
                        NotebookRow(stringResource(R.string.plan_postpone), Glyph.Review) {
                            val next = maxOf(plan.startDate.plusDays(1), clock.today())
                            onSave(Plans.postpone(draft(), next, next.plusDays(plan.endDate.toEpochDay() - plan.startDate.toEpochDay()), clock))
                            onToggleExpanded()
                        }
                    }
                }
                if (plan.type != PlanType.Daily || plan.note != null) {
                    Text(words("计划感想","Reflections", "計畫感想"), style = MaterialTheme.typography.titleMedium)
                    SoftTextField(note, { note = it }, stringResource(R.string.plan_reflection_placeholder), minLines = 3, maxLines = 12)
                    QuietButton(stringResource(R.string.plan_save_reflection), { onSave(draft().touched(clock) as PlanRecord); onToggleExpanded() })
                }
                ActionGroup {
                    if (!plan.done) QuietButton(stringResource(R.string.plan_abandon), {
                        onSave(draft().copy(status = com.shiguang.app.domain.record.PlanStatus.Abandoned).touched(clock) as PlanRecord)
                        onToggleExpanded()
                    })
                    action()
                }
            }
        }
    }
}

@Composable
private fun EarlierHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val angle by animateFloatAsState(if (expanded) 90f else 0f, label = "chevron")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.plan_carry_over, count),
            style = MaterialTheme.typography.bodyMedium,
            color = ShiguangColors.TextMuted,
            modifier = Modifier.weight(1f),
        )
        Chevron(ChevronDirection.Right, size = 12.dp, color = ShiguangColors.TextMuted, modifier = Modifier.rotate(angle))
    }
}
