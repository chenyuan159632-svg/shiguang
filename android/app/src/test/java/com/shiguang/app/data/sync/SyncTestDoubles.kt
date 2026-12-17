package com.shiguang.app.data.sync

import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.record.TrashedRecord
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.CloudPull
import com.shiguang.app.domain.sync.CloudPush
import com.shiguang.app.domain.sync.CloudRecord
import com.shiguang.app.domain.sync.PushRejection
import com.shiguang.app.domain.sync.RecordMark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * 测试替身：内存里的记录、记账、云端与附件。
 * 都只用 java.io 与内存，能在电脑上跑，不碰数据库、不碰网络、不碰 Android。
 */

/** 与 RoomRecordRepository 行为一致的记录仓库：删除进「最近删除」，save 会顺手清掉同 id 的删除记录。 */
class MemoryRecords(initial: List<Record> = emptyList()) : RecordRepository {

    private val records = LinkedHashMap<String, Record>()
    private val trash = LinkedHashMap<String, TrashedRecord>()

    init {
        initial.forEach { records[it.meta.id] = it }
    }

    val snapshot: List<Record> get() = records.values.toList()

    val trashedRecords: List<Record> get() = trash.values.map { it.record }

    fun has(id: String): Boolean = id in records

    override fun observeDay(day: LocalDate): Flow<List<Record>> =
        MutableStateFlow(records.values.filter { it.meta.day == day }.sortedBy { it.meta.createdAt })

    override fun observeRange(from: LocalDate, until: LocalDate): Flow<List<Record>> =
        MutableStateFlow(records.values.filter { !it.meta.day.isBefore(from) && it.meta.day.isBefore(until) })

    override fun observeKind(kind: RecordKind): Flow<List<Record>> =
        MutableStateFlow(records.values.filter { it.kind == kind }.sortedByDescending { it.meta.updatedAt })

    override fun observeOpenPlans(from: LocalDate, until: LocalDate): Flow<List<PlanRecord>> =
        MutableStateFlow(
            records.values.filterIsInstance<PlanRecord>()
                .filter { !it.done && !it.meta.day.isBefore(from) && it.meta.day.isBefore(until) },
        )

    override suspend fun get(id: String): Record? = records[id]

    override suspend fun save(record: Record) {
        records[record.meta.id] = record
        trash.remove(record.meta.id)
    }

    override suspend fun delete(id: String) {
        val record = records.remove(id) ?: return
        trash[id] = TrashedRecord(record, Instant.parse("2026-10-25T01:00:00Z"))
    }

    override fun observeAll(): Flow<List<Record>> = MutableStateFlow(records.values.toList())

    override suspend fun all(): List<Record> = records.values.toList()

    override suspend fun insertAll(records: List<Record>) {
        records.forEach { require(it.meta.id !in this.records) { "id 已存在：${it.meta.id}" } }
        records.forEach { this.records[it.meta.id] = it }
    }

    override suspend fun deleteAll(ids: List<String>) {
        ids.forEach {
            records.remove(it)
            trash.remove(it)
        }
    }

    override fun observeTrash(): Flow<List<TrashedRecord>> = MutableStateFlow(trash.values.toList())

    override suspend fun trashed(): List<Record> = trash.values.map { it.record }

    override suspend fun restore(id: String) {
        val record = trash.remove(id)?.record ?: return
        records[id] = record
    }

    override suspend fun deleteForever(id: String) {
        trash.remove(id)
    }

    override suspend fun emptyTrash() {
        trash.clear()
    }

    override suspend fun purgeTrash(before: Instant): Int {
        val expired = trash.filterValues { it.deletedAt < before }.keys
        expired.forEach { trash.remove(it) }
        return expired.size
    }
}

/** 内存记账：跟 RoomSyncJournal 的接口一样，只是不落盘。 */
class MemoryJournal : SyncJournal {

    private val marks = LinkedHashMap<String, RecordMark>()
    private val uploads = mutableMapOf<String, MutableSet<String>>()

    var state = JournalMeta()
    var resets = 0
        private set

    override suspend fun marks(): Map<String, RecordMark> = marks.toMap()

    override suspend fun mark(id: String): RecordMark? = marks[id]

    override suspend fun save(id: String, mark: RecordMark) {
        marks[id] = mark
    }

    override suspend fun forget(ids: Collection<String>) {
        ids.forEach { marks.remove(it) }
    }

    override suspend fun reset() {
        marks.clear()
        uploads.clear()
        state = JournalMeta()
        resets++
    }

    override fun meta(): JournalMeta = state

    override fun saveMeta(meta: JournalMeta) {
        state = meta
    }

    override suspend fun uploaded(uid: String): Set<String> = uploads[uid]?.toSet() ?: emptySet()

    override suspend fun markUploaded(uid: String, name: String, bytes: Long) {
        uploads.getOrPut(uid) { mutableSetOf() } += name
    }
}

/**
 * 内存云端。push 的约定跟真实后端一致：云端已有更新的版本时拒绝并带回云端版本，
 * 不覆盖——这样「先上传本机、再拉取合并」的顺序才有意义。
 */
class MemoryCloud : CloudStore {

    val items = LinkedHashMap<String, CloudRecord>()

    var pushes = 0
        private set

    /** 设成某个失败原因后，下一次 push/pull 会抛错（模拟断网、超配额）。 */
    var failWith: CloudException? = null

    override suspend fun pull(uid: String, cursor: String?): CloudPull {
        failWith?.let { throw it }
        return CloudPull(items.values.toList(), cursor = null)
    }

    override suspend fun push(uid: String, items: List<CloudRecord>): CloudPush {
        failWith?.let { throw it }
        pushes++
        val accepted = mutableListOf<String>()
        val rejected = mutableListOf<PushRejection>()
        items.forEach { item ->
            val existing = this.items[item.id]
            if (existing != null && existing.changedAt > item.changedAt) {
                rejected += PushRejection(item.id, existing)
            } else {
                this.items[item.id] = item
                accepted += item.id
            }
        }
        return CloudPush(accepted, rejected)
    }
}

/** 内存登录：密码固定 12345678，用来测「登录后才同步」与「退出登录不动本机数据」。 */
class MemoryAuth(initial: Account? = null) : CloudAuth {

    private val _account = MutableStateFlow(initial)

    override val availability: CloudAvailability = CloudAvailability.Ready

    override val account: StateFlow<Account?> = _account

    /** 每次登录/注册尝试留下的邮箱，断言「传下去的是规范化之后的地址」。 */
    val attempted = mutableListOf<String>()

    val resetSent = mutableListOf<String>()

    var signOuts = 0
        private set

    var failWith: CloudException? = null

    /** 注册后云端是否要求先确认邮箱（默认立刻建立会话，测试里更省事）。 */
    var signUpNeedsConfirmation = false

    override suspend fun signIn(email: String, password: String): Account {
        failWith?.let { throw it }
        attempted += email
        if (password != PASSWORD) throw CloudException(CloudFailure.InvalidCredentials, "密码不对")
        return Account("uid-1", email).also { _account.value = it }
    }

    override suspend fun signUp(email: String, password: String): SignUpOutcome {
        failWith?.let { throw it }
        attempted += email
        if (signUpNeedsConfirmation) return SignUpOutcome.ConfirmationSent
        Account("uid-1", email).also { _account.value = it }
        return SignUpOutcome.SessionStarted
    }

    override suspend fun sendResetEmail(email: String) {
        failWith?.let { throw it }
        resetSent += email
    }

    override suspend fun signOut() {
        signOuts++
        _account.value = null
    }

    companion object {
        const val PASSWORD = "12345678"
    }
}

/** 记账用的排队器：不真的排 WorkManager，只数次数。 */
class RecordingScheduler : SyncScheduler {

    var enqueued = 0
        private set

    var cancelled = 0
        private set

    override fun enqueue() {
        enqueued++
    }

    override fun cancel() {
        cancelled++
    }
}

/** 内存附件库：按 `uid/名字` 存，模拟用户私有路径。 */
class MemoryFiles : CloudFiles {

    val stored = LinkedHashMap<String, ByteArray>()

    var downloads = 0
        private set

    override suspend fun upload(uid: String, name: String, file: File) {
        stored["$uid/$name"] = file.readBytes()
    }

    override suspend fun download(uid: String, name: String, target: File) {
        val bytes = stored["$uid/$name"]
            ?: throw CloudException(CloudFailure.Unavailable, "云端没有这个附件")
        target.parentFile?.mkdirs()
        target.writeBytes(bytes)
        downloads++
    }
}
