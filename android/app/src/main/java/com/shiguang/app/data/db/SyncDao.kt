package com.shiguang.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** 同步状态与附件上传记录的读写。只由 data/sync 使用，界面不直接接触。 */
@Dao
interface SyncDao {

    @Query("SELECT * FROM sync_state")
    suspend fun all(): List<SyncStateEntity>

    @Query("SELECT * FROM sync_state WHERE id = :id")
    suspend fun get(id: String): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entry: SyncStateEntity)

    @Query("DELETE FROM sync_state WHERE id = :id")
    suspend fun forget(id: String)

    @Query("DELETE FROM sync_state WHERE id IN (:ids)")
    suspend fun forgetAll(ids: List<String>)

    @Query("DELETE FROM sync_state")
    suspend fun clear()

    @Query("SELECT * FROM attachment_sync WHERE uid = :uid")
    suspend fun attachments(uid: String): List<AttachmentSyncEntity>

    @Query("DELETE FROM attachment_sync")
    suspend fun clearAttachments()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAttachment(entry: AttachmentSyncEntity)
}
