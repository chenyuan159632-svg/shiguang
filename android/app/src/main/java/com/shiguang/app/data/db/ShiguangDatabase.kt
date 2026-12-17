package com.shiguang.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.shiguang.app.domain.DataVersions

@Database(
    entities = [RecordEntity::class, TrashEntity::class, SyncStateEntity::class, AttachmentSyncEntity::class],
    version = DataVersions.DATABASE,
    exportSchema = true,
)
abstract class ShiguangDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao

    /** 同步状态；没有登录时是空表，不影响记录本身。 */
    abstract fun syncDao(): SyncDao

    companion object {
        const val FILE_NAME = "shiguang.db"

        /**
         * 设备测试的运行器（androidTest 的 ShiguangTestRunner）在任何测试开始前把这个系统属性设为 "true"；
         * 设了之后，打开正式数据库文件会直接失败，测试只能用内存库或其他文件名。
         */
        const val TEST_GUARD_PROPERTY = "shiguang.test.forbidProductionDatabase"

        /**
         * 数据库文件位于应用私有目录。只走显式迁移，
         * 刻意不调用 fallbackToDestructiveMigration：缺少迁移时宁可报错，也不清空记录。
         */
        fun open(context: Context, name: String = FILE_NAME): ShiguangDatabase {
            check(!(name == FILE_NAME && System.getProperty(TEST_GUARD_PROPERTY) == "true")) {
                "设备测试中禁止打开正式数据库 $FILE_NAME"
            }
            return Room.databaseBuilder(context.applicationContext, ShiguangDatabase::class.java, name)
                .addMigrations(*Migrations.ALL)
                .build()
        }
    }
}
