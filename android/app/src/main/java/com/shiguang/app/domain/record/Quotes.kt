package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock
import java.time.LocalDate
import kotlin.random.Random

/**
 * 金句：原文必填；出处、感悟与分类可空，空白视为没有。
 * 分类 = 预设的 3 个 + 用户自己起过的（从已有记录中取）；自定义分类不单独存表，随记录保存。
 */
object Quotes {
    val PRESET_CATEGORIES = listOf("生活", "成长", "治愈")
    const val MAX_CATEGORY_LENGTH = 6

    fun create(text: String, source: String, reflection: String, clock: AppClock, category: String? = null): QuoteRecord? {
        val body = text.trim().ifEmpty { return null }
        return QuoteRecord(RecordMeta.new(clock), body, source.optional(), reflection.optional(), normalizeCategory(category))
    }

    /** 修改内容；原文清空时返回 null（不允许把金句改成空的）。 */
    fun edit(
        quote: QuoteRecord,
        text: String,
        source: String,
        reflection: String,
        clock: AppClock,
        category: String? = quote.category,
    ): QuoteRecord? {
        val body = text.trim().ifEmpty { return null }
        return quote.copy(
            text = body,
            source = source.optional(),
            reflection = reflection.optional(),
            category = normalizeCategory(category),
        ).touched(clock) as QuoteRecord
    }

    /** 可选的分类：预设在前，其后是用过的自定义分类（按最早使用排序，去重，位置稳定）。 */
    fun categories(history: List<QuoteRecord>): List<String> {
        val custom = history
            .sortedBy { it.meta.createdAt }
            .mapNotNull { it.category }
            .filter { it !in PRESET_CATEGORIES }
            .distinct()
        return PRESET_CATEGORIES + custom
    }

    /** 去掉首尾空白，限制长度；空白或 null 返回 null（未分类）。 */
    fun normalizeCategory(input: String?): String? = input?.trim()?.take(MAX_CATEGORY_LENGTH)?.ifEmpty { null }

    /**
     * 今日一句：从内置句子和用户收下的句子里选。
     * 按日期决定，同一天总是同一句；内置句子按顺序循环，大约一半的日子换成用户自己的句子。
     */
    fun daily(day: LocalDate, builtIn: List<String>, mine: List<QuoteRecord>): String {
        val epochDay = day.toEpochDay()
        val random = Random(epochDay)
        if (mine.isNotEmpty() && random.nextBoolean()) {
            return mine.sortedBy { it.meta.createdAt }[random.nextInt(mine.size)].text
        }
        return builtIn[Math.floorMod(epochDay, builtIn.size.toLong()).toInt()]
    }
}

internal fun String.optional(): String? = trim().ifEmpty { null }
