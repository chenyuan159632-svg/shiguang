package com.shiguang.app.ui.explore

import com.shiguang.app.ui.navigation.Destination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

class ExplorePromptsTest {
    private val pool = prompts(
        listOf("一|甲", "二|乙", "三|丙", "四|丁", "五|戊"),
        listOf(Destination.Spark, Destination.Essay, Destination.Mood, Destination.Plan, Destination.Quote),
    )
    private val day = LocalDate.of(2026, 10, 27)

    @Test
    fun parsesTitleAndText_andPairsTargets() {
        assertEquals(Prompt("一", "甲", Destination.Spark), pool.first())
        assertEquals(Prompt("只有标题", "", Destination.Essay), prompts(listOf("只有标题"), listOf(Destination.Essay)).single())
    }

    @Test
    fun pickTwo_isStable_changesOnShuffle_andCycles() {
        assertEquals(pickTwo(pool, day, 0), pickTwo(pool, day, 0))
        assertNotEquals(pickTwo(pool, day, 0), pickTwo(pool, day, 1))
        assertEquals(2, pickTwo(pool, day, 3).toSet().size)
        // 五张卡片两张一换，换五次回到原处
        assertEquals(pickTwo(pool, day, 0), pickTwo(pool, day, 5))
    }
}
