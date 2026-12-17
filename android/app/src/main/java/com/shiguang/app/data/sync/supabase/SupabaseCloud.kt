package com.shiguang.app.data.sync.supabase

import android.content.Context
import com.shiguang.app.data.sync.CloudFiles
import com.shiguang.app.data.sync.CloudSettings
import com.shiguang.app.data.sync.CloudStore
import com.shiguang.app.data.sync.SyncSettings
import com.shiguang.app.data.sync.SyncSettingsCodec
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.SystemClock
import org.json.JSONArray
import org.json.JSONObject

/**
 * 一个 Supabase 项目的四个入口：登录、记录、附件、设置。
 *
 * 组装点只有这一处，[com.shiguang.app.AppContainer] 拿它换掉 [com.shiguang.app.data.sync.UnconfiguredCloud]。
 * 所有实现都只依赖 `HttpTransport` 与项目的 URL / anon key，没有第三方 SDK，
 * 因此换掉后端时只需要再写一个同样四个接口的实现。
 */
class SupabaseCloud(
    context: Context,
    config: SupabaseConfig,
    clock: AppClock = SystemClock,
    transport: HttpTransport = UrlConnectionTransport(),
) {
    val auth: SupabaseAuth = SupabaseAuth(
        config = config,
        transport = transport,
        vault = TokenVault(KeystoreSecretStore(context)),
        clock = clock,
    )

    val store: CloudStore = SupabaseStore(config, transport, auth)

    val files: CloudFiles = SupabaseFiles(config, transport, auth)

    val settings: CloudSettings = SupabaseSettings(config, transport, auth)
}

/**
 * 每账号一份的设置，存在 PostgREST 的 `settings` 表里（一行一个账号）。
 * 表由 `docs/supabase/schema.sql` 建好，RLS 只允许本人读写这一行。
 */
class SupabaseSettings(
    private val config: SupabaseConfig,
    private val transport: HttpTransport,
    private val auth: SupabaseAuth,
) : CloudSettings {

    override suspend fun put(uid: String, settings: SyncSettings) {
        val body = JSONArray().put(
            JSONObject()
                .put("user_id", uid)
                .put("doc", SyncSettingsCodec.document(settings))
                .put("updated_at", settings.updatedAt.toEpochMilli()),
        )
        val response = transport.execute(
            HttpRequest(
                method = "POST",
                url = "${config.base}/rest/v1/settings?on_conflict=user_id",
                headers = headers() + mapOf(
                    "Content-Type" to "application/json",
                    // 同一个账号只有一行：再写就覆盖，不报主键冲突。
                    "Prefer" to "resolution=merge-duplicates,return=minimal",
                ),
                body = body.toString().toByteArray(Charsets.UTF_8),
            ),
        )
        if (!response.ok) throw httpFailure(response)
    }

    override suspend fun get(uid: String): SyncSettings? {
        val response = transport.execute(
            HttpRequest(
                method = "GET",
                url = "${config.base}/rest/v1/settings?select=doc&user_id=eq.$uid&limit=1",
                headers = headers(),
            ),
        )
        if (!response.ok) throw httpFailure(response)
        val rows = JSONArray(response.text)
        if (rows.length() == 0) return null
        return SyncSettingsCodec.parse(rows.getJSONObject(0).getJSONObject("doc"))
    }

    private suspend fun headers(): Map<String, String> = mapOf(
        "apikey" to config.anonKey,
        "Authorization" to "Bearer ${auth.accessToken()}",
        "Accept" to "application/json",
    )
}
