package com.shiguang.app.data.sync

import com.shiguang.app.data.backup.BackupService
import com.shiguang.app.domain.time.AppClock
import java.io.File
import java.time.format.DateTimeFormatter

/**
 * 同步前给本机留一份完整备份。首次登录（本机数据第一次上传到云端）之前必须先留一份：
 * 上传与合并任何一步出意外，用户都还能拿回同步前的样子。
 */
fun interface LocalSnapshot {
    /** 留一份；返回写出的文件。失败就抛异常——宁可这次不同步，也不在没有备份的情况下动数据。 */
    suspend fun take(reason: String): File?
}

/**
 * 留在应用私有目录（不是用户选的导出位置）：自动、静默、不打扰。
 * 与手动导出的备份是两件事，互不替换；设置页的「最近导出」不会因为这里写入而变化。
 */
class PrivateSnapshot(
    private val backup: BackupService,
    val dir: File,
    private val clock: AppClock,
) : LocalSnapshot {

    override suspend fun take(reason: String): File {
        dir.mkdirs()
        val name = "${sanitize(reason)}-${STAMP.format(clock.now())}.zip"
        val file = File(dir, name)
        file.outputStream().use { out -> backup.export(out) }
        return file
    }

    private fun sanitize(reason: String): String = reason.filter { it.isLetterOrDigit() || it == '-' }.take(24)

    companion object {
        /** 只留最近几份，免得应用私有空间越攒越大。 */
        const val KEEP = 3

        private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(java.time.ZoneId.systemDefault())

        /** 清掉旧的快照，只留最新 [KEEP] 份。 */
        fun prune(dir: File, keep: Int = KEEP) {
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".zip") }?.sortedByDescending { it.name }
                ?: return
            files.drop(keep).forEach { it.delete() }
        }
    }
}

/** 测试与不需要留底的地方用它。 */
object NoSnapshot : LocalSnapshot {
    override suspend fun take(reason: String): File? = null
}
