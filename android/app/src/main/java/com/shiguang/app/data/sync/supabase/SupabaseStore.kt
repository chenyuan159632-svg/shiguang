package com.shiguang.app.data.sync.supabase

import com.shiguang.app.data.sync.CloudCodec
import com.shiguang.app.data.sync.CloudStore
import com.shiguang.app.domain.sync.CloudPull
import com.shiguang.app.domain.sync.CloudPush
import com.shiguang.app.domain.sync.CloudRecord
import com.shiguang.app.domain.sync.PushRejection
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneOffset

/**
 * 记录与设置的云端读写，走 Supabase 的 PostgREST。
 *
 * 读：`GET /rest/v1/records?select=id,doc&rev=gt.{cursor}&order=rev.asc&limit=200`。
 * 游标用的是服务端自增的 `rev`，不是客户端的 `updatedAt`——设备时钟不可信，
 * 拿别人的钟当游标会漏条。
 *
 * 写：`POST /rest/v1/rpc/sync_push`。判定「谁更新」必须在服务端一次做完：
 * 客户端先读再写会在两台设备同时同步时丢数据。
 */
class SupabaseStore(
    private val config: SupabaseConfig,
    private val transport: HttpTransport,
    private val auth: SupabaseAuth,
) : CloudStore {

    override suspend fun pull(uid: String, cursor: String?): CloudPull {
        val from = cursor ?: "0"
        val url = "${config.base}/rest/v1/records?select=id,doc,rev" +
            "&rev=gt.$from&order=rev.asc&limit=$PAGE"
        val response = transport.execute(
            HttpRequest(method = "GET", url = url, headers = headers(access = auth.accessToken())),
        )
        if (response.code == 404) throw com.shiguang.app.domain.sync.CloudException(
            com.shiguang.app.domain.sync.CloudFailure.MissingSchema, "Sync endpoint missing",
        )
        if (!response.ok) throw httpFailure(response)

        val rows = JSONArray(response.text)
        val items = ArrayList<CloudRecord>(rows.length())
        var lastRev = cursor
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val id = row.getString("id")
            val doc = row.getJSONObject("doc")
            items += CloudCodec.parse(id, doc)
            lastRev = row.optLong("rev").toString()
        }
        // 不满一页说明已经到最新；返回 null 让引擎停下，而不是再空跑一轮。
        val next = if (rows.length() < PAGE) null else lastRev
        return CloudPull(items, next)
    }

    override suspend fun push(uid: String, items: List<CloudRecord>): CloudPush {
        val payload = JSONObject().put(
            "items",
            JSONArray().apply {
                items.forEach { item ->
                    put(JSONObject().put("id", item.id).put("doc", item.toDocument()))
                }
            },
        )
        val response = transport.execute(
            HttpRequest(
                method = "POST",
                url = "${config.base}/rest/v1/rpc/sync_push",
                headers = headers(access = auth.accessToken()) + ("Content-Type" to "application/json"),
                body = payload.toString().toByteArray(Charsets.UTF_8),
            ),
        )
        if (response.code == 404) throw com.shiguang.app.domain.sync.CloudException(
            com.shiguang.app.domain.sync.CloudFailure.MissingSchema, "Sync endpoint missing",
        )
        if (!response.ok) throw httpFailure(response)

        val json = JSONObject(response.text)
        val accepted = json.optJSONArray("accepted")?.let { array ->
            List(array.length()) { array.getString(it) }
        }.orEmpty()
        val rejected = json.optJSONArray("rejected")?.let { array ->
            List(array.length()) { index ->
                val entry = array.getJSONObject(index)
                val id = entry.getString("id")
                PushRejection(id, CloudCodec.parse(id, entry.getJSONObject("doc")))
            }
        }.orEmpty()
        return CloudPush(accepted, rejected)
    }

    private fun CloudRecord.toDocument(): JSONObject = when (val body = record) {
        null -> {
            // 墓碑没有正文，day 只是占位：取删除时刻那一天，不引入本机时区差异。
            val at = deletedAt ?: error("云端记录要么有内容，要么是删除标记")
            CloudCodec.tombstone(id, at.atZone(ZoneOffset.UTC).toLocalDate(), at)
        }
        else -> CloudCodec.document(body)
    }

    private fun headers(access: String): Map<String, String> = mapOf(
        "apikey" to config.anonKey,
        "Authorization" to "Bearer $access",
        "Accept" to "application/json",
    )

    private companion object {
        const val PAGE = 200
    }
}
