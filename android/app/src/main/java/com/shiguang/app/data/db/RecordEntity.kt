package com.shiguang.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 五类记录共用一张表：公共列 + 各类型的专属列（不适用时为空）。
 * 一张表让「某天的全部记录」「时光回顾」这类跨类型查询保持简单。
 * 列含义：
 * - body：计划内容 / 灵光内容 / 金句原文 / 情绪文字 / 随笔正文
 * - title：随笔标题；source、reflection：金句出处与感悟；category：金句与灵光的分类；mood：情绪标签；done_at：计划完成时间
 * - attachments：随笔附件的文件名，一行一个，按加入先后
 */
@Entity(
    tableName = "records",
    indices = [Index("day"), Index("kind", "day")],
)
data class RecordEntity(
    @PrimaryKey val id: String,
    val kind: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** 本地日期 YYYY-MM-DD，字符串顺序即时间顺序。 */
    val day: String,
    val body: String,
    val title: String? = null,
    val source: String? = null,
    val reflection: String? = null,
    val mood: String? = null,
    @ColumnInfo(name = "done_at") val doneAt: Long? = null,
    /** 第 2 版新增。 */
    val category: String? = null,
    /** 第 3 版新增；没有附件时为空。 */
    val attachments: String? = null,
    @ColumnInfo(name = "plan_type") val planType: String? = null,
    @ColumnInfo(name = "start_date") val startDate: String? = null,
    @ColumnInfo(name = "end_date") val endDate: String? = null,
    @ColumnInfo(name = "plan_status") val planStatus: String? = null,
    @ColumnInfo(name = "plan_description") val planDescription: String? = null,
    @ColumnInfo(name = "parent_id") val parentId: String? = null,
    @ColumnInfo(name = "original_start_date") val originalStartDate: String? = null,
    @ColumnInfo(name = "original_end_date") val originalEndDate: String? = null,
    @ColumnInfo(name = "reminder_at") val reminderAt: Long? = null,
    @ColumnInfo(name = "priority") val priority: Int? = null,
    @ColumnInfo(name = "plan_note") val planNote: String? = null,
)
