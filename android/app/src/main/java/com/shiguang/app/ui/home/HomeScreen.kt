package com.shiguang.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.JournalArt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.monthDayWeekdayText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import com.shiguang.app.R
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.ui.components.Clock
import com.shiguang.app.ui.components.QuickRecordButton
import com.shiguang.app.ui.components.Glyph
import com.shiguang.app.ui.components.GlyphIcon
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.ShiguangTheme
import com.shiguang.app.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TimeFormat = DateTimeFormatter.ofPattern("H:mm", Locale.SIMPLIFIED_CHINESE)


/** ＋ 按钮压在房间画面右下角，向下探出的距离。 */
private val FabOverhang = 26.dp

/**
 * 首页：顶栏、房间画面（时钟、日期、题词）、快速记录按钮与今日总览卡片。
 * [millis] 由外部提供（真实时钟或测试中的固定时间）；[todayCounts] 来自记录存储的观察结果。
 */
@Composable
fun HomeScreen(
    millis: State<Long>,
    onOpen: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    todayCounts: Map<RecordKind, Int> = emptyMap(),
    records: RecordRepository? = null, clock: AppClock? = null,
    openPlan: (com.shiguang.app.domain.record.PlanType?) -> Unit = { onOpen(Destination.Plan) },
) {
    // 日期与无障碍描述每分钟才变一次，用分钟序号隔离逐帧更新，避免每帧重组
    val minuteStamp by remember { derivedStateOf { millis.value / 60_000L } }
    val now = remember(minuteStamp) { Instant.ofEpochMilli(minuteStamp * 60_000L).atZone(ZoneId.systemDefault()) }
    val clockDescription = stringResource(R.string.home_clock_description, now.format(TimeFormat))

    Column(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md),
    ) {
        HomeTopBar(onOpenSearch = { onOpen(Destination.Search) }, onOpenSettings = { onOpen(Destination.Settings) })
        // 按钮探出房间画面的部分也留在这个 Box 里，保证整颗按钮都能点到
        Box(Modifier.fillMaxWidth()) {
            RoomHero(
                millis = millis,
                hour = now.hour,
                date = monthDayWeekdayText(now.toLocalDate()),
                clockDescription = clockDescription,
                modifier = Modifier.padding(bottom = FabOverhang),
            )
            QuickRecordButton(
                onOpen = onOpen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-Spacing.md)),
            )
        }
        if (records != null && clock != null) PlanShortcuts(records, clock, openPlan)
        HomeEntries(
            todayCounts = todayCounts,
            onOpen = onOpen,
            modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.lg),
        )
    }
}

/** 顶栏：衬线标题「拾光」；放大镜进入搜索，齿轮进入设置。 */
@Composable
private fun HomeTopBar(onOpenSearch: () -> Unit, onOpenSettings: () -> Unit) {
    val searchLabel = stringResource(R.string.dest_search)
    val settingsLabel = stringResource(R.string.dest_settings)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 0.12.em),
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.weight(1f))
        TopBarIcon(Glyph.Search, label = searchLabel, onClick = onOpenSearch)
        TopBarIcon(Glyph.Settings, label = settingsLabel, onClick = onOpenSettings)
    }
}

/** 顶栏上的细线图标按钮，触控区 48dp。 */
@Composable
private fun TopBarIcon(glyph: Glyph, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size = 22.dp, color = ShiguangColors.Walnut)
    }
}

/** 房间画面：墙上的时钟，下方是日期与题词，最下面露出一截木桌。 */
@Composable
private fun RoomHero(millis: State<Long>, hour: Int, date: String, clockDescription: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.xl)),
    ) {
        JournalArt(0,Modifier.matchParentSize(),scene = true)
        Spacer(Modifier.fillMaxWidth().aspectRatio(1.94f))
        Column(Modifier.fillMaxWidth(.77f).padding(start=16.dp,top=16.dp,bottom=90.dp)) {
            val greeting = when (hour) {
                in 5..11 -> com.shiguang.app.ui.components.words("早安，慢慢来", "Good morning", "早安，慢慢來")
                in 12..17 -> com.shiguang.app.ui.components.words("午安，歇一会儿", "Good afternoon", "午安，歇一會兒")
                else -> com.shiguang.app.ui.components.words("晚安，辛苦了", "Good evening")
            }
            Text(greeting, color = Color(0xFF49362D), style = MaterialTheme.typography.titleLarge.copy(fontFamily = SerifFamily))
            Text(date, color = Color(0xFF49362D), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(Spacing.xs))
            Text(stringResource(R.string.motto), color = Color(0xFF49362D), style = MaterialTheme.typography.bodySmall)
        }
        Clock(epochMillis = millis, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            .size(58.dp).semantics { contentDescription = clockDescription })
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 880)
@Composable
private fun HomeScreenPreview() {
    ShiguangTheme {
        HomeScreen(
            millis = remember { mutableLongStateOf(System.currentTimeMillis()) },
            onOpen = {},
            todayCounts = mapOf(RecordKind.Plan to 3, RecordKind.Spark to 1, RecordKind.Essay to 1),
        )
    }
}
