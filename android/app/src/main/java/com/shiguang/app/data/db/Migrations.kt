package com.shiguang.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 数据库迁移入口。改表时：
 * 1. DataVersions.DATABASE + 1；
 * 2. 在这里加入 `Migration(旧, 新)`，只追加不修改；
 * 3. 构建会把新结构导出到 app/schemas/，与迁移一起提交，并补迁移测试。
 */
object Migrations {
    /** 1 → 2：金句加上分类（可空），已有记录保持未分类。 */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE records ADD COLUMN category TEXT")
        }
    }

    /** 2 → 3：随笔可以带附件（照片等），已有记录没有附件。 */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE records ADD COLUMN attachments TEXT")
        }
    }

    /** 3 → 4：新增「最近删除」表，已有记录不变。 */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `trash` (`id` TEXT NOT NULL, `deleted_at` INTEGER NOT NULL, " +
                    "`record` TEXT NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_trash_deleted_at` ON `trash` (`deleted_at`)")
        }
    }

    /** 4 → 5：计划从单日事项扩展为有时间范围和状态的计划；旧数据默认为进行中的每日计划。 */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE records ADD COLUMN plan_type TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN start_date TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN end_date TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN plan_status TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN plan_description TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN parent_id TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN original_start_date TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN original_end_date TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN reminder_at INTEGER")
            db.execSQL("ALTER TABLE records ADD COLUMN priority INTEGER")
            db.execSQL("ALTER TABLE records ADD COLUMN plan_note TEXT")
            db.execSQL("UPDATE records SET plan_type = 'Daily', start_date = day, end_date = day, " +
                "plan_status = CASE WHEN done_at IS NULL THEN 'InProgress' ELSE 'Completed' END WHERE kind = 'Plan'")
        }
    }

    /**
     * 5 → 6：新增云同步用的两张表（每条记录的云端已知状态、附件的上传记录）。
     * 只加表，不动 records 与 trash：没有登录时两张表一直是空的，原有记录与行为不受影响。
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_state` (`id` TEXT NOT NULL, " +
                    "`synced_updated_at` INTEGER, `remote_deleted_at` INTEGER, `synced_at` INTEGER, " +
                    "PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `attachment_sync` (`name` TEXT NOT NULL, `uid` TEXT NOT NULL, " +
                    "`bytes` INTEGER NOT NULL, `uploaded_at` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`name`, `uid`))",
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
}
