package com.shiguang.app.data.backup

import org.junit.Assert.assertArrayEquals
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.DataVersions
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.time.FixedClock
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupArchiveTest {
    private val clock = FixedClock(Instant.parse("2026-10-25T01:00:00.123Z"))
    private fun meta(day: LocalDate = LocalDate.of(2026, 10, 25)) = RecordMeta.new(clock, day = day)

    private val sample: List<Record> = listOf(
        PlanRecord(meta(), "读完第三章"),
        PlanRecord(meta(), "散步", doneAt = Instant.parse("2026-10-25T10:00:00.456Z")),
        SparkRecord(meta(LocalDate.of(2025, 12, 31)), "窗外下雨了 🌧️\n第二行"),
        SparkRecord(meta(), "周会前想到的", category = "工作"),
        QuoteRecord(meta(), "凡是过往，皆为序章。", source = "莎士比亚《暴风雨》", reflection = "别回头太久", category = "读书"),
        QuoteRecord(meta(), "只有句子"),
        MoodRecord(meta(), mood = "平静", note = "午后有阳光"),
        MoodRecord(meta(), mood = "想家"),
        EssayRecord(meta(), "很长的一段".repeat(2000), title = "慢"),
        EssayRecord(meta(), "没有标题的随笔"),
    )

    private fun export(records: List<Record> = sample): ByteArray =
        ByteArrayOutputStream().also { BackupArchive.write(it, records, clock.now(), "Asia/Shanghai", "0.1.0", 1) }.toByteArray()

    private fun read(bytes: ByteArray) = BackupArchive.read(ByteArrayInputStream(bytes))

    private fun problemOf(bytes: ByteArray): BackupProblem = assertThrows(BackupException::class.java) { read(bytes) }.problem

    /** 把导出的 ZIP 拆成「文件名 → 内容」，改动后重新打包，用来制造各种坏文件。 */
    private fun entries(bytes: ByteArray): MutableMap<String, ByteArray> {
        val map = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                map[e.name] = zip.readBytes()
            }
        }
        return map
    }

    private fun zip(entries: Map<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }.toByteArray()

    /** 改写 records.json，并让清单的字节数与校验值跟着更新（模拟「格式正确但内容不对」的备份）。 */
    private fun withRecords(json: String): ByteArray {
        val e = entries(export())
        val bytes = json.toByteArray()
        val manifest = JSONObject(e.getValue(BackupFormat.MANIFEST).toString(Charsets.UTF_8))
        manifest.getJSONArray("files").getJSONObject(0).put("bytes", bytes.size).put("sha256", BackupArchive.sha256(bytes))
        e[BackupFormat.RECORDS] = bytes
        e[BackupFormat.MANIFEST] = manifest.toString().toByteArray()
        return zip(e)
    }

    @Test
    fun everyKind_survivesRoundTrip_exactly() {
        val backup = read(export())
        assertEquals(sample, backup.records)
        assertEquals(sample.size, backup.manifest.total)
        assertEquals(DataVersions.EXPORT, backup.manifest.formatVersion)
        assertEquals(DataVersions.DATABASE, backup.manifest.databaseVersion)
        assertEquals(clock.now(), backup.manifest.exportedAt)
    }

    @Test
    fun emptyBackup_isValid() {
        assertEquals(emptyList<Record>(), read(export(emptyList())).records)
    }

    @Test
    fun notAZip_orEmpty_isRejected() {
        assertEquals(BackupProblem.NotABackup, problemOf("随便一段文字".toByteArray()))
        assertEquals(BackupProblem.NotABackup, problemOf(ByteArray(0)))
    }

    @Test
    fun truncatedFile_isCorrupted() {
        val bytes = export()
        assertEquals(BackupProblem.Corrupted, problemOf(bytes.copyOf(bytes.size / 2)))
        assertEquals(BackupProblem.Corrupted, problemOf(bytes.copyOf(40)))
    }

    @Test
    fun missingManifest_isRejected() {
        val e = entries(export()).apply { remove(BackupFormat.MANIFEST) }
        assertEquals(BackupProblem.NotABackup, problemOf(zip(e)))
    }

    @Test
    fun otherAppsZip_isRejected() {
        val e = entries(export())
        e[BackupFormat.MANIFEST] = JSONObject().put("format", "something-else").toString().toByteArray()
        assertEquals(BackupProblem.NotABackup, problemOf(zip(e)))
    }

    @Test
    fun newerFormat_isRejected() {
        val e = entries(export())
        val manifest = JSONObject(e.getValue(BackupFormat.MANIFEST).toString(Charsets.UTF_8)).put("formatVersion", DataVersions.EXPORT + 1)
        e[BackupFormat.MANIFEST] = manifest.toString().toByteArray()
        assertEquals(BackupProblem.TooNew, problemOf(zip(e)))
    }

    @Test
    fun changedRecords_failTheChecksum() {
        val e = entries(export())
        e[BackupFormat.RECORDS] = e.getValue(BackupFormat.RECORDS).toString(Charsets.UTF_8).replace("读完第三章", "读完第四章").toByteArray()
        assertEquals(BackupProblem.Corrupted, problemOf(zip(e)))
    }

    @Test
    fun countMismatch_isRejected() {
        val array = JSONArray(entries(export()).getValue(BackupFormat.RECORDS).toString(Charsets.UTF_8))
        array.remove(0)
        assertEquals(BackupProblem.Corrupted, problemOf(withRecords(array.toString())))
    }

    @Test
    fun badRecords_areRejected_withoutPartialResults() {
        fun firstRecordChanged(change: JSONObject.() -> Unit): ByteArray {
            val array = JSONArray(entries(export()).getValue(BackupFormat.RECORDS).toString(Charsets.UTF_8))
            array.getJSONObject(0).change()
            return withRecords(array.toString())
        }
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { put("kind", "Unknown") }))
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { put("id", " ") }))
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { put("day", "2026-13-01") }))
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { put("createdAt", "昨天") }))
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { put("text", "  ") }))
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { put("text", 42) }))
        assertEquals(BackupProblem.BadRecord, problemOf(firstRecordChanged { remove("text") }))
    }

    @Test
    fun duplicateIds_areRejected() {
        val array = JSONArray(entries(export()).getValue(BackupFormat.RECORDS).toString(Charsets.UTF_8))
        val id = array.getJSONObject(0).getString("id")
        array.getJSONObject(1).put("id", id)
        assertEquals(BackupProblem.BadRecord, problemOf(withRecords(array.toString())))
    }

    @Test
    fun unsafeOrUnknownEntries_areRejected() {
        val base = entries(export())
        assertEquals(BackupProblem.Unsafe, problemOf(zip(base + ("../evil.txt" to byteArrayOf(1)))))
        assertEquals(BackupProblem.Unsafe, problemOf(zip(base + ("/abs.txt" to byteArrayOf(1)))))
        assertEquals(BackupProblem.Unsafe, problemOf(zip(base + ("notes.txt" to byteArrayOf(1)))))
        assertEquals(BackupProblem.Unsafe, problemOf(zip(base + ("attachments/photo.jpg" to byteArrayOf(1)))))
    }

    @Test
    fun hugeEntry_isRejected_beforeReadingItAll() {
        val e = entries(export())
        val tooBig = ByteArray((BackupArchive.MAX_ENTRY_BYTES + 1).toInt())
        e[BackupFormat.RECORDS] = tooBig
        assertEquals(BackupProblem.TooLarge, problemOf(zip(e)))
    }

    private val photo = Attachments.newName("jpg")
    private val photoBytes = ByteArray(200_000) { (it * 7 % 256).toByte() }
    private val withPhoto = listOf(EssayRecord(meta(), "", title = "照片", attachments = listOf(photo)))

    private fun exportWithPhoto(): ByteArray = ByteArrayOutputStream().also {
        BackupArchive.write(
            it, withPhoto, clock.now(), "Asia/Shanghai", "0.1.0", 1,
            listOf(AttachmentSource(photo) { ByteArrayInputStream(photoBytes) }),
        )
    }.toByteArray()

    @Test
    fun attachments_roundTrip_andAreHandedOverByteForByte() {
        val received = mutableMapOf<String, ByteArray>()
        val backup = BackupArchive.read(ByteArrayInputStream(exportWithPhoto())) { name, data -> received[name] = data.readBytes() }
        assertEquals(withPhoto, backup.records)
        assertEquals(setOf(photo), backup.attachments)
        assertArrayEquals(photoBytes, received.getValue(photo))
    }

    @Test
    fun changedMissingOrUnlistedAttachments_areRejected() {
        val e = entries(exportWithPhoto())
        val path = BackupFormat.ATTACHMENTS_DIR + photo
        assertEquals(BackupProblem.Corrupted, problemOf(zip(e + (path to photoBytes.copyOf(100)))))
        assertEquals(BackupProblem.Corrupted, problemOf(zip(e - path)))
        val extra = BackupFormat.ATTACHMENTS_DIR + Attachments.newName("jpg")
        assertEquals(BackupProblem.Corrupted, problemOf(zip(e + (extra to byteArrayOf(1)))))
    }

    @Test
    fun version1Backups_withoutAttachments_stillRead() {
        val e = entries(export())
        val manifest = JSONObject(e.getValue(BackupFormat.MANIFEST).toString(Charsets.UTF_8)).put("formatVersion", 1)
        e[BackupFormat.MANIFEST] = manifest.toString().toByteArray()
        assertEquals(sample, read(zip(e)).records)
    }
}
