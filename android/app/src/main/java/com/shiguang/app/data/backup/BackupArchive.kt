package com.shiguang.app.data.backup

import com.shiguang.app.domain.DataVersions
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.Record
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 读出并校验过的备份：清单、全部记录，以及备份里附件的文件名。 */
internal class ParsedBackup(val manifest: Manifest, val records: List<Record>, val attachments: Set<String>)

/** 要写进备份的一个附件：文件名与打开它的方式（会打开两次：先算校验值，再写入）。 */
internal class AttachmentSource(val name: String, val open: () -> InputStream)

/** 写出与读入 ZIP 备份。只处理字节流，不接触数据库与 Android 文件系统，便于在电脑上测试。 */
internal object BackupArchive {
    /** 清单与记录文件解压后的上限；拾光的文字记录远小于此，超出多半是损坏或恶意文件。附件不设上限。 */
    const val MAX_ENTRY_BYTES = 64L * 1024 * 1024

    fun write(
        out: OutputStream,
        records: List<Record>,
        exportedAt: Instant,
        zone: String,
        appVersionName: String,
        appVersionCode: Int,
        attachments: List<AttachmentSource> = emptyList(),
    ) {
        val recordsBytes = BackupFormat.recordsToJson(records).toByteArray(Charsets.UTF_8)
        val attachmentEntries = attachments.map { a ->
            val (bytes, sha) = a.open().use { digest(it, null) }
            Manifest.FileEntry(BackupFormat.ATTACHMENTS_DIR + a.name, bytes, sha)
        }
        val manifest = Manifest(
            formatVersion = DataVersions.EXPORT,
            appVersionName = appVersionName,
            appVersionCode = appVersionCode,
            databaseVersion = DataVersions.DATABASE,
            exportedAt = exportedAt,
            zone = zone,
            counts = records.groupingBy { it.kind }.eachCount(),
            total = records.size,
            files = listOf(Manifest.FileEntry(BackupFormat.RECORDS, recordsBytes.size.toLong(), sha256(recordsBytes))) +
                attachmentEntries,
        )
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(BackupFormat.MANIFEST))
            zip.write(manifest.toJson().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(BackupFormat.RECORDS))
            zip.write(recordsBytes)
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(BackupFormat.ATTACHMENTS_DIR))
            zip.closeEntry()
            attachments.forEach { a ->
                zip.putNextEntry(ZipEntry(BackupFormat.ATTACHMENTS_DIR + a.name))
                a.open().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * 读入并逐项校验：条目安全（不许路径穿越、重复、未知或超大的条目）、清单与版本、
     * 每个文件的字节数与 SHA-256、记录条数、每条记录的字段，以及 id 不重复。
     * 任何一项不过都抛 [BackupException]，不会返回部分结果。
     * 附件边读边交给 [onAttachment]（例如暂存到磁盘），不放进内存；不需要时直接丢弃。
     * 校验失败时 [onAttachment] 可能已经收到一部分附件，调用方要自己丢弃它们。
     */
    fun read(input: InputStream, onAttachment: (name: String, data: InputStream) -> Unit = { _, _ -> }): ParsedBackup {
        val entries = mutableMapOf<String, ByteArray>()
        val attachments = mutableMapOf<String, Pair<Long, String>>()
        try {
            ZipInputStream(input).use { zip ->
                var sawAny = false
                while (true) {
                    val entry = zip.nextEntry ?: break
                    sawAny = true
                    val name = entry.name
                    if (name.startsWith("/") || name.contains('\\') || name.split('/').any { it == ".." }) {
                        throw BackupException(BackupProblem.Unsafe, "不安全的文件路径：$name")
                    }
                    if (entry.isDirectory) {
                        if (name != BackupFormat.ATTACHMENTS_DIR) throw BackupException(BackupProblem.Unsafe, "未知的目录：$name")
                        continue
                    }
                    if (name.startsWith(BackupFormat.ATTACHMENTS_DIR)) {
                        val file = name.removePrefix(BackupFormat.ATTACHMENTS_DIR)
                        if (!Attachments.isValidName(file)) throw BackupException(BackupProblem.Unsafe, "不认识的附件：$name")
                        if (file in attachments) throw BackupException(BackupProblem.Unsafe, "重复的文件：$name")
                        attachments[file] = digest(zip) { onAttachment(file, it) }
                        continue
                    }
                    if (name != BackupFormat.MANIFEST && name != BackupFormat.RECORDS) {
                        throw BackupException(BackupProblem.Unsafe, "未知的文件：$name")
                    }
                    if (name in entries) throw BackupException(BackupProblem.Unsafe, "重复的文件：$name")
                    entries[name] = readLimited(zip)
                }
                if (!sawAny) throw BackupException(BackupProblem.NotABackup, "不是 ZIP 文件，或文件是空的")
            }
        } catch (e: IOException) {
            // ZipException，以及截断文件在 Android 上抛出的 EOFException
            throw BackupException(BackupProblem.Corrupted, "ZIP 文件已损坏或不完整")
        }

        val manifestBytes = entries[BackupFormat.MANIFEST] ?: throw BackupException(BackupProblem.NotABackup, "缺少 manifest.json")
        val manifest = Manifest.parse(manifestBytes.toString(Charsets.UTF_8))
        if (manifest.formatVersion > DataVersions.EXPORT) {
            throw BackupException(BackupProblem.TooNew, "备份格式版本 ${manifest.formatVersion}，高于本应用支持的 ${DataVersions.EXPORT}")
        }
        if (manifest.formatVersion < 1) throw BackupException(BackupProblem.NotABackup, "备份格式版本无效")

        val listed = manifest.files.map { it.path }
        val expected = setOf(BackupFormat.RECORDS) + attachments.keys.map { BackupFormat.ATTACHMENTS_DIR + it }
        if (listed.toSet() != expected || listed.size != expected.size) {
            throw BackupException(BackupProblem.Corrupted, "清单里的文件列表不对")
        }
        manifest.files.forEach { f ->
            val (bytes, sha) = if (f.path == BackupFormat.RECORDS) {
                val data = entries[f.path] ?: throw BackupException(BackupProblem.Corrupted, "缺少 ${f.path}")
                data.size.toLong() to sha256(data)
            } else {
                attachments.getValue(f.path.removePrefix(BackupFormat.ATTACHMENTS_DIR))
            }
            if (bytes != f.bytes || sha != f.sha256.lowercase()) {
                throw BackupException(BackupProblem.Corrupted, "${f.path} 与清单的校验值不符")
            }
        }

        val records = BackupFormat.recordsFromJson(entries.getValue(BackupFormat.RECORDS).toString(Charsets.UTF_8))
        val duplicate = records.groupingBy { it.meta.id }.eachCount().entries.firstOrNull { it.value > 1 }
        if (duplicate != null) throw BackupException(BackupProblem.BadRecord, "有重复的 id")
        val counts = records.groupingBy { it.kind }.eachCount()
        if (records.size != manifest.total || manifest.counts.any { (kind, n) -> (counts[kind] ?: 0) != n }) {
            throw BackupException(BackupProblem.Corrupted, "记录条数与清单不符")
        }
        return ParsedBackup(manifest, records, attachments.keys)
    }

    /**
     * 读完 [input]，返回字节数与 SHA-256；[sink] 不为空时同时把内容交给它。
     * [sink] 没读完的部分也会读完，校验值总是覆盖整个文件。
     */
    private fun digest(input: InputStream, sink: ((InputStream) -> Unit)?): Pair<Long, String> {
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val counting = object : InputStream() {
            override fun read(): Int = input.read().also { if (it >= 0) { md.update(it.toByte()); total++ } }
            override fun read(b: ByteArray, off: Int, len: Int): Int =
                input.read(b, off, len).also { if (it > 0) { md.update(b, off, it); total += it } }
            override fun close() = Unit // 不关掉外层的 ZIP 流
        }
        sink?.invoke(counting)
        val buffer = ByteArray(64 * 1024)
        while (counting.read(buffer) >= 0) Unit
        return total to md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > MAX_ENTRY_BYTES) throw BackupException(BackupProblem.TooLarge, "文件过大")
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
