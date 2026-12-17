package com.shiguang.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 「最近删除」：删掉的记录先放在这里，[deletedAt] 之后保留 30 天。
 * [record] 是删除前的记录，用备份的 JSON 格式保存（字段名可读，records 表以后加列也不用改这张表）。
 * 第 4 版新增。
 */
@Entity(tableName = "trash", indices = [Index("deleted_at")])
data class TrashEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
    val record: String,
)
