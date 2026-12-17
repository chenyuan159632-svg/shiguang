package com.shiguang.app.domain

/**
 * 数据格式版本。两者独立演进：
 * - [DATABASE] 是本地 Room 数据库结构版本，每次改表都要 +1 并补迁移（data/db/Migrations.kt）
 * - [EXPORT] 是导出 JSON 的格式版本，导入时据此判断兼容性
 */
object DataVersions {
    /** 6：新增云同步用的 sync_state / attachment_sync 两张表（只加表，记录不变）。 */
    const val DATABASE = 6

    /** 3：计划带有时间范围、状态与关联；第 1、2 版的备份仍可导入。 */
    const val EXPORT = 3
}
