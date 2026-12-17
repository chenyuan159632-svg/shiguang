package com.shiguang.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 第 6 版新增：同步用的「云端已知状态」，一条记录一行，只存时间戳，不存记录内容。
 * - `synced_updated_at`：云端那份内容的 updatedAt；为空表示云端没有内容版本；
 * - `remote_deleted_at`：云端删除标记的时间；为空表示云端没有删除标记；
 * - `synced_at`：最后一次确认的时间。
 * 三者都为空的行没有意义，会在同步时顺手清掉（见 SyncJournal）。
 */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "synced_updated_at") val syncedUpdatedAt: Long? = null,
    @ColumnInfo(name = "remote_deleted_at") val remoteDeletedAt: Long? = null,
    @ColumnInfo(name = "synced_at") val syncedAt: Long? = null,
)

/**
 * 第 6 版新增：已经上传到哪个账号的哪个附件。附件文件名是随机 UUID，内容不会变，
 * 所以同名即同一份，上传一次就够；换了账号（[uid] 不同）要重新上传。
 */
@Entity(tableName = "attachment_sync", primaryKeys = ["name", "uid"])
data class AttachmentSyncEntity(
    val name: String,
    val uid: String,
    val bytes: Long,
    @ColumnInfo(name = "uploaded_at") val uploadedAt: Long,
)
