package com.shiguang.app.data.sync

import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.CloudRecord
import com.shiguang.app.domain.sync.Conflict
import com.shiguang.app.domain.sync.ConflictResolution
import com.shiguang.app.domain.sync.ConflictPolicy
import com.shiguang.app.domain.sync.RecordMark
import com.shiguang.app.domain.sync.SyncAction
import com.shiguang.app.domain.sync.SyncSummary
import com.shiguang.app.domain.time.AppClock

/**
 * 同步的全部逻辑。不依赖任何具体后端：只知道 [CloudStore]、[CloudFiles] 与 [SyncJournal] 三个接口，
 * 后端换掉时这里一行都不用改。
 *
 * 一次同步的顺序是固定的，每一步都可单独测：
 * 1. 换了账号先确认（[confirmedNewAccount]）；首次同步先给本机留一份完整备份。
 * 2. 云端 → 本机：逐条按 [ConflictPolicy] 判断，采用云端或保留本机，冲突结果记在 [SyncSummary.conflicts]。
 *    先拉后推，是为了知道「两边都改过」——只推的话看不到云端那一份，就报不出冲突。
 * 3. 本机 → 云端：本机改过的上传，本机删掉的传墓碑。云端更新的会被拒绝并附上云端版本。
 * 4. 附件：先补下本机缺的，再把没传过的传上去。
 * 5. 设置：外观与提醒按时间较晚的一方同步（失败不影响记录）。
 * 6. 记下这次的结果（时间、条数、冲突），供设置页显示。
 */
class SyncEngine(
    private val records: RecordRepository,
    private val journal: SyncJournal,
    private val cloud: CloudStore,
    private val files: CloudFiles,
    private val attachments: AttachmentStore,
    private val clock: AppClock,
    private val snapshot: LocalSnapshot = NoSnapshot,
    private val settings: SettingsSync? = null,
) {

    /**
     * @param confirmedNewAccount 本机同步过另一个账号时，必须由用户明确同意才能把本机数据传到新账号；
     *   否则抛 [CloudFailure.NeedsConfirmation]，一条都不会动。
     */
    suspend fun sync(account: Account, confirmedNewAccount: Boolean = false): SyncSummary {
        val start = journal.meta()
        val switched = start.uid != null && start.uid != account.uid
        if (switched && !confirmedNewAccount) {
            throw CloudException(
                CloudFailure.NeedsConfirmation,
                "本机已经同步过另一个账号（${start.uid}），需要用户确认是否把本机记录传到新账号",
            )
        }
        val first = start.uid == null || switched
        if (switched) {
            // 别人的同步进度不能用来判断本机数据，先全部清掉再按新账号重来。
            journal.reset()
        }
        if (first) {
            // 先留底，再上传，最后才拉取合并。
            snapshot.take("first-sync")
            journal.saveMeta(JournalMeta(uid = account.uid))
        }

        val resolutions = LinkedHashMap<String, ConflictResolution>()
        var pushed = 0
        var deleted = 0
        var pulled = 0

        // ---- 1. 云端 → 本机：先合并，才知道哪些本机改动是「两边都改过」 ----
        val marks = journal.marks().toMutableMap()
        var cursor = if (first) null else journal.meta().cursor
        var pages = 0
        while (pages < MAX_PAGES) {
            val page = cloud.pull(account.uid, cursor)
            page.records.forEach { item ->
                val applied = apply(account.uid, item, marks, resolutions)
                if (applied) pulled++
            }
            val next = page.cursor
            if (next == null || next == cursor) {
                cursor = next
                break
            }
            cursor = next
            pages++
        }

        // ---- 2. 本机 → 云端：只传本机改过的，和本机删掉的（墓碑） ----
        val local = records.all().associateBy { it.meta.id }
        val pending = LinkedHashMap<String, CloudRecord>()
        // 首次同步时账本为空，全部算「本机改过」，于是本机数据整体上传（合并而不是覆盖）。
        local.values.sortedBy { it.meta.createdAt }.forEach { record ->
            val mark = marks[record.meta.id]
            if (mark?.syncedUpdatedAt != record.meta.updatedAt) {
                pending[record.meta.id] = CloudRecord.of(record)
            }
        }
        marks.forEach { (id, mark) ->
            if (id !in local && mark.syncedUpdatedAt != null && mark.remoteDeletedAt == null) {
                // 本机删掉的：用最后一次同步的时间做墓碑时间（本机删除的精确时刻没有单独记）。
                pending[id] = CloudRecord.deleted(id, mark.syncedAt ?: clock.now())
            }
        }

        pending.values.chunked(PUSH_BATCH).forEach { batch ->
            val result = cloud.push(account.uid, batch)
            val accepted = result.accepted.toHashSet()
            batch.forEach { item ->
                if (item.id !in accepted) return@forEach
                val mark = markOf(item) ?: return@forEach
                journal.save(item.id, mark)
                marks[item.id] = mark
                if (item.record != null) pushed++ else deleted++
            }
            result.rejected.forEach { rejection ->
                // 云端更新：采用它（内容或删除都算），并告诉用户这一条是怎么定的。
                val item = rejection.cloud
                adopt(account.uid, item)
                markOf(item)?.let {
                    journal.save(item.id, it)
                    marks[item.id] = it
                }
                resolutions[item.id] =
                    if (item.record != null) ConflictResolution.TookCloud else ConflictResolution.DeletedLocal
                if (item.record != null) pulled++
            }
        }

        // ---- 3. 附件 ----
        val uploaded = journal.uploaded(account.uid).toMutableSet()
        var attachmentCount = 0
        // 先补本机缺的：记录已经下来了，图或录音还没下来的补上。
        records.all().forEach { record ->
            if (record !is EssayRecord) return@forEach
            record.attachments.forEach { name ->
                if (!Attachments.isValidName(name)) return@forEach
                val target = attachments.file(name)
                if (target.isFile && target.length() > 0) return@forEach
                runCatching { files.download(account.uid, name, target) }
            }
        }
        records.all().filterIsInstance<EssayRecord>().flatMap { it.attachments }.distinct().forEach { name ->
            if (name in uploaded || !Attachments.isValidName(name)) return@forEach
            val file = attachments.file(name)
            if (!file.isFile || file.length() == 0L) return@forEach
            files.upload(account.uid, name, file)
            journal.markUploaded(account.uid, name, file.length())
            uploaded += name
            attachmentCount++
        }

        // ---- 4. 设置：只同步外观与提醒这几项，失败不影响记录同步 ----
        runCatching { settings?.sync(account.uid) }

        // ---- 5. 记账 ----
        val at = clock.now()
        val conflicts = resolutions.map { (id, resolution) -> Conflict(id, resolution) }
        journal.saveMeta(
            JournalMeta(
                uid = account.uid,
                cursor = cursor,
                lastSyncAt = at,
                pushed = pushed,
                pulled = pulled,
                deleted = deleted,
                attachments = attachmentCount,
                conflicts = conflicts.size,
                keptLocal = conflicts.count { it.resolution == ConflictResolution.KeptLocal },
                tookCloud = conflicts.count { it.resolution == ConflictResolution.TookCloud },
                deletedLocal = conflicts.count { it.resolution == ConflictResolution.DeletedLocal },
                keptOverDeletion = conflicts.count { it.resolution == ConflictResolution.KeptLocalOverDeletion },
                lastFailure = null,
            ),
        )
        return SyncSummary(
            at = at,
            pushed = pushed,
            pulled = pulled,
            deleted = deleted,
            attachments = attachmentCount,
            conflicts = conflicts,
        )
    }

    /** 云端这一条落到本机；返回是否算作「从云端取回一条」。 */
    private suspend fun apply(
        uid: String,
        item: CloudRecord,
        marks: MutableMap<String, RecordMark>,
        resolutions: MutableMap<String, ConflictResolution>,
    ): Boolean {
        val mark = marks[item.id] ?: journal.mark(item.id)
        val local = records.get(item.id)
        val outcome = ConflictPolicy.decide(local, mark, item)
        outcome.conflict?.let { resolutions[item.id] = it }
        when (outcome.action) {
            SyncAction.InSync -> {
                // 已经一致：把账记成云端的样子（这也清掉了本机「待上传」的标记）。
                markOf(item)?.let {
                    journal.save(item.id, it)
                    marks[item.id] = it
                }
                return false
            }
            SyncAction.TakeCloud -> {
                val record = item.record ?: return false
                records.save(record)
                markOf(item)?.let {
                    journal.save(item.id, it)
                    marks[item.id] = it
                }
                return true
            }
            SyncAction.DeleteLocal -> {
                // 云端删了：本机这一份移进「最近删除」，不硬删，用户仍能找回。
                records.delete(item.id)
                markOf(item)?.let {
                    journal.save(item.id, it)
                    marks[item.id] = it
                }
                return false
            }
            // 本机改过但还没传上去（例如同步过程中又改了一次）：不动账，下一轮再传。
            SyncAction.Upload, SyncAction.UploadDeletion -> return false
        }
    }

    private suspend fun adopt(uid: String, item: CloudRecord) {
        val record = item.record
        if (record != null) records.save(record) else records.delete(item.id)
    }

    /** 把一条云端记录折算成本机的记账；删除标记与内容互斥，见 [CloudRecord]。 */
    private fun markOf(item: CloudRecord): RecordMark? = when {
        item.deletedAt != null -> RecordMark(remoteDeletedAt = item.deletedAt, syncedAt = clock.now())
        item.record != null -> RecordMark(syncedUpdatedAt = item.record.meta.updatedAt, syncedAt = clock.now())
        else -> null
    }

    companion object {
        /** 一次同步最多拉这么多页，防止后端游标出问题时死循环。 */
        const val MAX_PAGES = 50

        /** 一次推送多少条；云端单次写入有上限，分批发更稳。 */
        const val PUSH_BATCH = 200
    }
}
