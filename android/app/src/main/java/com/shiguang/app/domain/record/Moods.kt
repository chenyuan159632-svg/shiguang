package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock

/**
 * 情绪手记：心情标签必选，文字可空。
 * 标签 = 预设的 12 个 + 用户自己补充过的（从已有记录中取，最近用过的在前）。
 * 自定义标签不单独存表，随记录保存。
 */
object Moods {
    val PRESETS = listOf("开心", "平静", "满足", "期待", "疲惫", "焦虑", "难过", "低落", "生气", "烦躁", "迷茫", "感动")
    const val MAX_LABEL_LENGTH = 8

    fun create(mood: String, note: String, clock: AppClock): MoodRecord? {
        val label = normalizeLabel(mood) ?: return null
        return MoodRecord(RecordMeta.new(clock), label, note.trim())
    }

    fun edit(record: MoodRecord, mood: String, note: String, clock: AppClock): MoodRecord? {
        val label = normalizeLabel(mood) ?: return null
        return record.copy(mood = label, note = note.trim()).touched(clock) as MoodRecord
    }

    /** 可选的标签：预设在前，其后是用过的自定义标签（按最近使用排序，去重）。 */
    fun labels(history: List<MoodRecord>): List<String> {
        val custom = history
            .sortedByDescending { it.meta.createdAt }
            .map { it.mood }
            .filter { it !in PRESETS }
            .distinct()
        return PRESETS + custom
    }

    /** 去掉首尾空白，限制长度；空白返回 null。 */
    fun normalizeLabel(input: String): String? = input.trim().take(MAX_LABEL_LENGTH).ifEmpty { null }
}
