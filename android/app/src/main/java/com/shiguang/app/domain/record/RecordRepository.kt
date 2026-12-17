package com.shiguang.app.domain.record

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

/** 「最近删除」里的一条：删除前的记录原样，以及删除的时间。 */
data class TrashedRecord(val record: Record, val deletedAt: Instant)

/** 记录的唯一存取入口；界面只经由它读写，不直接接触数据库。 */
interface RecordRepository {
    /** 某一天的全部记录，按创建时间先后。 */
    fun observeDay(day: LocalDate): Flow<List<Record>>

    /** [from]（含）到 [until]（不含）之间的全部记录：日期近的在前，同一天按创建先后。 */
    fun observeRange(from: LocalDate, until: LocalDate): Flow<List<Record>>

    /** 某一类的全部记录，最新的在前。 */
    fun observeKind(kind: RecordKind): Flow<List<Record>>

    /** [from]（含）到 [until]（不含）之间未完成的计划：日期近的在前，同一天按创建先后。 */
    fun observeOpenPlans(from: LocalDate, until: LocalDate): Flow<List<PlanRecord>>

    suspend fun get(id: String): Record?

    /** 新建或覆盖（按 id）。时间戳由调用方维护，见 [touched]。「最近删除」里同 id 的那条随之移除（撤销删除就是再保存一次）。 */
    suspend fun save(record: Record)

    /** 删除：移进「最近删除」，保留一段时间后才真正清除（见 [purgeTrash]）。 */
    suspend fun delete(id: String)

    /** 全部记录，日期近的在前、同一天新的在前（记录页用）。 */
    fun observeAll(): Flow<List<Record>>

    /** 全部记录（导出用），顺序不保证。 */
    suspend fun all(): List<Record>

    /**
     * 一次写入多条新记录（导入用）：在一个事务里完成，任何一条失败（包括 id 已存在）就全部不写。
     */
    suspend fun insertAll(records: List<Record>)

    /** 一次删除多条（撤销导入用），在一个事务里完成；直接删除，不进「最近删除」。 */
    suspend fun deleteAll(ids: List<String>)

    /** 「最近删除」，最近删的在前。 */
    fun observeTrash(): Flow<List<TrashedRecord>>

    /** 「最近删除」里的全部记录（清理附件文件时用来判断哪些还有人引用）。 */
    suspend fun trashed(): List<Record>

    /** 从「最近删除」放回原处。 */
    suspend fun restore(id: String)

    /** 从「最近删除」里彻底删掉一条。 */
    suspend fun deleteForever(id: String)

    /** 清空「最近删除」。 */
    suspend fun emptyTrash()

    /** 彻底清除 [before] 之前删除的记录，返回清除的条数。 */
    suspend fun purgeTrash(before: Instant): Int
}
