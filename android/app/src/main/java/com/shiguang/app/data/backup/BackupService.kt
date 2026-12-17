package com.shiguang.app.data.backup

import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/**
 * 导入前的预览：备份里的记录按手机上是否已有分成三类。
 * 只新增 [toAdd]；[same] 跳过；[conflicts] 是同一 id 但内容不同，保留手机上的版本。
 * 手机上有、备份里没有的记录不受影响。
 */
class ImportPreview internal constructor(
    val exportedAt: Instant,
    val toAdd: List<Record>,
    val same: Int,
    val conflicts: Int,
) {
    val total: Int get() = toAdd.size + same + conflicts
}

/** 导出的结果：写出并读回校验通过的条数，以及其中附件文件的个数。 */
class ExportResult(val count: Int, val attachments: Int)

/** 写出的内容：记录条数与附件个数，用来核对读回的文件。 */
class Exported internal constructor(val count: Int, val attachments: Int)

/**
 * 导出与导入：界面只经由它处理备份，读写记录仍只经过 [RecordRepository]。
 * 输入输出流由界面通过系统文件选择器（SAF）打开，这里不接触备份文件的路径；
 * 随笔的附件文件经 [attachments] 读写。
 */
class BackupService(
    private val records: RecordRepository,
    private val clock: AppClock,
    private val appVersionName: String,
    private val appVersionCode: Int,
    private val attachments: AttachmentStore,
) {
    /** 写出全部记录与它们引用的附件。手机上已经找不到的附件不写（记录照常写出）。 */
    suspend fun export(out: OutputStream): Exported {
        val all = records.all().sortedBy { it.meta.createdAt }
        val files = all.filterIsInstance<EssayRecord>()
            .flatMap { it.attachments }
            .distinct()
            .map { name -> name to attachments.file(name) }
            .filter { (_, file) -> file.isFile }
            .map { (name, file) -> AttachmentSource(name) { file.inputStream() } }
        BackupArchive.write(out, all, clock.now(), clock.zone().id, appVersionName, appVersionCode, files)
        return Exported(all.size, files.size)
    }

    /** 导出后读回刚写出的文件：能完整解析（含每个附件的校验值），且条数一致，才算导出成功。 */
    fun verifyExport(input: InputStream, expected: Exported): ExportResult {
        val backup = BackupArchive.read(input)
        if (backup.records.size != expected.count || backup.attachments.size != expected.attachments) {
            throw BackupException(BackupProblem.Corrupted, "读回的条数与写出的不一致")
        }
        return ExportResult(backup.records.size, backup.attachments.size)
    }

    /** 读入并校验备份，与手机上的记录比对；这一步不写数据库，附件先暂放在一旁。 */
    suspend fun preview(input: InputStream): ImportPreview {
        attachments.clearStaging()
        val backup = try {
            BackupArchive.read(input) { name, data -> attachments.stage(name, data) }
        } catch (e: Exception) {
            attachments.clearStaging()
            throw e
        }
        val existing = records.all().associateBy { it.meta.id }
        val toAdd = mutableListOf<Record>()
        var same = 0
        var conflicts = 0
        backup.records.forEach { record ->
            when (val mine = existing[record.meta.id]) {
                null -> toAdd += record
                record -> same++
                else -> conflicts++
            }
        }
        return ImportPreview(backup.manifest.exportedAt, toAdd, same, conflicts)
    }

    /**
     * 先把新增随笔的附件移进来，再在一个事务里写入新增的记录；记录失败则一条都不写
     * （已移进来的附件没有记录引用，之后会被清理）。返回写入的 id，供撤销。
     */
    suspend fun apply(preview: ImportPreview): List<String> {
        preview.toAdd.filterIsInstance<EssayRecord>().flatMap { it.attachments }.forEach(attachments::adopt)
        records.insertAll(preview.toAdd)
        attachments.clearStaging()
        return preview.toAdd.map { it.meta.id }
    }

    /** 撤销一次导入：只删除那次新增的记录（附件随后作为无人引用的文件被清理）。 */
    suspend fun undo(ids: List<String>) = records.deleteAll(ids)
}
