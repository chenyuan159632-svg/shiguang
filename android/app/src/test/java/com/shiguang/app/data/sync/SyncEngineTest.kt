package com.shiguang.app.data.sync

import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.CloudRecord
import com.shiguang.app.domain.sync.ConflictResolution
import com.shiguang.app.domain.sync.RecordMark
import com.shiguang.app.domain.sync.SyncSummary
import com.shiguang.app.domain.time.FixedClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * 一次同步的完整流程：上传、拉取、删除、冲突、换账号、断网、附件。
 * 全部在这个进程里跑，替身见 SyncTestDoubles.kt。
 */
class SyncEngineTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val account = Account("uid-1", "13800138000")
    private val other = Account("uid-2", "13900139000")
    private val clock = FixedClock(Instant.parse("2026-10-26T10:00:00Z"))

    private fun at(hour: Int): Instant =
        Instant.parse("2026-10-25T${hour.toString().padStart(2, '0')}:00:00Z")

    private fun spark(id: String, text: String, updated: Instant) =
        SparkRecord(RecordMeta(id, updated, updated, LocalDate.of(2026, 10, 25)), text)

    private fun store(name: String = "attachments") =
        AttachmentStore(File(temp.root, name), File(temp.root, "$name-staging"))

    private fun engine(
        records: MemoryRecords,
        journal: MemoryJournal = MemoryJournal(),
        cloud: MemoryCloud = MemoryCloud(),
        files: MemoryFiles = MemoryFiles(),
        attachments: AttachmentStore = store(),
    ) = SyncEngine(records, journal, cloud, files, attachments, clock, NoSnapshot)

    @Test
    fun firstSync_uploadsLocalRecords_andKeepsThem() {
        runBlocking {
            val records = MemoryRecords(listOf(spark("a", "第一条", at(1)), spark("b", "第二条", at(2))))
            val journal = MemoryJournal()
            val cloud = MemoryCloud()

            val summary = engine(records, journal, cloud).sync(account)

            assertEquals(2, summary.pushed)
            assertNotNull(cloud.items["a"]?.record)
            assertNotNull(cloud.items["b"]?.record)
            assertEquals(account.uid, journal.meta().uid)
            assertEquals(2, records.snapshot.size)
            assertEquals(at(1), journal.marks().getValue("a").syncedUpdatedAt)
        }
    }

    @Test
    fun newInstall_restoresEverythingFromCloud() {
        runBlocking {
            val cloud = MemoryCloud().apply {
                items["a"] = CloudRecord.of(spark("a", "灵光", at(1)))
                items["b"] = CloudRecord.of(spark("b", "另一条", at(2)))
                items["c"] = CloudRecord.of(spark("c", "第三条", at(3)))
            }
            val records = MemoryRecords()

            val summary = engine(records, cloud = cloud).sync(account)

            assertEquals(3, summary.pulled)
            assertEquals(setOf("a", "b", "c"), records.snapshot.map { it.meta.id }.toSet())
            assertEquals("灵光", (records.snapshot.first { it.meta.id == "a" } as SparkRecord).text)
        }
    }

    @Test
    fun deletedInCloud_disappearsHere_andGoesToTrash_notBack() {
        runBlocking {
            val record = spark("a", "会被删掉", at(1))
            val cloud = MemoryCloud().apply { items["a"] = CloudRecord.of(record) }
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = account.uid)
            journal.save("a", RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)))
            val records = MemoryRecords(listOf(record))

            // 另一台设备删掉了这一条。
            cloud.items["a"] = CloudRecord.deleted("a", at(2))

            val summary = engine(records, journal, cloud).sync(account)

            assertFalse(records.has("a"))
            assertEquals(listOf("a"), records.trashedRecords.map { it.meta.id })
            // 本机没改过，就不算冲突：只是把云端的删除照做，并把本机这一份放进「最近删除」。
            assertEquals(0, summary.deletedLocal)
            // 不能因为本机还有旧副本就把它传回去。
            assertNull(cloud.items.getValue("a").record)
        }
    }

    @Test
    fun deletionIsRemembered_soASecondSyncDoesNotResurrect() {
        runBlocking {
            val record = spark("a", "删掉", at(1))
            val cloud = MemoryCloud().apply { items["a"] = CloudRecord.deleted("a", at(2)) }
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = account.uid)
            journal.save("a", RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)))
            val records = MemoryRecords(listOf(record))
            val subject = engine(records, journal, cloud)

            subject.sync(account)
            subject.sync(account)

            assertFalse(records.has("a"))
            assertNull(cloud.items.getValue("a").record)
            assertNotNull(journal.marks().getValue("a").remoteDeletedAt)
        }
    }

    @Test
    fun localRecordNeverCameFromCloud_isUploadedOnFirstSync() {
        runBlocking {
            val records = MemoryRecords(listOf(spark("local", "只在手机上", at(1))))
            val cloud = MemoryCloud()
            val journal = MemoryJournal()

            engine(records, journal, cloud).sync(account)

            assertNotNull(cloud.items["local"]?.record)
        }
    }

    @Test
    fun bothSidesChanged_cloudIsNewer_cloudWins_andItIsReported() {
        runBlocking {
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = account.uid)
            journal.save("a", RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)))
            val records = MemoryRecords(listOf(spark("a", "本机改的", at(3))))
            val cloud = MemoryCloud().apply { items["a"] = CloudRecord.of(spark("a", "云端改的", at(4))) }

            val summary = engine(records, journal, cloud).sync(account)

            assertEquals("云端改的", (records.snapshot.single() as SparkRecord).text)
            assertEquals(1, summary.tookCloud)
            assertEquals(ConflictResolution.TookCloud, summary.conflicts.single().resolution)
        }
    }

    @Test
    fun bothSidesChanged_localIsNewer_localWins_andItIsReported() {
        runBlocking {
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = account.uid)
            journal.save("a", RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)))
            val records = MemoryRecords(listOf(spark("a", "本机改的", at(4))))
            val cloud = MemoryCloud().apply { items["a"] = CloudRecord.of(spark("a", "云端改的", at(3))) }

            val summary = engine(records, journal, cloud).sync(account)

            assertEquals("本机改的", (records.snapshot.single() as SparkRecord).text)
            assertEquals(1, summary.keptLocal)
            assertEquals("本机改的", (cloud.items.getValue("a").record as SparkRecord).text)
        }
    }

    @Test
    fun restoredAfterCloudDeletion_isKept_andTheOverriddenDeletionIsReported() {
        runBlocking {
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = account.uid)
            // 上一次同步已经知道云端删了这一条。
            journal.save("a", RecordMark(remoteDeletedAt = at(2), syncedAt = at(2)))
            val restored = spark("a", "又从最近删除里放回来了", at(5))
            val records = MemoryRecords(listOf(restored))
            val cloud = MemoryCloud().apply { items["a"] = CloudRecord.deleted("a", at(2)) }

            val summary = engine(records, journal, cloud).sync(account)

            assertEquals(1, summary.keptOverDeletion)
            assertNotNull(cloud.items.getValue("a").record)
            assertTrue(records.has("a"))
        }
    }

    @Test
    fun switchingAccount_waitsForConfirmation_andTouchesNothing() {
        runBlocking {
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = other.uid, lastSyncAt = at(1))
            val records = MemoryRecords(listOf(spark("a", "本机的", at(1))))
            val cloud = MemoryCloud()

            try {
                engine(records, journal, cloud).sync(account)
                fail("换账号应当先要用户确认")
            } catch (expected: CloudException) {
                assertEquals(CloudFailure.NeedsConfirmation, expected.failure)
            }
            assertTrue(cloud.items.isEmpty())
            assertEquals(other.uid, journal.meta().uid)
            assertEquals(1, records.snapshot.size)
        }
    }

    @Test
    fun switchingAccountAfterConfirmation_startsClean() {
        runBlocking {
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = other.uid)
            journal.save("stale", RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)))
            val records = MemoryRecords(listOf(spark("a", "本机的", at(1))))
            val cloud = MemoryCloud()

            engine(records, journal, cloud).sync(account, confirmedNewAccount = true)

            assertEquals(account.uid, journal.meta().uid)
            assertEquals(1, journal.resets)
            assertNull(journal.marks()["stale"])
            assertNotNull(cloud.items["a"]?.record)
        }
    }

    @Test
    fun offlineFailure_leavesLocalDataAndJournalUntouched() {
        runBlocking {
            val records = MemoryRecords(listOf(spark("a", "断网时写的", at(1))))
            val journal = MemoryJournal()
            val cloud = MemoryCloud().apply { failWith = CloudException(CloudFailure.Offline, "no network") }

            try {
                engine(records, journal, cloud).sync(account)
                fail("断网时同步应当抛出可识别的失败，而不是当成成功")
            } catch (expected: CloudException) {
                assertEquals(CloudFailure.Offline, expected.failure)
            }

            assertEquals(1, records.snapshot.size)
            assertNull(journal.meta().lastSyncAt)
        }
    }

    @Test
    fun summaryOfNothingToDo_isNotChanged() {
        runBlocking {
            val record = spark("a", "已经同步过", at(1))
            val journal = MemoryJournal()
            journal.state = JournalMeta(uid = account.uid)
            journal.save("a", RecordMark(syncedUpdatedAt = at(1), syncedAt = at(1)))
            val records = MemoryRecords(listOf(record))
            val cloud = MemoryCloud().apply { items["a"] = CloudRecord.of(record) }

            val summary: SyncSummary = engine(records, journal, cloud).sync(account)

            assertEquals(0, summary.pushed)
            assertEquals(0, summary.pulled)
            assertEquals(0, summary.conflictCount)
            assertFalse(summary.changed)
        }
    }

    @Test
    fun attachments_areUploaded_andBroughtBackOnANewInstall() {
        runBlocking {
            val store = store("device-a")
            val name = store.write("jpg", ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)))
            val essay = EssayRecord(
                meta = RecordMeta("e1", at(1), at(1), LocalDate.of(2026, 10, 25)),
                body = "带一张照片",
                attachments = listOf(name),
            )
            val files = MemoryFiles()
            val cloud = MemoryCloud()

            val first = engine(MemoryRecords(listOf(essay)), cloud = cloud, files = files, attachments = store)
                .sync(account)

            assertEquals(1, first.attachments)
            assertNotNull(files.stored["${account.uid}/$name"])

            // 新装的设备：记录从云端下来，附件也补下来。
            val freshStore = store("device-b")
            val restored = MemoryRecords()
            engine(restored, cloud = cloud, files = files, attachments = freshStore).sync(account)

            assertEquals(1, restored.snapshot.size)
            assertTrue(freshStore.file(name).isFile)
            assertEquals(listOf<Byte>(1, 2, 3, 4), freshStore.file(name).readBytes().toList())
        }
    }

    @Test
    fun journalRecordsTheResult_forTheSettingsPage() {
        runBlocking {
            val records = MemoryRecords(listOf(spark("a", "一条", at(1))))
            val journal = MemoryJournal()

            engine(records, journal).sync(account)

            val meta = journal.meta()
            assertNotNull(meta.lastSyncAt)
            assertEquals(1, meta.pushed)
            assertEquals(account.uid, meta.uid)
            assertNull(meta.lastFailure)
        }
    }
}
