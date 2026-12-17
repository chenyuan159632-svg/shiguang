package com.shiguang.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.shiguang.app.R

/** 每个心情对应的小狗插画；用户自己补充的心情共用一张。情绪手记与时光回顾的月历共用。 */
@DrawableRes
fun moodArt(label: String): Int = when (label) {
    "平静" -> R.drawable.mood_calm
    "开心" -> R.drawable.mood_happy
    "满足" -> R.drawable.mood_content
    "期待" -> R.drawable.mood_hopeful
    "疲惫" -> R.drawable.mood_tired
    "低落" -> R.drawable.mood_dejected
    "焦虑" -> R.drawable.mood_anxious
    "难过" -> R.drawable.mood_sad
    "生气" -> R.drawable.mood_angry
    "烦躁" -> R.drawable.mood_irritated
    "迷茫" -> R.drawable.mood_confused
    "感动" -> R.drawable.mood_touched
    else -> R.drawable.mood_custom
}

/** 心情插画：等比缩放放进给定区域，不裁切。 */
@Composable
fun MoodArt(label: String, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(moodArt(label)),
        contentDescription = null, // 心情名称就写在旁边，插画只作装饰
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
