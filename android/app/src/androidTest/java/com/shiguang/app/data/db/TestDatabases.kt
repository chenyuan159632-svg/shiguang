package com.shiguang.app.data.db

/**
 * 设备测试里用到数据库文件名（打开、迁移、删除）时，一律先经过这里：
 * 正式数据库的名字（及其 -wal / -shm 等同名文件）直接拒绝。
 */
object TestDatabases {
    fun safeName(name: String): String {
        require(!name.startsWith(ShiguangDatabase.FILE_NAME)) { "测试不能使用正式数据库的文件名：$name" }
        return name
    }
}
