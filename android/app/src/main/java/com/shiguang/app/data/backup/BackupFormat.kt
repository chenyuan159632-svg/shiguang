package com.shiguang.app.data.backup

import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.PlanStatus
import com.shiguang.app.domain.record.PlanType
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/**
 * 备份文件的格式：一个 ZIP，里面是
 * - `manifest.json`：格式标识与版本、应用与数据库版本、导出时间、各类条数、各文件的字节数与 SHA-256；
 * - `records.json`：全部记录，字段名可读，不照搬数据库列名；
 * - `attachments/`：随笔的附件（照片等）原样存放，文件名与记录里的一致；第 1 版为空。
 * 明文，不加密；校验值只用来发现损坏，不能防篡改。
 */
internal object BackupFormat {
    const val FORMAT = "shiguang-backup"
    const val MANIFEST = "manifest.json"
    const val RECORDS = "records.json"
    const val ATTACHMENTS_DIR = "attachments/"

    fun recordsToJson(records: List<Record>): String =
        JSONArray().apply { records.forEach { put(recordToJson(it)) } }.toString(2)

    fun recordToJson(record: Record): JSONObject = JSONObject().apply {
        put("id", record.meta.id)
        put("kind", record.kind.name)
        put("createdAt", record.meta.createdAt.toString())
        put("updatedAt", record.meta.updatedAt.toString())
        put("day", record.meta.day.toString())
        when (record) {
            is PlanRecord -> {
                put("text", record.text)
                putOpt("doneAt", record.doneAt?.toString())
                put("planType", record.type.name)
                put("startDate", record.startDate.toString())
                put("endDate", record.endDate.toString())
                put("planStatus", record.status.name)
                putOpt("description", record.description)
                putOpt("parentId", record.parentId)
                putOpt("originalStartDate", record.originalStartDate?.toString())
                putOpt("originalEndDate", record.originalEndDate?.toString())
                putOpt("reminderAt", record.reminderAt?.toString())
                putOpt("priority", record.priority)
                putOpt("note", record.note)
            }
            is SparkRecord -> {
                put("text", record.text)
                putOpt("category", record.category)
            }
            is QuoteRecord -> {
                put("text", record.text)
                putOpt("source", record.source)
                putOpt("reflection", record.reflection)
                putOpt("category", record.category)
            }
            is MoodRecord -> {
                put("mood", record.mood)
                put("note", record.note)
            }
            is EssayRecord -> {
                putOpt("title", record.title)
                put("body", record.body)
                if (record.attachments.isNotEmpty()) put("attachments", JSONArray(record.attachments))
            }
        }
    }

    /** 解析一条记录；任何不合规的地方都以 [BackupException] 指出第几条、哪里不对。 */
    fun recordFromJson(json: JSONObject, index: Int): Record {
        fun bad(why: String): Nothing = throw BackupException(BackupProblem.BadRecord, "第 ${index + 1} 条：$why")
        fun optText(name: String): String? =
            if (json.has(name) && !json.isNull(name)) json.get(name) as? String ?: bad("$name 不是文字") else null
        fun text(name: String): String = optText(name) ?: bad("缺少 $name")
        fun instant(name: String): Instant = runCatching { Instant.parse(text(name)) }.getOrElse { bad("$name 不是有效时间") }
        fun date(name: String): LocalDate = runCatching { LocalDate.parse(text(name)) }.getOrElse { bad("$name 不是有效日期") }
        fun optDate(name: String): LocalDate? = optText(name)?.let { runCatching { LocalDate.parse(it) }.getOrElse { bad("$name 不是有效日期") } }
        fun enumType(name: String): PlanType? = optText(name)?.let { runCatching { PlanType.valueOf(it) }.getOrElse { bad("$name 无法识别") } }
        fun enumStatus(name: String): PlanStatus? = optText(name)?.let { runCatching { PlanStatus.valueOf(it) }.getOrElse { bad("$name 无法识别") } }

        val id = text("id").takeIf { it.isNotBlank() } ?: bad("id 为空")
        val kind = RecordKind.entries.find { it.name == text("kind") } ?: bad("类型无法识别")
        val day = runCatching { LocalDate.parse(text("day")) }.getOrElse { bad("day 不是有效日期") }
        val meta = RecordMeta(id, instant("createdAt"), instant("updatedAt"), day)
        return when (kind) {
            RecordKind.Plan -> {
                val doneAt = optText("doneAt")?.let { runCatching { Instant.parse(it) }.getOrElse { bad("doneAt 不是有效时间") } }
                PlanRecord(
                    meta, text("text").takeIf { it.isNotBlank() } ?: bad("计划内容为空"), doneAt,
                    enumType("planType") ?: PlanType.Daily, optDate("startDate") ?: day, optDate("endDate") ?: day,
                    enumStatus("planStatus") ?: if (doneAt == null) PlanStatus.InProgress else PlanStatus.Completed,
                    optText("description"), optText("parentId"), optDate("originalStartDate"), optDate("originalEndDate"),
                    optText("reminderAt")?.let { runCatching { Instant.parse(it) }.getOrElse { bad("reminderAt 不是有效时间") } },
                    if (json.has("priority") && !json.isNull("priority")) json.optInt("priority", -1).takeIf { it >= 0 } ?: bad("priority 无效") else null,
                    optText("note"),
                )
            }
            RecordKind.Spark -> SparkRecord(meta, text("text").takeIf { it.isNotBlank() } ?: bad("灵光内容为空"), optText("category"))
            RecordKind.Quote -> QuoteRecord(
                meta,
                text("text").takeIf { it.isNotBlank() } ?: bad("金句原文为空"),
                optText("source"),
                optText("reflection"),
                optText("category"),
            )
            RecordKind.Mood -> MoodRecord(meta, text("mood").takeIf { it.isNotBlank() } ?: bad("缺少心情标签"), optText("note").orEmpty())
            RecordKind.Essay -> {
                val title = optText("title")
                val body = optText("body").orEmpty()
                val attachments = if (json.has("attachments") && !json.isNull("attachments")) {
                    val array = json.get("attachments") as? JSONArray ?: bad("attachments 不是列表")
                    (0 until array.length()).map { i ->
                        (array.get(i) as? String)?.takeIf(Attachments::isValidName) ?: bad("附件名不合规")
                    }
                } else {
                    emptyList()
                }
                if (attachments.toSet().size != attachments.size) bad("附件重复")
                if (title.isNullOrBlank() && body.isBlank() && attachments.isEmpty()) bad("随笔标题、正文和照片都为空")
                EssayRecord(meta, body, title, attachments)
            }
        }
    }

    fun recordsFromJson(text: String): List<Record> {
        val array = runCatching { JSONArray(text) }.getOrElse {
            throw BackupException(BackupProblem.Corrupted, "records.json 不是有效的 JSON 数组")
        }
        return (0 until array.length()).map { i ->
            val item = array.optJSONObject(i) ?: throw BackupException(BackupProblem.BadRecord, "第 ${i + 1} 条不是对象")
            recordFromJson(item, i)
        }
    }
}

/** 备份清单。[files] 是除清单本身之外每个文件的字节数与 SHA-256。 */
internal data class Manifest(
    val formatVersion: Int,
    val appVersionName: String,
    val appVersionCode: Int,
    val databaseVersion: Int,
    val exportedAt: Instant,
    val zone: String,
    val counts: Map<RecordKind, Int>,
    val total: Int,
    val files: List<FileEntry>,
) {
    data class FileEntry(val path: String, val bytes: Long, val sha256: String)

    fun toJson(): String = JSONObject().apply {
        put("format", BackupFormat.FORMAT)
        put("formatVersion", formatVersion)
        put("app", JSONObject().put("versionName", appVersionName).put("versionCode", appVersionCode))
        put("databaseVersion", databaseVersion)
        put("exportedAt", exportedAt.toString())
        put("zone", zone)
        put("counts", JSONObject().apply {
            RecordKind.entries.forEach { put(it.name, counts[it] ?: 0) }
            put("total", total)
        })
        put("files", JSONArray().apply {
            files.forEach { put(JSONObject().put("path", it.path).put("bytes", it.bytes).put("sha256", it.sha256)) }
        })
    }.toString(2)

    companion object {
        /** 只解析结构；版本是否兼容由读取方判断。 */
        fun parse(text: String): Manifest {
            fun bad(why: String): Nothing = throw BackupException(BackupProblem.NotABackup, why)
            val json = runCatching { JSONObject(text) }.getOrElse { bad("manifest.json 不是有效的 JSON") }
            if (json.optString("format") != BackupFormat.FORMAT) bad("不是拾光的备份文件")
            return runCatching {
                val counts = json.getJSONObject("counts")
                val files = json.getJSONArray("files")
                Manifest(
                    formatVersion = json.getInt("formatVersion"),
                    appVersionName = json.getJSONObject("app").getString("versionName"),
                    appVersionCode = json.getJSONObject("app").getInt("versionCode"),
                    databaseVersion = json.getInt("databaseVersion"),
                    exportedAt = Instant.parse(json.getString("exportedAt")),
                    zone = json.getString("zone"),
                    counts = RecordKind.entries.associateWith { counts.optInt(it.name, 0) },
                    total = counts.getInt("total"),
                    files = (0 until files.length()).map { i ->
                        val f = files.getJSONObject(i)
                        FileEntry(f.getString("path"), f.getLong("bytes"), f.getString("sha256"))
                    },
                )
            }.getOrElse { if (it is BackupException) throw it else bad("manifest.json 缺少必要信息") }
        }
    }
}

/** 备份不能使用的原因；界面据此给出一句可理解的提示。 */
enum class BackupProblem { NotABackup, TooNew, Corrupted, BadRecord, Unsafe, TooLarge }

class BackupException(val problem: BackupProblem, detail: String) : Exception(detail)
