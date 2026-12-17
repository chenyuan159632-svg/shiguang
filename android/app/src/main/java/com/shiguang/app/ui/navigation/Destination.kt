package com.shiguang.app.ui.navigation

import androidx.annotation.StringRes
import com.shiguang.app.R

/** 应用内的全部页面。首页之外的页面都有标题与一句说明。 */
enum class Destination(@param:StringRes val title: Int?, @param:StringRes val description: Int?) {
    Home(null, null),
    Today(R.string.dest_today, R.string.dest_today_desc),
    Plan(R.string.dest_plan, R.string.dest_plan_desc),
    Spark(R.string.dest_spark, R.string.dest_spark_desc),
    Quote(R.string.dest_quote, R.string.dest_quote_desc),
    Mood(R.string.dest_mood, R.string.dest_mood_desc),
    Essay(R.string.dest_essay, R.string.dest_essay_desc),
    Review(R.string.dest_review, R.string.dest_review_desc),
    Settings(R.string.dest_settings, R.string.dest_settings_desc),
    Search(R.string.dest_search, R.string.dest_search_desc),
    Records(R.string.dest_records, R.string.dest_records_desc),
    Explore(R.string.dest_explore, R.string.dest_explore_desc),
    Trash(R.string.dest_trash, R.string.dest_trash_desc),
}

/** 底部导航的四栏，从左到右。 */
val TabDestinations = listOf(Destination.Home, Destination.Records, Destination.Review, Destination.Explore)
