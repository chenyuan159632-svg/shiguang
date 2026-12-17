package com.shiguang.app.data.sync.supabase

import com.shiguang.app.data.sync.CloudFiles
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import java.io.File

/**
 * 附件的云端读写：Supabase Storage，桶是私有的，路径一律 `{uid}/{文件名}`。
 *
 * 文件名本身是随机 UUID（见 `Attachments.newName`），路径里再带一层 uid，
 * 于是既不会重名，也不可能有人猜到别人的路径；桶上的 RLS 再挡一层。
 */
class SupabaseFiles(
    private val config: SupabaseConfig,
    private val transport: HttpTransport,
    private val auth: SupabaseAuth,
) : CloudFiles {

    override suspend fun upload(uid: String, name: String, file: File) {
        val response = transport.execute(
            HttpRequest(
                method = "POST",
                url = "${config.base}/storage/v1/object/$BUCKET/$uid/$name",
                headers = headers(auth.accessToken()) + mapOf(
                    "Content-Type" to contentType(name),
                    // 同一文件名重传时覆盖，不报「已存在」。
                    "x-upsert" to "true",
                ),
                body = file.readBytes(),
            ),
        )
        if (!response.ok) {
            val failure = if (response.code == 413) CloudFailure.QuotaExceeded else null
            throw httpFailure(response, failure)
        }
    }

    override suspend fun download(uid: String, name: String, target: File) {
        val code = transport.download(
            HttpRequest(
                method = "GET",
                url = "${config.base}/storage/v1/object/$BUCKET/$uid/$name",
                headers = headers(auth.accessToken()),
            ),
            target,
        )
        if (code in 200..299) return
        val failure = when (code) {
            401, 403 -> CloudFailure.Unauthorized
            404 -> CloudFailure.Unknown
            in 500..599 -> CloudFailure.Unavailable
            else -> CloudFailure.Unknown
        }
        throw CloudException(failure, "附件下载失败：HTTP $code")
    }

    private fun headers(access: String): Map<String, String> = mapOf(
        "apikey" to config.anonKey,
        "Authorization" to "Bearer $access",
    )

    private fun contentType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "heic", "heif" -> "image/heic"
        "gif" -> "image/gif"
        "m4a" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "amr" -> "audio/amr"
        "aac" -> "audio/aac"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        "3gp" -> "audio/3gpp"
        else -> "application/octet-stream"
    }

    companion object {
        /** 桶名：需要在 Supabase 控制台或 SQL 里建好，且必须是私有桶。 */
        const val BUCKET = "attachments"
    }
}
