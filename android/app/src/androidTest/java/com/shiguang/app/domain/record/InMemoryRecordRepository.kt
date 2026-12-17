package com.shiguang.app.domain.record

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/** 界面测试用的内存存储，排序规则与 Room 实现一致；[failSaves] 用于模拟写入失败。 */
class InMemoryRecordRepository(initial: List<Record> = emptyList()) : RecordRepository {
    private val all = MutableStateFlow(initial.associateBy { it.meta.id })
    private val trash = MutableStateFlow<Map<String, TrashedRecord>>(emptyMap())
    var failSaves = false

    val snapshot: List<Record> get() = all.value.values.toList()

    override fun observeDay(day: LocalDate): Flow<List<Record>> =
        all.map { map -> map.values.filter { it.meta.day == day }.sortedBy { it.meta.createdAt } }

    override fun observeRange(from: LocalDate, until: LocalDate): Flow<List<Record>> =
        all.map { map ->
            map.values.filter { it.meta.day >= from && it.meta.day < until }
                .sortedWith(compareByDescending<Record> { it.meta.day }.thenBy { it.meta.createdAt })
        }

    override fun observeKind(kind: RecordKind): Flow<List<Record>> =
        all.map { map ->
            map.values.filter { it.kind == kind }
                .sortedWith(compareByDescending<Record> { it.meta.day }.thenByDescending { it.meta.createdAt })
        }

    override fun observeOpenPlans(from: LocalDate, until: LocalDate): Flow<List<PlanRecord>> =
        all.map { map ->
            map.values.filterIsInstance<PlanRecord>()
                .filter { !it.done && it.meta.day >= from && it.meta.day < until }
                .sortedWith(compareByDescending<PlanRecord> { it.meta.day }.thenBy { it.meta.createdAt })
        }

    override suspend fun get(id: String): Record? = all.value[id]

    override suspend fun save(record: Record) {
        if (failSaves) throw IOException("模拟写入失败")
        all.update { it + (record.meta.id to record) }
        trash.update { it - record.meta.id }
    }

    override suspend fun delete(id: String) {
        val record = all.value[id] ?: return
        trash.update { it + (id to TrashedRecord(record, Instant.parse("2026-10-25T01:00:00Z"))) }
        all.update { it - id }
    }

    override fun observeAll(): Flow<List<Record>> =
        all.map { map ->
            map.values.sortedWith(compareByDescending<Record> { it.meta.day }.thenByDescending { it.meta.createdAt })
        }

    override suspend fun all(): List<Record> = snapshot

    override suspend fun insertAll(records: List<Record>) {
        if (failSaves) throw IOException("模拟写入失败")
        val existing = all.value
        require(records.none { it.meta.id in existing }) { "id 已存在" }
        all.update { it + records.associateBy { r -> r.meta.id } }
    }

    override suspend fun deleteAll(ids: List<String>) {
        all.update { it - ids.toSet() }
    }

    override fun observeTrash(): Flow<List<TrashedRecord>> = trash.map { it.values.sortedByDescending { t -> t.deletedAt } }

    override suspend fun trashed(): List<Record> = trash.value.values.map { it.record }

    override suspend fun restore(id: String) {
        val entry = trash.value[id] ?: return
        all.update { it + (id to entry.record) }
        trash.update { it - id }
    }

    override suspend fun deleteForever(id: String) {
        trash.update { it - id }
    }

    override suspend fun emptyTrash() {
        trash.value = emptyMap()
    }

    override suspend fun purgeTrash(before: Instant): Int {
        val old = trash.value.filterValues { it.deletedAt < before }
        trash.update { it - old.keys }
        return old.size
    }
}
