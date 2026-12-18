package com.shiguang.app.data.sync.supabase

import com.shiguang.app.data.sync.CloudAuth
import com.shiguang.app.data.sync.CloudAvailability
import com.shiguang.app.data.sync.SignUpOutcome
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.time.AppClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.time.Duration
import java.time.Instant

/**
 * Supabase Auth 的邮箱验证码及密码登录。
 *
 * 验证码走 otp 和 verify，密码相关端点如下：
 * - [signIn]：`POST /auth/v1/token?grant_type=password`
 * - [signUp]：`POST /auth/v1/signup`（云端开了邮箱确认时，这里只发出一封确认邮件）
 * - [sendResetEmail]：`POST /auth/v1/recover`
 *
 * 密码只在请求体里出现一次，不保存、不打印；令牌只进 [TokenVault]（Keystore 加密）。
 */
class SupabaseAuth(
    private val config: SupabaseConfig,
    private val transport: HttpTransport,
    private val vault: TokenVault,
    private val clock: AppClock,
) : CloudAuth {

    override val availability: CloudAvailability
        get() = if (config.configured) CloudAvailability.Ready else CloudAvailability.NotConfigured

    private var session: Session? = vault.load()
    private val _account = MutableStateFlow(session?.account)
    override val account: StateFlow<Account?> = _account.asStateFlow()
    private val refreshLock = Mutex()

    override suspend fun requestCode(email: String) {
        requireConfigured()
        val body = JSONObject().put("email", email).put("create_user", true)
        val response = transport.execute(post("/auth/v1/otp", body))
        if (!response.ok) {
            val failure = when (response.code) {
                429 -> CloudFailure.RateLimited
                400, 422 -> CloudFailure.InvalidEmail
                else -> CloudFailure.Unavailable
            }
            throw CloudException(failure, "OTP request HTTP ${response.code}")
        }
    }

    override suspend fun verifyCode(email: String, code: String) {
        requireConfigured()
        if (code.length !in 6..10 || code.any { it !in '0'..'9' }) {
            throw CloudException(CloudFailure.InvalidCredentials, "Invalid OTP format")
        }
        val body = JSONObject().put("email", email).put("token", code).put("type", "email")
        val response = transport.execute(post("/auth/v1/verify", body))
        if (!response.ok) {
            val failure = when (response.code) {
                429 -> CloudFailure.RateLimited
                400, 401, 403, 422 -> CloudFailure.InvalidCredentials
                else -> CloudFailure.Unavailable
            }
            throw CloudException(failure, "OTP verification HTTP ${response.code}")
        }
        store(parseSession(JSONObject(response.text), fallbackEmail = email))
    }

    override suspend fun signIn(email: String, password: String): Account {
        requireConfigured()
        val response = transport.execute(
            post(
                path = "/auth/v1/token?grant_type=password",
                body = JSONObject().put("email", email).put("password", password),
            ),
        )
        if (!response.ok) throw loginFailure(response)
        val session = parseSession(JSONObject(response.text), fallbackEmail = email)
        store(session)
        return session.account
    }

    override suspend fun signUp(email: String, password: String): SignUpOutcome {
        requireConfigured()
        val response = transport.execute(
            post(
                path = "/auth/v1/signup",
                body = JSONObject().put("email", email).put("password", password),
            ),
        )
        if (!response.ok) {
            val text = response.text
            val failure: CloudFailure? = when {
                response.code == 422 && text.contains("already", ignoreCase = true) -> CloudFailure.EmailTaken
                response.code == 422 -> CloudFailure.WeakPassword
                response.code == 429 -> CloudFailure.RateLimited
                text.contains("weak_password", ignoreCase = true) -> CloudFailure.WeakPassword
                else -> null
            }
            throw httpFailure(response, failure)
        }
        // 云端关了「确认邮箱」时，注册响应里直接带会话；开了就只有一个 user。
        val json = JSONObject(response.text)
        val started = json.optString("access_token").isNotBlank()
        return if (started) {
            store(parseSession(json, fallbackEmail = email))
            SignUpOutcome.SessionStarted
        } else {
            SignUpOutcome.ConfirmationSent
        }
    }

    override suspend fun sendResetEmail(email: String) {
        requireConfigured()
        val response = transport.execute(
            post(path = "/auth/v1/recover", body = JSONObject().put("email", email)),
        )
        when {
            response.ok -> return
            response.code == 429 -> throw CloudException(CloudFailure.RateLimited, "发信太频繁")
            response.code == 400 -> throw CloudException(CloudFailure.InvalidEmail, "Supabase 不接受这个邮箱")
            else -> throw httpFailure(response)
        }
    }

    override suspend fun signOut() {
        val current = session
        if (current != null && config.configured) {
            // 让服务端也把这次会话作废；失败不影响本机退出登录。
            runCatching {
                transport.execute(
                    HttpRequest(
                        method = "POST",
                        url = "${config.base}/auth/v1/logout",
                        headers = authHeaders() + ("Authorization" to "Bearer ${current.access}"),
                    ),
                )
            }
        }
        clear()
    }

    /** 没登录时抛 [CloudFailure.Unauthorized]，让同步停下而不是对着空令牌重试。 */
    internal suspend fun accessToken(): String = validSession().access

    internal suspend fun uid(): String = validSession().account.uid

    internal suspend fun validSession(): Session {
        val current = session ?: throw CloudException(CloudFailure.Unauthorized, "没有登录")
        val fresh = clock.now().plus(REFRESH_MARGIN).isBefore(current.expiresAt)
        if (fresh) return current
        return refreshLock.withLock {
            val latest = session ?: throw CloudException(CloudFailure.Unauthorized, "没有登录")
            if (clock.now().plus(REFRESH_MARGIN).isBefore(latest.expiresAt)) return@withLock latest
            refresh(latest)
        }
    }

    private suspend fun refresh(current: Session): Session {
        val response = transport.execute(
            post(
                path = "/auth/v1/token?grant_type=refresh_token",
                body = JSONObject().put("refresh_token", current.refresh),
            ),
        )
        if (!response.ok) {
            // 刷新失败说明会话已经不能用了：清掉，等用户重新登录。
            clear()
            throw CloudException(CloudFailure.Unauthorized, "登录已失效，请重新登录")
        }
        val session = parseSession(JSONObject(response.text), fallbackEmail = current.account.email)
        store(session)
        return session
    }

    /**
     * 登录失败的归类。Supabase 对「密码错」和「邮箱没确认」都回 400，
     * 只能从响应体里的 error / error_code 分辨；辨别不出来时按「密码错」处理，
     * 因为那是最常见的情况，也不会泄漏某个邮箱是否注册过。
     */
    private fun loginFailure(response: HttpResponse): CloudException {
        val text = response.text
        val failure = when {
            response.code == 429 -> CloudFailure.RateLimited
            text.contains("email_not_confirmed", ignoreCase = true) -> CloudFailure.EmailNotConfirmed
            text.contains("Email not confirmed", ignoreCase = true) -> CloudFailure.EmailNotConfirmed
            response.code == 400 || response.code == 401 || response.code == 403 -> CloudFailure.InvalidCredentials
            else -> null
        }
        return httpFailure(response, failure)
    }

    private fun post(path: String, body: JSONObject) = HttpRequest(
        method = "POST",
        url = config.base + path,
        headers = authHeaders() + ("Content-Type" to "application/json"),
        body = body.toString().toByteArray(Charsets.UTF_8),
    )

    /** 登录相关端点用 anon key 作为 `apikey` 与 `Authorization`（Supabase 的约定）。 */
    private fun authHeaders(): Map<String, String> = mapOf(
        "apikey" to config.anonKey,
        "Authorization" to "Bearer ${config.anonKey}",
        "Accept" to "application/json",
    )

    private fun parseSession(json: JSONObject, fallbackEmail: String): Session {
        val access = json.optString("access_token").ifBlank {
            throw CloudException(CloudFailure.Unknown, "登录响应里没有 access_token")
        }
        val refresh = json.optString("refresh_token").ifBlank {
            throw CloudException(CloudFailure.Unknown, "登录响应里没有 refresh_token")
        }
        val expiresAt = when {
            json.has("expires_at") -> Instant.ofEpochSecond(json.getLong("expires_at"))
            json.has("expires_in") -> clock.now().plusSeconds(json.getLong("expires_in"))
            else -> clock.now().plus(EXPIRES_FALLBACK)
        }
        val user = json.optJSONObject("user")
        val uid = user?.optString("id").orEmpty().ifBlank {
            throw CloudException(CloudFailure.Unknown, "登录响应里没有用户 id")
        }
        val email = user?.optString("email").orEmpty().ifBlank { fallbackEmail }
        return Session(access = access, refresh = refresh, expiresAt = expiresAt, account = Account(uid, email))
    }

    private fun store(session: Session) {
        this.session = session
        vault.save(session)
        _account.value = session.account
    }

    private fun clear() {
        session = null
        vault.clear()
        _account.value = null
    }

    private fun requireConfigured() {
        if (!config.configured) {
            throw CloudException(CloudFailure.NotConfigured, "缺少 Supabase URL 或 anon key，见 docs/SUPABASE.md")
        }
    }

    private companion object {
        /** 提前一分钟刷新，避免刚好在请求途中过期。 */
        val REFRESH_MARGIN: Duration = Duration.ofSeconds(60)

        val EXPIRES_FALLBACK: Duration = Duration.ofHours(1)
    }
}
