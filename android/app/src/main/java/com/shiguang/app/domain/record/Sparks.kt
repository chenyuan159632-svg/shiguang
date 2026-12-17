package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock

object Sparks {
    /** 固定的三个分类，不做自定义；名称随记录写入数据库与导出文件。 */
    val CATEGORIES = listOf("生活", "工作", "创意")

    /** 由输入创建一条灵光：去掉首尾空白；内容为空时返回 null，不保存空记录。不认识的分类按未分类处理。 */
    fun create(input: String, clock: AppClock, category: String? = null): SparkRecord? {
        val text = input.trim()
        if (text.isEmpty()) return null
        return SparkRecord(RecordMeta.new(clock), text, category?.takeIf { it in CATEGORIES })
    }
}
