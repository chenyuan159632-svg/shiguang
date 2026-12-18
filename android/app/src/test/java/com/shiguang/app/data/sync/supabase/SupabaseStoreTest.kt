package com.shiguang.app.data.sync.supabase

import com.shiguang.app.data.sync.CloudCodec
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.sync.CloudRecord
import com.shiguang.app.domain.time.FixedClock
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * 记录读写的 HTTP 约定：游标走服务端的 `rev`（设备时钟不可信），写入走 `sync_push` 一次判完。
 * 用假的传输层，不发真实请求。
 */
class SupabaseStoreTest {

    private val clock = FixedClock(Instant.parse("2026-11-15T00:00:00Z"))
    private val day = LocalDate.of(2026, 11, 15)
    private val config = SupabaseConfig("https://proj.supabase.co", "anon-key")

    private val sessionJson = JSONObject()
        .put("access_token", "a1")
        .put("refresh_token", "r1")
        .put("expires_at", 1894000000L)
        .put("user", JSONObject().put("id", "uid-1").put("email", "writer@qq.com"))

    private class FakeTransport(
        var reply: (HttpRequest) -> HttpResponse = { HttpResponse(200, ByteArray(0)) },
    ) : HttpTransport {
        val requests = mutableListOf<HttpRequest>()

        override suspend fun execute(request: HttpRequest): HttpResponse {
            requests += request
            return reply(request)
        }

        override suspend fun download(request: HttpRequest, target: File): Int {
            requests += request
            return 200
        }
    }

    private class MemorySecrets : SecretStore {
        private val values = mutableMapOf<String, String>()
        override fun read(key: String): String? = values[key]
        override fun write(key: String, value: String) {
            values[key] = value
        }
        override fun erase() {
            values.clear()
        }
    }

    private fun signedIn(transport: FakeTransport): SupabaseStore = runBlocking {
        transport.reply = { request ->
            if (request.url.contains("/auth/v1/token")) {
                HttpResponse(200, sessionJson.toString().toByteArray())
            } else {
                HttpResponse(200, "[]".toByteArray())
            }
        }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)
        auth.signIn("writer@qq.com", "correct horse")
        transport.requests.clear()
        SupabaseStore(config, transport, auth)
    }

    private fun spark(id: String) = SparkRecord(
        meta = RecordMeta(id, Instant.parse("2026-11-15T08:00:00Z"), Instant.parse("2026-11-15T09:00:00Z"), day),
        text = "窗台的薄荷冒了两片新叶",
    )

    @Test
    fun missingRecordsTableIsNotANetworkError() = runBlocking {
        val transport = FakeTransport()
        val store = signedIn(transport)
        transport.reply = { HttpResponse(404, byteArrayOf()) }
        val failure = runCatching { store.pull("uid-1", null) }.exceptionOrNull()
        assertEquals(com.shiguang.app.domain.sync.CloudFailure.MissingSchema,
            (failure as com.shiguang.app.domain.sync.CloudException).failure)
    }

    @Test
    fun pullAsksForChangesAfterTheCursorAndDecodesThem() = runBlocking {
        val transport = FakeTransport()
        val store = signedIn(transport)
        val row = JSONObject()
            .put("id", "r-1")
            .put("doc", CloudCodec.document(spark("r-1")))
            .put("rev", 7)
        transport.reply = { HttpResponse(200, JSONArray().put(row).toString().toByteArray()) }

        val page = store.pull("uid-1", "5")

        val url = transport.requests.single().url
        assertTrue(url, url.startsWith("https://proj.supabase.co/rest/v1/records?select=id,doc,rev"))
        assertTrue(url, url.contains("rev=gt.5"))
        assertTrue(url, url.contains("limit=200"))
        assertEquals("Bearer a1", transport.requests.single().headers["Authorization"])
        assertEquals("anon-key", transport.requests.single().headers["apikey"])
        assertEquals(1, page.records.size)
        assertEquals("r-1", page.records.single().id)
        assertEquals("窗台的薄荷冒了两片新叶", (page.records.single().record as SparkRecord).text)
        assertNull(page.cursor)
    }

    @Test
    fun aFullPageLeavesACursorSoTheNextRoundContinues() = runBlocking {
        val transport = FakeTransport()
        val store = signedIn(transport)
        val rows = JSONArray()
        repeat(200) { index ->
            rows.put(
                JSONObject()
                    .put("id", "r-$index")
                    .put("doc", CloudCodec.document(spark("r-$index")))
                    .put("rev", index + 1),
            )
        }
        transport.reply = { HttpResponse(200, rows.toString().toByteArray()) }

        val page = store.pull("uid-1", null)

        assertEquals(200, page.records.size)
        assertEquals("200", page.cursor)
        assertTrue(transport.requests.single().url.contains("rev=gt.0"))
    }

    @Test
    fun pushPostsTheDocumentsAndReadsBackWhatWasAccepted() = runBlocking {
        val transport = FakeTransport()
        val store = signedIn(transport)
        transport.reply = {
            HttpResponse(200, JSONObject().put("accepted", JSONArray().put("r-1")).toString().toByteArray())
        }

        val result = store.push("uid-1", listOf(CloudRecord.of(spark("r-1"))))

        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertEquals("https://proj.supabase.co/rest/v1/rpc/sync_push", request.url)
        assertEquals("application/json", request.headers["Content-Type"])
        val body = JSONObject(String(request.body!!, Charsets.UTF_8))
        val item = body.getJSONArray("items").getJSONObject(0)
        assertEquals("r-1", item.getString("id"))
        assertEquals("Spark", item.getJSONObject("doc").getString("kind"))
        assertEquals(listOf("r-1"), result.accepted)
        assertTrue(result.rejected.isEmpty())
    }

    @Test
    fun aDeletionIsSentAsATombstone() = runBlocking {
        val transport = FakeTransport()
        val store = signedIn(transport)
        transport.reply = {
            HttpResponse(200, JSONObject().put("accepted", JSONArray().put("r-2")).toString().toByteArray())
        }
        val deletedAt = Instant.parse("2026-11-15T10:00:00Z")

        store.push("uid-1", listOf(CloudRecord.deleted("r-2", deletedAt)))

        val body = JSONObject(String(transport.requests.single().body!!, Charsets.UTF_8))
        val doc = body.getJSONArray("items").getJSONObject(0).getJSONObject("doc")
        assertEquals("Tombstone", doc.getString("kind"))
        assertEquals(deletedAt.toEpochMilli(), doc.getLong("deletedAt"))
    }

    @Test
    fun aRejectedPushCarriesTheCloudVersionToAdopt() = runBlocking {
        val transport = FakeTransport()
        val store = signedIn(transport)
        val cloud = JSONObject()
            .put("id", "r-1")
            .put("doc", CloudCodec.document(spark("r-1")))
        transport.reply = {
            HttpResponse(
                200,
                JSONObject()
                    .put("accepted", JSONArray())
                    .put("rejected", JSONArray().put(cloud))
                    .toString()
                    .toByteArray(),
            )
        }

        val result = store.push("uid-1", listOf(CloudRecord.of(spark("r-1"))))

        assertEquals(1, result.rejected.size)
        assertEquals("r-1", result.rejected.single().id)
        assertEquals(Instant.parse("2026-11-15T09:00:00Z"), result.rejected.single().cloud.changedAt)
    }
}
