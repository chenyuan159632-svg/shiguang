package com.shiguang.app.data.sync.supabase

import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownServiceException
import javax.net.ssl.SSLException

/** 一次 HTTP 请求。故意做成最朴素的结构，方便测试时换成假实现。 */
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
)

/** 响应只保留状态码与字节体：解码交给调用方，错误信息的解释也由调用方决定。 */
data class HttpResponse(val code: Int, val body: ByteArray) {
    val text: String get() = String(body, Charsets.UTF_8)

    val ok: Boolean get() = code in 200..299
}

/**
 * 传输层。所有网络都在这里发生，且只在 [Dispatchers.IO] 上；
 * 界面与同步逻辑只见到「请求进、响应出」，不接触 [HttpURLConnection]。
 */
interface HttpTransport {
    suspend fun execute(request: HttpRequest): HttpResponse

    /** 把响应体直接写进 [target]（附件可能很大，不在内存里转一道）；返回状态码。 */
    suspend fun download(request: HttpRequest, target: File): Int
}

/**
 * 用 JDK 自带的 [HttpURLConnection]。项目里不需要 OkHttp：一共十来个请求，
 * 少一个依赖就少一份体积与一份需要审查的网络库。
 *
 * 网络层失败（没网、解析不了域名、超时、TLS 被切断）统一折成 [CloudFailure.Offline]：
 * 对用户来说都是「等有网再试」，重试由 WorkManager 负责。
 */
internal class UrlConnectionTransport(private val timeoutMillis: Int = 20_000) : HttpTransport {

    override suspend fun execute(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val connection = open(request)
        try {
            writeBody(connection, request)
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            HttpResponse(code, stream?.use { it.readBytes() } ?: ByteArray(0))
        } catch (e: IOException) {
            throw offline(e)
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun download(request: HttpRequest, target: File): Int = withContext(Dispatchers.IO) {
        val connection = open(request)
        try {
            writeBody(connection, request)
            val code = connection.responseCode
            if (code in 200..299) {
                target.parentFile?.mkdirs()
                val partial = File(target.parentFile, "${target.name}.part")
                connection.inputStream.use { input ->
                    partial.outputStream().use { output -> input.copyTo(output, DEFAULT_BUFFER_SIZE) }
                }
                if (!partial.renameTo(target)) {
                    target.delete()
                    partial.renameTo(target)
                }
            }
            code
        } catch (e: IOException) {
            throw offline(e)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(request: HttpRequest): HttpURLConnection =
        (URL(request.url).openConnection() as HttpURLConnection).apply {
            requestMethod = request.method
            connectTimeout = timeoutMillis
            readTimeout = timeoutMillis
            // 附件可能上百 KB，别让默认的 0 长度流模式把请求体截断
            if (request.body != null) setFixedLengthStreamingMode(request.body.size)
            request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
            instanceFollowRedirects = false
        }

    private fun writeBody(connection: HttpURLConnection, request: HttpRequest) {
        val body = request.body ?: return
        connection.doOutput = true
        connection.outputStream.use { it.write(body) }
    }

    private fun offline(e: IOException): CloudException {
        val failure = when (e) {
            is SSLException, is UnknownServiceException -> CloudFailure.Unavailable
            else -> CloudFailure.Offline
        }
        return CloudException(failure, e.message ?: "网络请求失败", e)
    }

    private companion object {
        const val DEFAULT_BUFFER_SIZE = 64 * 1024
    }
}

/**
 * 把 HTTP 状态码翻译成用户能理解的原因。[override] 用于个别端点有自己的语义
 * （例如验证码错误是 403，但那不是「登录过期」）。
 */
internal fun httpFailure(response: HttpResponse, override: CloudFailure? = null): CloudException {
    val failure = override ?: when (response.code) {
        401, 403 -> CloudFailure.Unauthorized
        413 -> CloudFailure.QuotaExceeded
        429 -> CloudFailure.RateLimited
        in 500..599 -> CloudFailure.Unavailable
        else -> CloudFailure.Unknown
    }
    return CloudException(failure, "HTTP ${response.code}：${response.text.take(200)}")
}
