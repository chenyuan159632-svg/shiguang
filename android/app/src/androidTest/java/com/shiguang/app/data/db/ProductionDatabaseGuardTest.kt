package com.shiguang.app.data.db

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** 确认保护真的生效：运行器打开了开关，正式数据库的名字在应用和测试两侧都会被拒绝。 */
class ProductionDatabaseGuardTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun runnerTurnedTheGuardOn() {
        assertEquals("true", System.getProperty(ShiguangDatabase.TEST_GUARD_PROPERTY))
    }

    @Test
    fun openingTheProductionDatabase_fails() {
        // 保护在建库之前就抛出，不会创建或打开任何文件
        assertThrows(IllegalStateException::class.java) { ShiguangDatabase.open(context) }
        assertThrows(IllegalStateException::class.java) { ShiguangDatabase.open(context, ShiguangDatabase.FILE_NAME) }
    }

    @Test
    fun testFileNames_mustNotBeTheProductionOnes() {
        listOf("shiguang.db", "shiguang.db-wal", "shiguang.db-shm").forEach { name ->
            assertThrows(IllegalArgumentException::class.java) { TestDatabases.safeName(name) }
        }
        assertEquals("persistence-test.db", TestDatabases.safeName("persistence-test.db"))
    }
}
