package com.shiguang.app.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.shiguang.app.data.db.ShiguangDatabase
import com.shiguang.app.data.db.TestDatabases
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.record.touched
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class RoomRecordRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = AppClockForTest()
    private lateinit var db: ShiguangDatabase
    private lateinit var repository: RoomRecordRepository

    private val today = LocalDate.of(2026, 10, 25)
    private val yesterday = today.minusDays(1)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, ShiguangDatabase::class.java).build()
        repository = RoomRecordRepository(db.recordDao(), clock) // 删除时间用测试时钟
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun observeDay_returnsOnlyThatDay_inCreationOrder() = runBlocking {
        val first = SparkRecord(RecordMeta.new(clock), "早上的念头")
        clock.advanceSeconds(60)
        val second = PlanRecord(RecordMeta.new(clock), "散步")
        clock.advanceSeconds(60)
        val third = MoodRecord(RecordMeta.new(clock), mood = "平静")
        val old = EssayRecord(RecordMeta.new(clock, day = yesterday), "昨天补记")
        // 打乱保存顺序，验证排序依据是创建时间
        listOf(third, old, first, second).forEach { repository.save(it) }

        assertEquals(listOf(first, second, third), repository.observeDay(today).first())
        assertEquals(listOf(old), repository.observeDay(yesterday).first())
    }

    @Test
    fun observeKind_newestFirst() = runBlocking {
        val older = QuoteRecord(RecordMeta.new(clock, day = yesterday), "旧句子", source = "某书")
        val newer = QuoteRecord(RecordMeta.new(clock), "新句子")
        repository.save(older)
        repository.save(newer)
        repository.save(SparkRecord(RecordMeta.new(clock), "不是金句"))

        assertEquals(listOf(newer, older), repository.observeKind(RecordKind.Quote).first())
    }

    @Test
    fun save_withSameId_updatesInPlace() = runBlocking {
        val plan = PlanRecord(RecordMeta.new(clock), "读完第三章")
        repository.save(plan)
        clock.advanceSeconds(3600)
        val done = (plan.copy(doneAt = clock.now())).touched(clock)
        repository.save(done)

        assertEquals(done, repository.get(plan.meta.id))
        assertEquals(1, repository.observeDay(today).first().size)
    }

    @Test
    fun delete_removesRecord() = runBlocking {
        val spark = SparkRecord(RecordMeta.new(clock), "转瞬即逝")
        repository.save(spark)
        repository.delete(spark.meta.id)

        assertNull(repository.get(spark.meta.id))
        assertEquals(emptyList<Any>(), repository.observeDay(today).first())
    }

    @Test
    fun observeOpenPlans_onlyUnfinished_withinWindow_nearestDayFirst() = runBlocking {
        fun plan(daysAgo: Long, text: String, done: Boolean = false) =
            PlanRecord(RecordMeta.new(clock, day = today.minusDays(daysAgo)), text, doneAt = if (done) clock.now() else null)
        val yesterdayA = plan(1, "昨天 A")
        clock.advanceSeconds(1)
        val yesterdayB = plan(1, "昨天 B")
        val threeDaysAgo = plan(3, "三天前")
        listOf(
            yesterdayB, threeDaysAgo, yesterdayA,
            plan(1, "昨天已完成", done = true),
            plan(0, "今天的"),
            plan(7, "七天前（窗口外）"),
        ).forEach { repository.save(it) }
        repository.save(SparkRecord(RecordMeta.new(clock, day = yesterday), "不是计划"))

        val open = repository.observeOpenPlans(from = today.minusDays(6), until = today).first()
        assertEquals(listOf(yesterdayA, yesterdayB, threeDaysAgo), open)
    }

    @Test
    fun observeRange_isHalfOpen_nearestDayFirst_creationOrderWithinDay() = runBlocking {
        fun on(day: LocalDate, text: String) = SparkRecord(RecordMeta.new(clock, day = day), text).also { clock.advanceSeconds(1) }
        val oct1 = on(LocalDate.of(2026, 10, 1), "十月一日")
        val oct25a = on(today, "今天 A")
        val oct25b = on(today, "今天 B")
        val sep30 = on(LocalDate.of(2026, 9, 30), "九月最后一天")
        val nov1 = on(LocalDate.of(2026, 11, 1), "十一月第一天")
        listOf(oct25b, sep30, nov1, oct1, oct25a).forEach { repository.save(it) }

        val october = repository.observeRange(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1)).first()
        assertEquals(listOf(oct25a, oct25b, oct1), october)
    }

    @Test
    fun observeDay_emitsAgain_afterSave() = runBlocking {
        val flow = repository.observeDay(today)
        assertEquals(0, flow.first().size)
        repository.save(SparkRecord(RecordMeta.new(clock), "新的一条"))
        assertEquals(1, flow.first().size)
    }

    @Test
    fun delete_movesToTrash_andRestoreBringsItBack() = runBlocking {
        val essay = EssayRecord(RecordMeta.new(clock), "正文", title = "慢", attachments = listOf("0b7c1a52-8c1d-4c43-9a6e-2f0d8e1f3a77.jpg"))
        repository.save(essay)
        repository.delete(essay.meta.id)
        assertNull(repository.get(essay.meta.id))
        assertEquals(listOf(essay), repository.trashed())
        assertEquals(clock.now(), repository.observeTrash().first().single().deletedAt)

        repository.restore(essay.meta.id)
        assertEquals(essay, repository.get(essay.meta.id))
        assertEquals(emptyList<Any>(), repository.trashed())
    }

    @Test
    fun savingAgain_takesItOutOfTrash_likeUndo() = runBlocking {
        val spark = SparkRecord(RecordMeta.new(clock), "念头")
        repository.save(spark)
        repository.delete(spark.meta.id)
        repository.save(spark) // 列表里的「撤销」
        assertEquals(spark, repository.get(spark.meta.id))
        assertEquals(emptyList<Any>(), repository.trashed())
    }

    @Test
    fun purge_removesOnlyOldEntries_andDeleteForeverIsFinal() = runBlocking {
        val old = SparkRecord(RecordMeta.new(clock), "旧的")
        repository.save(old)
        repository.delete(old.meta.id)
        clock.advanceSeconds(10)
        val fresh = SparkRecord(RecordMeta.new(clock), "新的")
        repository.save(fresh)
        repository.delete(fresh.meta.id)

        assertEquals(1, repository.purgeTrash(clock.now().minusSeconds(5)))
        assertEquals(listOf(fresh), repository.trashed())
        repository.deleteForever(fresh.meta.id)
        assertEquals(emptyList<Any>(), repository.trashed())
        assertNull(repository.get(fresh.meta.id))
    }
}

/** 模拟「杀进程后重启」：写入真实数据库文件，关闭，再以新实例打开读取。 */
class RecordPersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = TestDatabases.safeName("persistence-test.db")

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test
    fun recordSurvivesReopeningDatabaseFile() = runBlocking {
        context.deleteDatabase(name)
        val clock = AppClockForTest()
        val essay = EssayRecord(RecordMeta.new(clock), "第一段……", title = "慢")

        ShiguangDatabase.open(context, name).apply {
            RoomRecordRepository(recordDao()).save(essay)
            close()
        }

        val reopened = ShiguangDatabase.open(context, name)
        try {
            assertEquals(essay, RoomRecordRepository(reopened.recordDao()).get(essay.meta.id))
        } finally {
            reopened.close()
        }
    }
}
