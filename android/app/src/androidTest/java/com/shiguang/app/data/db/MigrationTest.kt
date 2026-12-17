package com.shiguang.app.data.db

import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.DataVersions
import com.shiguang.app.domain.record.EssayRecord
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.shiguang.app.data.RoomRecordRepository
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.record.PlanStatus
import com.shiguang.app.domain.record.PlanType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 用第 1 版结构写入数据，迁移到最新版后逐条核对；只用测试自己的数据库文件。 */
class MigrationTest {
    private val dbName = TestDatabases.safeName("migration-test.db")

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ShiguangDatabase::class.java)

    @Test
    fun v1To2_keepsEveryRecord_andQuotesStartUncategorized() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body, source, reflection) " +
                    "VALUES ('q1', 'Quote', 1000, 2000, '2026-10-24', '旧句子', '某书', '后来才懂')",
            )
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body) " +
                    "VALUES ('s1', 'Spark', 3000, 3000, '2026-10-25', '一个念头')",
            )
            close()
        }

        // 迁移 + 按导出的第 2 版结构校验
        helper.runMigrationsAndValidate(dbName, 2, true, *Migrations.ALL).close()

        // 再用应用自己的方式打开，读出来的记录与迁移前一致
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, ShiguangDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val repository = RoomRecordRepository(db.recordDao())
            val quote = runBlocking { repository.observeKind(RecordKind.Quote).first() }.single() as QuoteRecord
            assertEquals("q1", quote.meta.id)
            assertEquals("旧句子", quote.text)
            assertEquals("某书", quote.source)
            assertEquals("后来才懂", quote.reflection)
            assertNull(quote.category)
            val spark = runBlocking { repository.observeKind(RecordKind.Spark).first() }.single() as SparkRecord
            assertEquals("一个念头", spark.text)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun v2To3_keepsEssays_withNoAttachments() {
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body, title) " +
                    "VALUES ('e1', 'Essay', 1000, 2000, '2026-10-24', '旧随笔', '慢')",
            )
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body, category) " +
                    "VALUES ('s1', 'Spark', 3000, 3000, '2026-10-25', '一个念头', '工作')",
            )
            close()
        }
        helper.runMigrationsAndValidate(dbName, 3, true, *Migrations.ALL).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, ShiguangDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val repository = RoomRecordRepository(db.recordDao())
            val essay = runBlocking { repository.get("e1") } as EssayRecord
            assertEquals("旧随笔", essay.body)
            assertEquals("慢", essay.title)
            assertEquals(emptyList<String>(), essay.attachments)
            assertEquals("工作", (runBlocking { repository.get("s1") } as SparkRecord).category)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    /**
     * 迁移演练：一台从第 1 版一直没更新过的手机，五类记录各一条，直接升到最新版。
     * 每一条都要原样读出，新加的列（分类、附件）为空。
     */
    @Test
    fun drill_v1ToLatest_keepsEveryKind() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body, done_at) " +
                    "VALUES ('p1', 'Plan', 1000, 1000, '2026-10-20', '读完第三章', 5000)",
            )
            execSQL("INSERT INTO records (id, kind, created_at, updated_at, day, body) VALUES ('s1', 'Spark', 2000, 2000, '2026-10-21', '窗外下雨了')")
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body, source, reflection) " +
                    "VALUES ('q1', 'Quote', 3000, 3500, '2026-10-22', '凡是过往，皆为序章。', '莎士比亚', '别回头太久')",
            )
            execSQL("INSERT INTO records (id, kind, created_at, updated_at, day, body, mood) VALUES ('m1', 'Mood', 4000, 4000, '2026-10-23', '午后有阳光', '平静')")
            execSQL("INSERT INTO records (id, kind, created_at, updated_at, day, body, title) VALUES ('e1', 'Essay', 6000, 7000, '2026-10-24', '第一段\n第二段', '慢')")
            close()
        }
        helper.runMigrationsAndValidate(dbName, DataVersions.DATABASE, true, *Migrations.ALL).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, ShiguangDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val repository = RoomRecordRepository(db.recordDao())
            val all = runBlocking { repository.all() }.associateBy { it.meta.id }
            assertEquals(setOf("p1", "s1", "q1", "m1", "e1"), all.keys)
            val plan = all.getValue("p1") as PlanRecord
            assertEquals("读完第三章", plan.text)
            assertEquals(java.time.Instant.ofEpochMilli(5000), plan.doneAt)
            val spark = all.getValue("s1") as SparkRecord
            assertEquals("窗外下雨了", spark.text)
            assertNull(spark.category)
            val quote = all.getValue("q1") as QuoteRecord
            assertEquals(listOf("凡是过往，皆为序章。", "莎士比亚", "别回头太久"), listOf(quote.text, quote.source, quote.reflection))
            assertNull(quote.category)
            val mood = all.getValue("m1") as MoodRecord
            assertEquals("平静" to "午后有阳光", mood.mood to mood.note)
            val essay = all.getValue("e1") as EssayRecord
            assertEquals("慢" to "第一段\n第二段", essay.title to essay.body)
            assertEquals(emptyList<String>(), essay.attachments)
            assertEquals(java.time.LocalDate.of(2026, 10, 24), essay.meta.day)
            assertEquals(7000L, essay.meta.updatedAt.toEpochMilli())
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }


    @Test
    fun v3To4_addsAnEmptyTrash_andKeepsRecords() {
        helper.createDatabase(dbName, 3).apply {
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body, title, attachments) " +
                    "VALUES ('e1', 'Essay', 1000, 2000, '2026-10-24', '有照片', '慢', '0b7c1a52-8c1d-4c43-9a6e-2f0d8e1f3a77.jpg')",
            )
            close()
        }
        helper.runMigrationsAndValidate(dbName, 4, true, *Migrations.ALL).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, ShiguangDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val repository = RoomRecordRepository(db.recordDao())
            val essay = runBlocking { repository.get("e1") } as EssayRecord
            assertEquals(listOf("0b7c1a52-8c1d-4c43-9a6e-2f0d8e1f3a77.jpg"), essay.attachments)
            assertEquals(emptyList<Any>(), runBlocking { repository.trashed() })
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun v4To5_keepsDailyPlans_andGivesThemCompatibleDefaults() {
        helper.createDatabase(dbName, 4).apply {
            execSQL("INSERT INTO records (id, kind, created_at, updated_at, day, body, done_at) VALUES ('p1', 'Plan', 1000, 2000, '2026-11-14', '旧计划', NULL)")
            close()
        }
        helper.runMigrationsAndValidate(dbName, 5, true, *Migrations.ALL).close()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, ShiguangDatabase::class.java, dbName).addMigrations(*Migrations.ALL).build()
        try {
            val plan = runBlocking { RoomRecordRepository(db.recordDao()).get("p1") } as PlanRecord
            assertEquals(PlanType.Daily, plan.type)
            assertEquals(PlanStatus.InProgress, plan.status)
            assertEquals(java.time.LocalDate.of(2026, 11, 14), plan.startDate)
            assertEquals(plan.startDate, plan.endDate)
        } finally { db.close(); context.deleteDatabase(dbName) }
    }

    @Test
    fun v5To6_addsEmptySyncTables_andKeepsRecords() {
        helper.createDatabase(dbName, 5).apply {
            execSQL(
                "INSERT INTO records (id, kind, created_at, updated_at, day, body) " +
                    "VALUES ('s1', 'Spark', 1000, 2000, '2026-11-14', '窗台的薄荷冒了两片新叶')",
            )
            close()
        }
        helper.runMigrationsAndValidate(dbName, DataVersions.DATABASE, true, *Migrations.ALL).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, ShiguangDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val spark = runBlocking { RoomRecordRepository(db.recordDao()).get("s1") } as SparkRecord
            assertEquals("窗台的薄荷冒了两片新叶", spark.text)
            // 升级后不该凭空认为自己同步过：两张同步账本都必须是空的，
            // 否则第一次登录会以为本机数据已经在云端了。
            assertTrue(runBlocking { db.syncDao().all() }.isEmpty())
            assertTrue(runBlocking { db.syncDao().attachments("uid-1") }.isEmpty())
        } finally { db.close(); context.deleteDatabase(dbName) }
    }
}
