package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock

/**
 * 思想随笔：标题可空，正文为主，可以带照片；边写边自动保存。
 * 标题、正文与照片都为空时不保存——清空一篇已有的随笔不会删除它，删除需在列表中明确操作。
 */
object Essays {
    fun isEmpty(title: String, body: String, attachments: List<String> = emptyList()) =
        title.isBlank() && body.isBlank() && attachments.isEmpty()

    /**
     * 生成本次要保存的随笔：[meta] 为空表示新随笔（首次保存时才分配 id 与创建时间）。
     * 正文保留原样（只去掉末尾空白），以免打断正在输入的段落格式。
     */
    fun draft(
        meta: RecordMeta?,
        title: String,
        body: String,
        clock: AppClock,
        attachments: List<String> = emptyList(),
    ): EssayRecord? {
        if (isEmpty(title, body, attachments)) return null
        val now = clock.now()
        val m = meta?.copy(updatedAt = now) ?: RecordMeta.new(clock)
        return EssayRecord(m, body.trimEnd(), title.optional(), attachments)
    }
}
