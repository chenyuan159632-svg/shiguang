package com.shiguang.app.ui.explore

import androidx.annotation.ArrayRes
import com.shiguang.app.R
import com.shiguang.app.ui.navigation.Destination
import java.time.LocalDate

/** 一张灵感卡片：小标题、一句提示，以及点开后去哪里写。 */
data class Prompt(val title: String, val text: String, val target: Destination)

/** 探索的分栏；「推荐」从其余三栏里按日期轮流挑选。 */
enum class ExploreTopic(@param:ArrayRes val prompts: Int?, val targets: List<Destination>) {
    Recommend(null, emptyList()),
    Life(
        R.array.explore_prompts_life,
        listOf(Destination.Spark, Destination.Spark, Destination.Essay, Destination.Essay, Destination.Plan, Destination.Quote),
    ),
    Growth(
        R.array.explore_prompts_growth,
        listOf(Destination.Essay, Destination.Essay, Destination.Mood, Destination.Plan, Destination.Spark, Destination.Quote),
    ),
    Nature(
        R.array.explore_prompts_nature,
        listOf(Destination.Spark, Destination.Spark, Destination.Essay, Destination.Essay, Destination.Spark, Destination.Mood),
    ),
}

/** 把「标题|一句话」与去处配成卡片；条数对不上时以较少的为准。 */
fun prompts(items: List<String>, targets: List<Destination>): List<Prompt> =
    items.zip(targets).map { (item, target) ->
        val (title, text) = item.split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        Prompt(title, text, target)
    }

/**
 * 一次展示的两张卡片：同一天、同一次「换一换」总是同样的两张，按顺序循环。
 * [day] 让每天的推荐不同；[round] 是点「换一换」的次数。
 */
fun pickTwo(pool: List<Prompt>, day: LocalDate, round: Int): List<Prompt> {
    if (pool.size <= 2) return pool
    val start = Math.floorMod(day.toEpochDay() * 2 + round * 2L, pool.size.toLong()).toInt()
    return listOf(pool[start], pool[(start + 1) % pool.size])
}
