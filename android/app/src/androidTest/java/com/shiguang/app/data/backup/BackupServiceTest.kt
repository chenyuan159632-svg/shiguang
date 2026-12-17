package com.shiguang.app.data.backup

import org.junit.Assert.assertArrayEquals
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.data.attachments.TestAttachments
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.shiguang.app.data.RoomRecordRepository
import com.shiguang.app.data.db.ShiguangDatabase
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** 导出、预览、导入与撤销，跑在两个独立的内存数据库上，不接触手机上的真实记录。 */
class BackupServiceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = AppClockForTest()
    private lateinit var phoneDb: ShiguangDatabase
    private lateinit var otherDb: ShiguangDatabase
    private lateinit var phone: RoomRecordRepository
    private lateinit var other: RoomRecordRepository

    @Before
    fun setUp() {
        phoneDb = Room.inMemoryDatabaseBuilder(context, ShiguangDatabase::class.java).build()
        otherDb = Room.inMemoryDatabaseBuilder(context, ShiguangDatabase::class.java).build()
        phone = RoomRecordRepository(phoneDb.recordDao())
        other = RoomRecordRepository(otherDb.recordDao())
    }

    @After
    fun tearDown() {
        phoneDb.close()
        otherDb.close()
    }

    private val phoneFiles = TestAttachments.store()
    private val otherFiles = TestAttachments.store()

    private fun service(repo: RoomRecordRepository) =
        BackupService(repo, clock, "0.1.0", 1, if (repo === phone) phoneFiles else otherFiles)

    private fun exportFrom(repo: RoomRecordRepository): ByteArray = runBlocking {
        val out = ByteArrayOutputStream()
        val count = service(repo).export(out)
        service(repo).verifyExport(ByteArrayInputStream(out.toByteArray()), count)
        out.toByteArray()
    }

    @Test
    fun importingOwnExport_changesNothing() = runBlocking {
        phone.save(SparkRecord(RecordMeta.new(clock), "一个念头"))
        phone.save(MoodRecord(RecordMeta.new(clock), "平静", "午后"))
        val preview = service(phone).preview(ByteArrayInputStream(exportFrom(phone)))
        assertEquals(0, preview.toAdd.size)
        assertEquals(2, preview.same)
        assertEquals(0, preview.conflicts)
    }

    @Test
    fun import_addsOnlyNew_keepsPhoneVersionOnConflict_neverDeletes_andCanBeUndone() = runBlocking {
        val shared = SparkRecord(RecordMeta.new(clock), "两边都有")
        val conflicted = QuoteRecord(RecordMeta.new(clock), "手机上的版本")
        val phoneOnly = PlanRecord(RecordMeta.new(clock), "只在手机上")
        val newOne = QuoteRecord(RecordMeta.new(clock), "备份里新的", category = "读书")
        listOf(shared, conflicted, phoneOnly).forEach { phone.save(it) }
        listOf(shared, conflicted.copy(text = "备份里的版本"), newOne).forEach { other.save(it) }

        val preview = service(phone).preview(ByteArrayInputStream(exportFrom(other)))
        assertEquals(listOf(newOne), preview.toAdd)
        assertEquals(1, preview.same)
        assertEquals(1, preview.conflicts)

        val ids = service(phone).apply(preview)
        val after = phone.all().associateBy { it.meta.id }
        assertEquals(4, after.size)
        assertEquals(newOne, after[newOne.meta.id])
        assertEquals("手机上的版本", (after[conflicted.meta.id] as QuoteRecord).text)
        assertEquals(phoneOnly, after[phoneOnly.meta.id])

        service(phone).undo(ids)
        assertEquals(setOf(shared.meta.id, conflicted.meta.id, phoneOnly.meta.id), phone.all().map { it.meta.id }.toSet())
    }

    @Test
    fun batchInsert_isAllOrNothing() = runBlocking {
        val existing = SparkRecord(RecordMeta.new(clock), "已经有了")
        phone.save(existing)
        val fresh = SparkRecord(RecordMeta.new(clock), "新的")
        try {
            // 第二条的 id 已存在：整批失败，第一条也不能留下
            phone.insertAll(listOf(fresh, existing.copy(text = "想覆盖")))
            fail("应当失败")
        } catch (expected: Exception) {
            // 预期：事务回滚
        }
        assertEquals(listOf(existing), phone.all())
    }

    @Test
    fun brokenBackup_isRejected_andWritesNothing() = runBlocking {
        phone.save(SparkRecord(RecordMeta.new(clock), "原有的"))
        val before = phone.all()
        val broken = exportFrom(other).copyOf(40)
        try {
            service(phone).preview(ByteArrayInputStream(broken))
            fail("应当拒绝")
        } catch (e: BackupException) {
            assertEquals(BackupProblem.Corrupted, e.problem)
        }
        assertEquals(before, phone.all())
    }

    @Test
    fun essayPhotos_travelWithTheBackup() = runBlocking {
        val bytes = ByteArray(500_000) { (it % 199).toByte() }
        val name = otherFiles.write("jpg", ByteArrayInputStream(bytes))
        other.save(EssayRecord(RecordMeta.new(clock), "有照片的一天", attachments = listOf(name)))

        val preview = service(phone).preview(ByteArrayInputStream(exportFrom(other)))
        assertEquals(false, phoneFiles.file(name).exists()) // 确认之前只是暂放
        service(phone).apply(preview)

        assertEquals(other.all(), phone.all())
        assertArrayEquals(bytes, phoneFiles.file(name).readBytes())
    }
}
