package com.shiguang.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordDao {
    @Query("SELECT * FROM records WHERE day = :day ORDER BY created_at ASC")
    fun observeDay(day: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE day >= :from AND day < :until ORDER BY day DESC, created_at ASC")
    fun observeRange(from: String, until: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE kind = :kind ORDER BY day DESC, created_at DESC")
    fun observeKind(kind: String): Flow<List<RecordEntity>>

    @Query(
        "SELECT * FROM records WHERE kind = 'Plan' AND done_at IS NULL AND day >= :from AND day < :until " +
            "ORDER BY day DESC, created_at ASC",
    )
    fun observeOpenPlans(from: String, until: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun get(id: String): RecordEntity?

    @Upsert
    suspend fun upsert(record: RecordEntity)

    /** 保存一条记录；「最近删除」里同 id 的那条一并移除（撤销删除、从备份导入后都不再留在那里）。 */
    @Transaction
    suspend fun save(record: RecordEntity) {
        upsert(record)
        deleteTrash(record.id)
    }

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM records")
    suspend fun all(): List<RecordEntity>

    @Query("SELECT * FROM records ORDER BY day DESC, created_at DESC")
    fun observeAll(): Flow<List<RecordEntity>>

    /** 整批在一个事务里；id 已存在即失败并回滚整批，不会覆盖已有记录。 */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecords(records: List<RecordEntity>)

    /** 导入：整批写入，并把「最近删除」里同 id 的移除；任何一步失败整批回滚。 */
    @Transaction
    suspend fun insertAll(records: List<RecordEntity>) {
        insertRecords(records)
        records.map { it.id }.chunked(500).forEach { deleteTrashIds(it) }
    }

    @Query("DELETE FROM records WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<String>)

    // ---- 最近删除 ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrash(entry: TrashEntity)

    @Query("DELETE FROM trash WHERE id = :id")
    suspend fun deleteTrash(id: String)

    @Query("DELETE FROM trash WHERE id IN (:ids)")
    suspend fun deleteTrashIds(ids: List<String>)

    @Query("SELECT * FROM trash WHERE id = :id")
    suspend fun getTrash(id: String): TrashEntity?

    @Query("SELECT * FROM trash ORDER BY deleted_at DESC")
    fun observeTrash(): Flow<List<TrashEntity>>

    @Query("SELECT * FROM trash")
    suspend fun allTrash(): List<TrashEntity>

    @Query("DELETE FROM trash")
    suspend fun emptyTrash()

    @Query("DELETE FROM trash WHERE deleted_at < :before")
    suspend fun purgeTrash(before: Long): Int

    /** 删除：记录移进「最近删除」，在一个事务里完成。 */
    @Transaction
    suspend fun moveToTrash(entry: TrashEntity) {
        insertTrash(entry)
        delete(entry.id)
    }

    /** 恢复：放回 records 表并从「最近删除」移除，在一个事务里完成。 */
    @Transaction
    suspend fun restoreFromTrash(record: RecordEntity) {
        upsert(record)
        deleteTrash(record.id)
    }

    /** 分批删除（SQLite 单条语句的参数个数有上限），整体在一个事务里。 */
    @Transaction
    suspend fun deleteAll(ids: List<String>) {
        ids.chunked(500).forEach { deleteIds(it) }
    }
}
