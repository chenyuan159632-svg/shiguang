package com.shiguang.app.ui.explore

import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTabs
import com.shiguang.app.ui.components.rememberToday
import com.shiguang.app.ui.navigation.Destination
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing

/**
 * 探索：记录灵感、写作主题与生活观察的小建议。内容是静态的（strings.xml），不联网、不做推荐系统。
 * 分栏切换主题；横幅的「开始探索」和每张灵感卡片都直接带你去对应的地方写。
 */
@Composable
fun ExploreScreen(clock: AppClock, onOpenPrompt: (Prompt) -> Unit, modifier: Modifier = Modifier) {
    var topicIndex by rememberSaveable { mutableIntStateOf(0) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val today = rememberToday(clock)
    val topic = ExploreTopic.entries[topicIndex]
    val byTopic = ExploreTopic.entries.filter { it.prompts != null }.associateWith { t ->
        prompts(stringArrayResource(t.prompts!!).asList(), t.targets)
    }
    // 推荐：三个主题轮流各取一张，排成一个池子
    val pool = if (topic == ExploreTopic.Recommend) {
        val lists = byTopic.values.toList()
        (0 until lists.maxOf { it.size }).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
    } else {
        byTopic.getValue(topic)
    }
    val shown = pickTwo(pool, today, round)

    Column(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalAlignment = Alignment.Start) {
            Text(
                stringResource(R.string.dest_explore),
                style = MaterialTheme.typography.headlineSmall,
                color = ShiguangColors.Charcoal,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.dest_explore_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = ShiguangColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
        shown.firstOrNull()?.let { featured ->
            val ink = androidx.compose.ui.graphics.Color(0xFF49362D)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))) {
                JournalArt(1,Modifier.matchParentSize(),scene = true)
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(words("今日一问","Today’s question", "今日一問"), Modifier.weight(1f, fill = false).padding(start = 10.dp, end = 6.dp)
                            .background(androidx.compose.ui.graphics.Color(0xFFF5E4CB),RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp,vertical = 4.dp),style=MaterialTheme.typography.titleMedium,color=ink)
                        Text(stringResource(R.string.explore_shuffle)+"  ↻",Modifier.clickable(role = Role.Button) { round++ }
                            .padding(vertical=14.dp),color=ink,style=MaterialTheme.typography.bodyMedium)
                    }
                    Text(featured.text, Modifier.fillMaxWidth().clickable { onOpenPrompt(featured) }
                        .padding(horizontal=8.dp,vertical=10.dp),style=MaterialTheme.typography.titleLarge.copy(fontFamily=SerifFamily),
                        color=ink,textAlign=TextAlign.Center)
                    Spacer(Modifier.height(98.dp))
                    AccentButton(words("写下答案  ↗","Answer  ↗", "寫下答案  ↗"),{ onOpenPrompt(featured) })
                }
            }
        }
        Text(stringResource(R.string.explore_cards), style = MaterialTheme.typography.titleMedium)
        SoftTabs(
            tabs = listOf(
                stringResource(R.string.explore_tab_recommend),
                stringResource(R.string.explore_tab_life),
                stringResource(R.string.explore_tab_growth),
                stringResource(R.string.explore_tab_nature),
            ),
            selected = topicIndex,
            onSelect = { topicIndex = it; round = 0 },
        )
        SoftCard {
            (shown.drop(1) + pool.filterNot { it in shown }).take(3).forEachIndexed { index, p ->
                if (index > 0) Hairline(Modifier.padding(horizontal = 14.dp))
                NotebookRow(p.text, Glyph.Essay, p.title) { onOpenPrompt(p) }
            }
        }
        Spacer(Modifier.height(Spacing.lg))
    }
}
