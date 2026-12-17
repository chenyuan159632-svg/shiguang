package com.shiguang.app.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 当前界面语言里不经过字符串资源的部分：日期格式与预设标签的显示名。
 * 资源文字（strings.xml / values-en）由系统按 Activity 的语言选取；这里与之保持一致，由 MainActivity 设置。
 * 是快照状态：在组合时读取，切换后会重画。
 */
object UiLanguage {
    var code by mutableStateOf("zh")
    var english: Boolean
        get() = code == "en"
        set(value) { code = if (value) "en" else "zh" }
    val traditional get() = code == "zh-Hant"
}

/**
 * 预设心情与分类在记录里存的是中文名（改动会影响已有记录与备份），英文界面里只换显示名。
 * 用户自己起的名字原样显示。
 */
private val EnglishLabels = mapOf(
    // 心情
    "开心" to "Happy", "平静" to "Calm", "满足" to "Content", "期待" to "Hopeful",
    "疲惫" to "Tired", "焦虑" to "Anxious", "难过" to "Sad", "低落" to "Down",
    "生气" to "Angry", "烦躁" to "Irritable", "迷茫" to "Lost", "感动" to "Touched",
    // 金句与灵光的预设分类
    "生活" to "Life", "成长" to "Growth", "治愈" to "Comfort", "工作" to "Work", "创意" to "Ideas",
)

/** 预设心情或分类的显示名：英文界面里换成英文，其余原样。 */
private val TraditionalLabels = mapOf(
    "开心" to "開心",
    "平静" to "平靜",
    "满足" to "滿足",
    "疲惫" to "疲憊",
    "焦虑" to "焦慮",
    "难过" to "難過",
    "生气" to "生氣",
    "烦躁" to "煩躁",
    "感动" to "感動",
    "成长" to "成長",
    "治愈" to "治癒",
    "创意" to "創意",
)

fun presetLabel(name: String): String = when {
    UiLanguage.english -> EnglishLabels[name] ?: name
    UiLanguage.traditional -> TraditionalLabels[name] ?: name
    else -> name
}

internal fun dayCount(n: Number): String = if (n.toLong() == 1L) "1 day" else "$n days"

private val zh = Locale.SIMPLIFIED_CHINESE
private val en = Locale.ENGLISH

private fun pattern(chinese: String, english: String): DateTimeFormatter =
    if (UiLanguage.english) DateTimeFormatter.ofPattern(english, en) else DateTimeFormatter.ofPattern(chinese, zh)

/** 10月23日 / Oct 23 */
fun monthDayText(day: LocalDate): String = day.format(pattern("M月d日", "MMM d"))

/** 2025年3月2日 / Mar 2, 2025 */
fun fullDateText(day: LocalDate): String = day.format(pattern("yyyy年M月d日", "MMM d, yyyy"))

/** 10月25日 · 星期日 / Sunday, Oct 25 */
fun monthDayWeekdayText(day: LocalDate): String = day.format(pattern("M月d日 · EEEE", "EEEE, MMM d"))

/** 星期日 / Sunday */
fun weekdayText(day: LocalDate): String = day.format(pattern("EEEE", "EEEE"))

/** 2026年10月 / October 2026 */
fun monthTitleText(month: YearMonth): String = month.format(pattern("yyyy年M月", "MMMM yyyy"))

/** 10月 / Oct */
fun monthShortText(month: YearMonth): String = month.format(pattern("M月", "MMM"))

/** 2026年10月25日 9:00 / Oct 25, 2026 9:00 */
fun dateTimeText(dateTime: java.time.ZonedDateTime): String = dateTime.format(pattern("yyyy年M月d日 H:mm", "MMM d, yyyy H:mm"))

/** 只有附件的随笔的摘要：2 张照片 · 1 段录音 / 2 photos · 1 recording */
internal fun attachmentsText(photos: Int, voices: Int): String {
    val parts = if (UiLanguage.english) {
        listOfNotNull(
            (if (photos == 1) "1 photo" else "$photos photos").takeIf { photos > 0 },
            (if (voices == 1) "1 recording" else "$voices recordings").takeIf { voices > 0 },
        )
    } else {
        val photoUnit = if (UiLanguage.traditional) "張照片" else "张照片"
        val voiceUnit = if (UiLanguage.traditional) "段錄音" else "段录音"
        listOfNotNull("$photos $photoUnit".takeIf { photos > 0 }, "$voices $voiceUnit".takeIf { voices > 0 })
    }
    return parts.joinToString(" · ")
}
