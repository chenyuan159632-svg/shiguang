package com.shiguang.app.domain.sync

import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * 冲突策略逐条测。每条规则都对应 PRD 里的一句话：
 * 以 updatedAt 为基础、删除也要同步、不静默丢内容、冲突结果要让用户看见。
 */
class ConflictPolicyTest {

    private fun at(hour: Int): Instant =
        Instant.parse("2026-10-25T${hour.toString().padStart(2, '0')}:00:00Z")

    private fun spark(id: String, text: String, updated: Instant) =
        SparkRecord(RecordMeta(id, updated, updated, LocalDate.of(2026, 10, 25)), text)

    private fun decide(local: com.shiguang.app.domain.record.Record?, mark: RecordMark?, cloud: CloudRecord?) =
        ConflictPolicy.decide(local, mark, cloud)

    @Test
    fun firstUpload_whenCloudHasNothing() {
        val record = spark("a", "本机刚写", at(1))
        val outcome = decide(record, null, null)
        assertEquals(SyncAction.Upload, outcome.action)
        assertNull(outcome.conflict)
    }

    @Test
    fun alreadyInSync_needsNothing() {
        val record = spark("a", "一样", at(1))
        val outcome = decide(record, RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)), null)
        assertEquals(SyncAction.InSync, outcome.action)
        assertNull(outcome.conflict)
    }

    @Test
    fun cloudOnlyChanged_takesCloud_silently() {
        val local = spark("a", "旧", at(1))
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val cloud = CloudRecord.of(spark("a", "云端新", at(2)))
        val outcome = decide(local, mark, cloud)
        assertEquals(SyncAction.TakeCloud, outcome.action)
        // 本机没动过，这次不算冲突：只是把云端的更新取回来。
        assertNull(outcome.conflict)
    }

    @Test
    fun bothChanged_cloudIsNewer_takesCloud_andReports() {
        val local = spark("a", "本机改的", at(3))
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val cloud = CloudRecord.of(spark("a", "云端改的", at(4)))
        val outcome = decide(local, mark, cloud)
        assertEquals(SyncAction.TakeCloud, outcome.action)
        assertEquals(ConflictResolution.TookCloud, outcome.conflict)
    }

    @Test
    fun bothChanged_localIsNewer_keepsLocal_andReports() {
        val local = spark("a", "本机改的", at(4))
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val cloud = CloudRecord.of(spark("a", "云端改的", at(3)))
        val outcome = decide(local, mark, cloud)
        assertEquals(SyncAction.Upload, outcome.action)
        assertEquals(ConflictResolution.KeptLocal, outcome.conflict)
    }

    @Test
    fun sameTimestampButDifferentContent_keepsLocal() {
        val local = spark("a", "本机", at(2))
        val cloud = CloudRecord.of(spark("a", "云端", at(2)))
        val outcome = decide(local, null, cloud)
        assertEquals(SyncAction.Upload, outcome.action)
        assertEquals(ConflictResolution.KeptLocal, outcome.conflict)
    }

    @Test
    fun cloudDeletionLaterThanLocalChange_deletesLocal_andReports() {
        val local = spark("a", "本机后来又改过", at(2))
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val outcome = decide(local, mark, CloudRecord.deleted("a", at(3)))
        assertEquals(SyncAction.DeleteLocal, outcome.action)
        assertEquals(ConflictResolution.DeletedLocal, outcome.conflict)
    }

    @Test
    fun cloudDeletionAfterUnchangedLocal_deletesWithoutConflict() {
        val local = spark("a", "没动过", at(1))
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val outcome = decide(local, mark, CloudRecord.deleted("a", at(2)))
        assertEquals(SyncAction.DeleteLocal, outcome.action)
        assertNull(outcome.conflict)
    }

    @Test
    fun localChangeLaterThanCloudDeletion_keepsLocal() {
        val local = spark("a", "刚改的", at(4))
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val outcome = decide(local, mark, CloudRecord.deleted("a", at(3)))
        assertEquals(SyncAction.Upload, outcome.action)
        assertEquals(ConflictResolution.KeptLocalOverDeletion, outcome.conflict)
    }

    @Test
    fun newInstall_takesEverythingFromCloud() {
        val cloud = CloudRecord.of(spark("a", "别的设备写的", at(1)))
        val outcome = decide(null, null, cloud)
        assertEquals(SyncAction.TakeCloud, outcome.action)
        assertNull(outcome.conflict)
    }

    @Test
    fun deletedLocallyButCloudChangedAfterwards_restores() {
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val cloud = CloudRecord.of(spark("a", "另一台设备改过", at(2)))
        val outcome = decide(null, mark, cloud)
        assertEquals(SyncAction.TakeCloud, outcome.action)
        assertEquals(ConflictResolution.TookCloud, outcome.conflict)
    }

    @Test
    fun deletedLocallyAndCloudUnchanged_keepsDeletion() {
        val mark = RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1))
        val cloud = CloudRecord.of(spark("a", "同一次同步时的样子", at(1)))
        val outcome = decide(null, mark, cloud)
        assertEquals(SyncAction.UploadDeletion, outcome.action)
        assertEquals(ConflictResolution.KeptLocal, outcome.conflict)
    }

    @Test
    fun tombstoneAlreadyKnown_doesNotAskAgain() {
        val mark = RecordMark(remoteDeletedAt = at(2), syncedAt = at(2))
        val outcome = decide(null, mark, CloudRecord.of(spark("a", "旧副本", at(1))))
        assertEquals(SyncAction.InSync, outcome.action)
    }
}
