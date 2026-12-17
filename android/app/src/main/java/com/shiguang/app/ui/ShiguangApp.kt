package com.shiguang.app.ui

import androidx.compose.runtime.collectAsState
import com.shiguang.app.ui.trash.TrashScreen
import com.shiguang.app.data.settings.Reminder
import com.shiguang.app.data.settings.AppSettings
import com.shiguang.app.data.sync.OfflineSyncController
import com.shiguang.app.data.sync.SyncController
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.shiguang.app.BuildConfig
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.data.backup.BackupService
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.today
import com.shiguang.app.ui.components.BottomBar
import com.shiguang.app.ui.components.destination
import com.shiguang.app.ui.explore.ExploreScreen
import com.shiguang.app.ui.explore.Prompt
import com.shiguang.app.ui.navigation.TabDestinations
import com.shiguang.app.ui.records.RecordsScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.Modifier
import java.time.LocalDate
import com.shiguang.app.ui.components.rememberReduceMotion
import com.shiguang.app.ui.essay.EssayScreen
import com.shiguang.app.ui.mood.MoodScreen
import com.shiguang.app.ui.plan.PlanScreen
import com.shiguang.app.ui.quote.QuoteScreen
import com.shiguang.app.ui.review.ReviewScreen
import com.shiguang.app.ui.search.SearchScreen
import com.shiguang.app.ui.settings.SettingsScreen
import com.shiguang.app.ui.spark.SparkScreen
import com.shiguang.app.ui.today.TodayScreen
import com.shiguang.app.ui.components.rememberWallClockMillis
import com.shiguang.app.ui.home.HomeScreen
import com.shiguang.app.ui.home.rememberTodayCounts
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.navigation.rememberNavigator

/**
 * 应用外壳：返回栈、底部四栏导航（首页 / 记录 / 回顾 / 探索）与页面切换。
 * 存储与时间都由外部传入：正式运行用 AppContainer 中的实例，测试用内存实现，绝不触碰真实数据。
 * [wallClock] 默认是真实时钟；测试时换成固定时间，避免逐帧重绘让测试等不到空闲。
 */
@Composable
fun ShiguangApp(
    records: RecordRepository,
    clock: AppClock,
    attachments: AttachmentStore,
    settings: AppSettings,
    sync: SyncController = OfflineSyncController,
    onReminderChange: (Reminder) -> Unit = {},
    wallClock: @Composable () -> State<Long> = { liveClock() },
) {
    val navigator = rememberNavigator()
    val backup = remember(records, clock, attachments) {
        BackupService(records, clock, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, attachments)
    }
    // 从搜索结果进入时要定位的记录 id；过去的计划改为在时光回顾里打开那一天
    var focusId by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewDay by rememberSaveable { mutableStateOf<String?>(null) }
    val openRecord: (Record) -> Unit = { record ->
        if (record is PlanRecord && record.type == com.shiguang.app.domain.record.PlanType.Daily && record.meta.day < clock.today()) {
            reviewDay = record.meta.day.toString()
            navigator.open(Destination.Review)
        } else {
            focusId = record.meta.id
            navigator.open(record.kind.destination())
        }
    }
    val focused = { focusId = null }
    // 从探索的写作主题进入时，新随笔预先填好的标题
    var essayTitle by rememberSaveable { mutableStateOf<String?>(null) }
    val openPrompt: (Prompt) -> Unit = { prompt ->
        if (prompt.target == Destination.Essay) essayTitle = prompt.text
        navigator.open(prompt.target)
    }
    val reduceMotion = rememberReduceMotion()
    val trashCount = remember(records) { records.observeTrash() }.collectAsState(initial = emptyList()).value.size

    BackHandler(enabled = navigator.canGoBack) { navigator.back() }

    val current = navigator.current
    var planEntry by rememberSaveable { mutableStateOf<com.shiguang.app.domain.record.PlanType?>(com.shiguang.app.domain.record.PlanType.Daily) }
    androidx.compose.runtime.LaunchedEffect(current) {
        if (current != Destination.Plan) planEntry = com.shiguang.app.domain.record.PlanType.Daily
    }
    val showTabs = current in TabDestinations
    Column(Modifier.fillMaxSize()) {
        // 底部栏已经让出系统导航条，内容区不再重复留出这段空间
        Box(
            Modifier
                .weight(1f)
                .then(if (showTabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
        ) {
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    if (reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                },
                label = "page",
            ) { destination ->
                when (destination) {
                    // 时钟只在首页存在：离开首页后逐帧循环随之停止
                    Destination.Home -> HomeScreen(
                        millis = wallClock(),
                        onOpen = navigator::open,
                        openPlan = { type -> planEntry = type; navigator.open(Destination.Plan) },
                        todayCounts = rememberTodayCounts(records, clock),
                        records = records, clock = clock,
                    )
                    Destination.Today -> TodayScreen(records, clock, onOpen = navigator::open, onBack = { navigator.back() })
                    Destination.Plan -> PlanScreen(
                        records,
                        clock,
                        initialType = planEntry,
                        onBack = { navigator.back() },
                        onSearch = { navigator.open(Destination.Search) },
                        focusId = focusId,
                        onFocused = focused,
                    )
                    Destination.Spark -> SparkScreen(records, clock, onBack = { navigator.back() }, focusId = focusId, onFocused = focused)
                    Destination.Quote -> QuoteScreen(records, clock, onBack = { navigator.back() }, focusId = focusId, onFocused = focused)
                    Destination.Mood -> MoodScreen(records, clock, onBack = { navigator.back() }, focusId = focusId, onFocused = focused)
                    Destination.Essay -> EssayScreen(
                        records,
                        clock,
                        attachments,
                        onBack = { navigator.back() },
                        focusId = focusId,
                        onFocused = focused,
                        newEssayTitle = essayTitle,
                        onNewEssayTitleUsed = { essayTitle = null },
                    )
                    Destination.Review -> ReviewScreen(
                        records,
                        clock,
                        onBack = { navigator.back() },
                        attachments = attachments, onRecord = openRecord,
                        search = { navigator.open(Destination.Search) },
                        initialDay = reviewDay?.let(LocalDate::parse),
                        onInitialDayUsed = { reviewDay = null },
                    )
                    Destination.Settings -> SettingsScreen(
                        backup = backup,
                        settings = settings,
                        sync = sync,
                        onReminderChange = onReminderChange,
                        trashCount = trashCount,
                        clock = clock,
                        onOpenTrash = { navigator.open(Destination.Trash) },
                        onBack = { navigator.back() },
                    )
                    Destination.Trash -> TrashScreen(records, clock, onBack = { navigator.back() })
                    Destination.Search -> SearchScreen(records, clock, onOpen = openRecord, onBack = { navigator.back() })
                    Destination.Records -> RecordsScreen(records, clock, attachments, onOpenRecord = openRecord, onOpen = navigator::open)
                    Destination.Explore -> ExploreScreen(clock, onOpenPrompt = openPrompt)
                }
            }
        }
        if (showTabs) BottomBar(current = current, onSelect = navigator::switchTo)
    }
}

@Composable
private fun liveClock(): State<Long> {
    val reduceMotion = rememberReduceMotion()
    return rememberWallClockMillis(stepMillis = if (reduceMotion) 1_000L else null)
}
