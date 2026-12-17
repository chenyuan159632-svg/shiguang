package com.shiguang.app.domain.sync

import com.shiguang.app.domain.record.Record

/**
 * 同步的冲突策略，一条记录一条记录地判断。纯函数，不碰数据库、不碰网络，便于在电脑上逐条测试。
 *
 * 规则（[RecordMark] 是本机记下的「云端已知状态」）：
 * 1. 两边内容相同 → 不动。
 * 2. 只有一边变了 → 变的那一边赢：本机变了就上传，云端变了就采用云端。
 * 3. 两边都变了 → 比 `updatedAt`，新的赢；时间一样但内容不同，固定保留本机（并在结果里说明）。
 * 4. 删除也用时间比较：云端的删除标记晚于本机改动 → 本机这一份移进「最近删除」；
 *    本机改动晚于云端的删除 → 保留本机并重新上传（用户刚改过，不静默丢掉）。
 * 5. 本机删了、云端还在：云端之后又改过 → 恢复（云端更新）；否则把删除传上去。
 * 6. 云端删了、本机也没有 → 记住墓碑，避免旧副本被别的设备传回来。
 *
 * 任何一条都不静默丢弃内容：采用云端时本机版本被覆盖，但结果会以 [Conflict] 报给用户；
 * 采用删除时记录进「最近删除」，仍可找回。
 */
object ConflictPolicy {

    fun decide(local: Record?, mark: RecordMark?, cloud: CloudRecord?): SyncOutcome {
        val syncedAt = mark?.syncedUpdatedAt

        // 云端没有这一条：第一次上传，或者本机删掉了一条云端有的记录。
        if (cloud == null) {
            return when {
                local == null && syncedAt == null -> SyncOutcome(SyncAction.InSync)
                local == null -> SyncOutcome(SyncAction.UploadDeletion)
                syncedAt != null && syncedAt == local.meta.updatedAt -> SyncOutcome(SyncAction.InSync)
                else -> SyncOutcome(SyncAction.Upload)
            }
        }

        // 云端是删除标记。
        val deletedAt = cloud.deletedAt
        if (deletedAt != null) {
            if (local == null) return SyncOutcome(SyncAction.InSync)
            if (deletedAt >= local.meta.updatedAt) {
                // 本机在最后同步之后改过、云端也删了：以删除为准，但要让用户知道。
                val editedLocally = syncedAt == null || local.meta.updatedAt != syncedAt
                return SyncOutcome(
                    SyncAction.DeleteLocal,
                    if (editedLocally) ConflictResolution.DeletedLocal else null,
                )
            }
            // 本机的改动晚于另一台设备的删除：保留并重新上传。
            return SyncOutcome(SyncAction.Upload, ConflictResolution.KeptLocalOverDeletion)
        }

        val remote = cloud.record ?: error("云端记录 ${cloud.id} 既没有内容也没有删除标记")

        // 本机没有这一条：新装的应用第一次拉取，或者本机删过。
        if (local == null) {
            if (mark?.remoteDeletedAt != null) return SyncOutcome(SyncAction.InSync)
            if (syncedAt == null) return SyncOutcome(SyncAction.TakeCloud)
            return if (remote.meta.updatedAt > syncedAt) {
                SyncOutcome(SyncAction.TakeCloud, ConflictResolution.TookCloud)
            } else {
                SyncOutcome(SyncAction.UploadDeletion, ConflictResolution.KeptLocal)
            }
        }

        if (local == remote) return SyncOutcome(SyncAction.InSync)

        val localEdited = syncedAt == null || local.meta.updatedAt != syncedAt
        val cloudEdited = syncedAt == null || remote.meta.updatedAt != syncedAt

        return when {
            remote.meta.updatedAt > local.meta.updatedAt ->
                SyncOutcome(SyncAction.TakeCloud, if (localEdited) ConflictResolution.TookCloud else null)
            local.meta.updatedAt > remote.meta.updatedAt ->
                SyncOutcome(SyncAction.Upload, if (cloudEdited) ConflictResolution.KeptLocal else null)
            // 时间相同、内容不同：固定保留本机，并说明发生过冲突（两台设备的时钟可能一致）。
            else -> SyncOutcome(SyncAction.Upload, ConflictResolution.KeptLocal)
        }
    }
}
