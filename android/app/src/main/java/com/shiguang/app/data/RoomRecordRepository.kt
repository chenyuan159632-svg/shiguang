package com.shiguang.app.data

import com.shiguang.app.data.backup.BackupFormat
import com.shiguang.app.data.db.RecordDao
import com.shiguang.app.data.db.TrashEntity
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.TrashedRecord
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.SystemClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/** [clock] 只用来记下删除的时间。 */
class RoomRecordRepository(private val dao: RecordDao, private val clock: AppClock = SystemClock) : RecordRepository {
    override fun observeDay(day: LocalDate): Flow<List<Record>> =
        dao.observeDay(day.toString()).map { rows -> rows.map(RecordMapper::toRecord) }

    override fun observeRange(from: LocalDate, until: LocalDate): Flow<List<Record>> =
        dao.observeRange(from.toString(), until.toString()).map { rows -> rows.map(RecordMapper::toRecord) }

    override fun observeKind(kind: RecordKind): Flow<List<Record>> =
        dao.observeKind(kind.name).map { rows -> rows.map(RecordMapper::toRecord) }

    override fun observeOpenPlans(from: LocalDate, until: LocalDate): Flow<List<PlanRecord>> =
        dao.observeOpenPlans(from.toString(), until.toString())
            .map { rows -> rows.map { RecordMapper.toRecord(it) as PlanRecord } }

    override suspend fun get(id: String): Record? = dao.get(id)?.let(RecordMapper::toRecord)

    override suspend fun save(record: Record) = dao.save(RecordMapper.toEntity(record))

    override suspend fun delete(id: String) {
        val row = dao.get(id) ?: return
        val record = RecordMapper.toRecord(row)
        dao.moveToTrash(TrashEntity(id, clock.now().toEpochMilli(), BackupFormat.recordToJson(record).toString()))
    }

    override fun observeAll(): Flow<List<Record>> = dao.observeAll().map { rows -> rows.map(RecordMapper::toRecord) }

    override suspend fun all(): List<Record> = dao.all().map(RecordMapper::toRecord)

    override suspend fun insertAll(records: List<Record>) = dao.insertAll(records.map(RecordMapper::toEntity))

    override suspend fun deleteAll(ids: List<String>) = dao.deleteAll(ids)

    override fun observeTrash(): Flow<List<TrashedRecord>> =
        dao.observeTrash().map { rows -> rows.map { TrashedRecord(parse(it), Instant.ofEpochMilli(it.deletedAt)) } }

    override suspend fun trashed(): List<Record> = dao.allTrash().map(::parse)

    override suspend fun restore(id: String) {
        val entry = dao.getTrash(id) ?: return
        dao.restoreFromTrash(RecordMapper.toEntity(parse(entry)))
    }

    override suspend fun deleteForever(id: String) = dao.deleteTrash(id)

    override suspend fun emptyTrash() = dao.emptyTrash()

    override suspend fun purgeTrash(before: Instant): Int = dao.purgeTrash(before.toEpochMilli())

    private fun parse(entry: TrashEntity): Record = BackupFormat.recordFromJson(JSONObject(entry.record), 0)
}
