package com.shiguang.app.data.sync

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
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.CloudRecord
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/**
 * 云端一条记录的文档格式（与本地数据库列、与备份文件都不共用，各自单独演进）。
 * 一个文档就是一条记录：
 * ```
 * { "schema": 1, "kind": "Plan", "createdAt": 1763000000000, "updatedAt": …, "day": "2026-11-14",
 *   "deletedAt": null, "fields": { …各类型专属字段… } }
 * ```
 * 时间是毫秒数（云端按数字存，便于比较与排序）；`deletedAt` 有值即删除标记（墓碑），
 * 这时除 id 与时间之外不再保留内容。路径固定为 `users/{uid}/records/{id}`，
 * 附件在 `users/{uid}/attachments/{name}`，都由安全规则限制为本人可读写。
 */
object CloudCodec {
    const val SCHEMA = 1

    fun recordPath(uid: String, id: String): String = "users/$uid/records/$id"

    fun attachmentPath(uid: String, name: String): String = "users/$uid/attachments/$name"

    fun document(record: Record): JSONObject = JSONObject().apply {
        put("schema", SCHEMA)
        put("kind", record.kind.name)
        put("createdAt", record.meta.createdAt.toEpochMilli())
        put("updatedAt", record.meta.updatedAt.toEpochMilli())
        put("day", record.meta.day.toString())
        put("fields", fields(record))
    }

    /** 删除标记：只留 id、删除时间与「这一条曾经属于哪天」，便于另一台设备按天刷新页面。 */
    fun tombstone(id: String, day: LocalDate, at: Instant): JSONObject = JSONObject().apply {
        put("schema", SCHEMA)
        put("kind", "Tombstone")
        put("createdAt", at.toEpochMilli())
        put("updatedAt", at.toEpochMilli())
        put("day", day.toString())
        put("deletedAt", at.toEpochMilli())
        put("fields", JSONObject())
    }

    fun parse(id: String, json: JSONObject): CloudRecord {
        fun bad(why: String): Nothing =
            throw CloudException(CloudFailure.Unknown, "云端记录 $id 格式不对：$why")

        if (json.optInt("schema", 0) != SCHEMA) bad("schema 不认识")
        val day = runCatching { LocalDate.parse(json.getString("day")) }.getOrElse { bad("day 不是有效日期") }
        val deletedAt = if (json.has("deletedAt") && !json.isNull("deletedAt")) {
            Instant.ofEpochMilli(json.getLong("deletedAt"))
        } else {
            null
        }
        if (deletedAt != null) return CloudRecord.deleted(id, deletedAt)

        val kind = RecordKind.entries.find { it.name == json.optString("kind") } ?: bad("kind 无法识别")
        val meta = RecordMeta(
            id = id,
            createdAt = Instant.ofEpochMilli(json.getLong("createdAt")),
            updatedAt = Instant.ofEpochMilli(json.getLong("updatedAt")),
            day = day,
        )
        val f = json.optJSONObject("fields") ?: JSONObject()
        fun optText(name: String): String? = if (f.has(name) && !f.isNull(name)) f.getString(name) else null
        fun text(name: String): String = optText(name) ?: bad("缺少 $name")
        // 时间是数字，不能用 getString（电脑上的 org.json 与安卓自带的行为不同）
        fun optInstant(name: String): Instant? =
            if (f.has(name) && !f.isNull(name)) Instant.ofEpochMilli(f.getLong(name)) else null
        fun optionalText(name: String): String? = if (f.has(name) && !f.isNull(name)) f.getString(name) else null
        fun optionalDate(name: String): LocalDate? =
            optionalText(name)?.let { runCatching { LocalDate.parse(it) }.getOrElse { _ -> bad("$name 不是有效日期") } }

        return CloudRecord.of(
            when (kind) {
                RecordKind.Plan -> PlanRecord(
                    meta = meta,
                    text = text("text"),
                    doneAt = optInstant("doneAt"),
                    type = optionalText("planType")?.let { name ->
                        PlanType.entries.find { it.name == name } ?: bad("planType 无法识别")
                    } ?: PlanType.Daily,
                    startDate = optionalDate("startDate") ?: day,
                    endDate = optionalDate("endDate") ?: day,
                    status = optionalText("planStatus")?.let { name ->
                        PlanStatus.entries.find { it.name == name } ?: bad("planStatus 无法识别")
                    } ?: PlanStatus.InProgress,
                    description = optionalText("description"),
                    parentId = optionalText("parentId"),
                    originalStartDate = optionalDate("originalStartDate"),
                    originalEndDate = optionalDate("originalEndDate"),
                    reminderAt = optInstant("reminderAt"),
                    priority = if (f.has("priority") && !f.isNull("priority")) f.getInt("priority") else null,
                    note = optionalText("note"),
                )
                RecordKind.Spark -> SparkRecord(meta, text("text"), optionalText("category"))
                RecordKind.Quote -> QuoteRecord(
                    meta,
                    text("text"),
                    optionalText("source"),
                    optionalText("reflection"),
                    optionalText("category"),
                )
                RecordKind.Mood -> MoodRecord(meta, text("mood"), optionalText("note").orEmpty())
                RecordKind.Essay -> {
                    val names = if (f.has("attachments") && !f.isNull("attachments")) {
                        val array = f.get("attachments") as? JSONArray ?: bad("attachments 不是列表")
                        (0 until array.length()).map { i ->
                            (array.get(i) as? String)?.takeIf(Attachments::isValidName) ?: bad("附件名不合规")
                        }
                    } else {
                        emptyList()
                    }
                    EssayRecord(meta, optionalText("body").orEmpty(), optionalText("title"), names)
                }
            },
        )
    }

    /** 各类型专属字段；公共字段（id、kind、三个时间、day）在文档顶层。 */
    private fun fields(record: Record): JSONObject = JSONObject().apply {
        when (record) {
            is PlanRecord -> {
                put("text", record.text)
                putOpt("doneAt", record.doneAt?.toEpochMilli())
                put("planType", record.type.name)
                put("startDate", record.startDate.toString())
                put("endDate", record.endDate.toString())
                put("planStatus", record.status.name)
                putOpt("description", record.description)
                putOpt("parentId", record.parentId)
                putOpt("originalStartDate", record.originalStartDate?.toString())
                putOpt("originalEndDate", record.originalEndDate?.toString())
                putOpt("reminderAt", record.reminderAt?.toEpochMilli())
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
                putOpt("note", record.note.takeIf { it.isNotEmpty() })
            }
            is EssayRecord -> {
                putOpt("title", record.title)
                put("body", record.body)
                if (record.attachments.isNotEmpty()) put("attachments", JSONArray(record.attachments))
            }
        }
    }

    private fun JSONObject.putOpt(name: String, value: Any?) {
        if (value != null) put(name, value)
    }
}
