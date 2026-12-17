package com.shiguang.app.data.sync

import android.content.SharedPreferences
import androidx.core.content.edit
import com.shiguang.app.data.db.AttachmentSyncEntity
import com.shiguang.app.data.db.SyncDao
import com.shiguang.app.data.db.SyncStateEntity
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.RecordMark
import java.time.Instant

/**
 * 一次同步要记住的账号级状态：当前同步的账号、云端游标、上次同步时间与条数。
 * 不进数据库（数据库只放记录），也不进备份、不进日志。
 *
 * 刻意不存邮箱：邮箱由登录 SDK 自己保存，这里只留 [uid] 用于「换了账号」的判断。
 */
data class JournalMeta(
    val uid: String? = null,
    val cursor: String? = null,
    val lastSyncAt: Instant? = null,
    val pushed: Int = 0,
    val pulled: Int = 0,
    val deleted: Int = 0,
    val attachments: Int = 0,
    val conflicts: Int = 0,
    val keptLocal: Int = 0,
    val tookCloud: Int = 0,
    val deletedLocal: Int = 0,
    val keptOverDeletion: Int = 0,
    val lastFailure: CloudFailure? = null,
    /** 设置最后一次与云端对齐的时间；为空表示这个账号还没同步过设置。 */
    val settingsAt: Instant? = null,
)

/**
 * 「云端已知状态」的本机记账。同步靠它判断哪一条是本机改的、哪一条是云端改的，
 * 也靠它认出本机的删除（数据库里已经没有这一条，但账上记着它曾在云端）。
 */
interface SyncJournal {
    suspend fun marks(): Map<String, RecordMark>

    suspend fun mark(id: String): RecordMark?

    suspend fun save(id: String, mark: RecordMark)

    suspend fun forget(ids: Collection<String>)

    /** 换账号或退出登录后清空：别人的云端状态不能用来判断本机数据。 */
    suspend fun reset()

    fun meta(): JournalMeta

    fun saveMeta(meta: JournalMeta)

    /** 这个账号已经传上去的附件名，避免每次同步都重传照片。 */
    suspend fun uploaded(uid: String): Set<String>

    suspend fun markUploaded(uid: String, name: String, bytes: Long)
}

/**
 * 存在两个地方：[SyncDao] 存每一条记录的记账（跟记录同生命周期，不能丢），
 * 单独的偏好文件存账号与最近一次同步结果。键名与 [com.shiguang.app.data.settings.AppSettings] 分开，
 * 免得清设置时顺手清掉同步状态。
 */
class RoomSyncJournal(
    private val dao: SyncDao,
    private val prefs: SharedPreferences,
    private val clock: AppClock,
) : SyncJournal {

    override suspend fun marks(): Map<String, RecordMark> =
        dao.all().associate { it.id to it.toMark() }

    override suspend fun mark(id: String): RecordMark? = dao.get(id)?.toMark()

    override suspend fun save(id: String, mark: RecordMark) {
        dao.save(
            SyncStateEntity(
                id = id,
                syncedUpdatedAt = mark.syncedUpdatedAt?.toEpochMilli(),
                remoteDeletedAt = mark.remoteDeletedAt?.toEpochMilli(),
                syncedAt = mark.syncedAt?.toEpochMilli(),
            ),
        )
    }

    override suspend fun forget(ids: Collection<String>) {
        if (ids.isNotEmpty()) dao.forgetAll(ids.toList())
    }

    override suspend fun reset() {
        dao.clear()
        dao.clearAttachments()
        saveMeta(JournalMeta())
    }

    override fun meta(): JournalMeta = JournalMeta(
        uid = prefs.getString(KEY_UID, null),
        cursor = prefs.getString(KEY_CURSOR, null),
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L).takeIf { it > 0L }?.let(Instant::ofEpochMilli),
        pushed = prefs.getInt(KEY_PUSHED, 0),
        pulled = prefs.getInt(KEY_PULLED, 0),
        deleted = prefs.getInt(KEY_DELETED, 0),
        attachments = prefs.getInt(KEY_ATTACHMENTS, 0),
        conflicts = prefs.getInt(KEY_CONFLICTS, 0),
        keptLocal = prefs.getInt(KEY_KEPT_LOCAL, 0),
        tookCloud = prefs.getInt(KEY_TOOK_CLOUD, 0),
        deletedLocal = prefs.getInt(KEY_DELETED_LOCAL, 0),
        keptOverDeletion = prefs.getInt(KEY_KEPT_OVER_DELETION, 0),
        lastFailure = prefs.getString(KEY_FAILURE, null)?.let { name ->
            CloudFailure.entries.find { it.name == name }
        },
        settingsAt = prefs.getLong(KEY_SETTINGS_AT, 0L).takeIf { it > 0L }?.let(Instant::ofEpochMilli),
    )

    override fun saveMeta(meta: JournalMeta) {
        prefs.edit {
            putString(KEY_UID, meta.uid)
            putString(KEY_CURSOR, meta.cursor)
            putLong(KEY_LAST_SYNC, meta.lastSyncAt?.toEpochMilli() ?: 0L)
            putInt(KEY_PUSHED, meta.pushed)
            putInt(KEY_PULLED, meta.pulled)
            putInt(KEY_DELETED, meta.deleted)
            putInt(KEY_ATTACHMENTS, meta.attachments)
            putInt(KEY_CONFLICTS, meta.conflicts)
            putInt(KEY_KEPT_LOCAL, meta.keptLocal)
            putInt(KEY_TOOK_CLOUD, meta.tookCloud)
            putInt(KEY_DELETED_LOCAL, meta.deletedLocal)
            putInt(KEY_KEPT_OVER_DELETION, meta.keptOverDeletion)
            putString(KEY_FAILURE, meta.lastFailure?.name)
            putLong(KEY_SETTINGS_AT, meta.settingsAt?.toEpochMilli() ?: 0L)
        }
    }

    override suspend fun uploaded(uid: String): Set<String> =
        dao.attachments(uid).map { it.name }.toSet()

    override suspend fun markUploaded(uid: String, name: String, bytes: Long) {
        dao.saveAttachment(
            AttachmentSyncEntity(name = name, uid = uid, bytes = bytes, uploadedAt = clock.now().toEpochMilli()),
        )
    }

    private fun SyncStateEntity.toMark() = RecordMark(
        syncedUpdatedAt = syncedUpdatedAt?.let(Instant::ofEpochMilli),
        remoteDeletedAt = remoteDeletedAt?.let(Instant::ofEpochMilli),
        syncedAt = syncedAt?.let(Instant::ofEpochMilli),
    )

    companion object {
        /** 单独的偏好文件；清「设置」不会顺手清掉同步进度。 */
        const val FILE_NAME = "sync-journal"

        private const val KEY_UID = "uid"
        private const val KEY_CURSOR = "cursor"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_PUSHED = "pushed"
        private const val KEY_PULLED = "pulled"
        private const val KEY_DELETED = "deleted"
        private const val KEY_ATTACHMENTS = "attachments"
        private const val KEY_CONFLICTS = "conflicts"
        private const val KEY_KEPT_LOCAL = "kept_local"
        private const val KEY_TOOK_CLOUD = "took_cloud"
        private const val KEY_DELETED_LOCAL = "deleted_local"
        private const val KEY_KEPT_OVER_DELETION = "kept_over_deletion"
        private const val KEY_FAILURE = "last_failure"
        private const val KEY_SETTINGS_AT = "settings_at"
    }
}
