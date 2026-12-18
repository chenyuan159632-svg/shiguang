package com.shiguang.app.data.sync.supabase

import com.shiguang.app.data.sync.CloudAvailability
import com.shiguang.app.data.sync.SignUpOutcome
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.time.FixedClock
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * Supabase 邮箱 + 密码登录的客户端约定：请求长什么样、错误怎么归类、令牌放哪里。
 * 用假的 [HttpTransport]，一个字节都不会真的发出去。
 */
class SupabaseAuthTest {

    private val clock = FixedClock(Instant.parse("2026-11-15T00:00:00Z"))
    private val config = SupabaseConfig("https://proj.supabase.co/", "anon-key")

    private val sessionJson = JSONObject()
        .put("access_token", "a1")
        .put("refresh_token", "r1")
        .put("expires_at", 1794000000L)
        .put("user", JSONObject().put("id", "uid-1").put("email", "writer@qq.com"))

    private class FakeTransport(
        private val reply: (HttpRequest) -> HttpResponse,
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
        val values = mutableMapOf<String, String>()

        override fun read(key: String): String? = values[key]

        override fun write(key: String, value: String) {
            values[key] = value
        }

        override fun erase() {
            values.clear()
        }
    }

    private fun body(request: HttpRequest): JSONObject =
        JSONObject(String(request.body ?: ByteArray(0), Charsets.UTF_8))

    @Test
    fun otpUsesSameAccountAndRetainsLeadingZeroes() = runBlocking {
        val fake = FakeTransport { HttpResponse(200, sessionJson.toString().toByteArray()) }
        val auth = SupabaseAuth(config, fake, TokenVault(MemorySecrets()), clock)
        auth.requestCode("writer@qq.com")
        assertNull(auth.account.value)
        assertTrue(fake.requests.first().url.endsWith("/auth/v1/otp"))
        assertTrue(body(fake.requests.first()).getBoolean("create_user"))
        auth.verifyCode("writer@qq.com", "01234567")
        assertTrue(fake.requests.last().url.endsWith("/auth/v1/verify"))
        assertEquals("01234567", body(fake.requests.last()).getString("token"))
        assertEquals("email", body(fake.requests.last()).getString("type"))
        assertEquals("uid-1", auth.account.value?.uid)
    }

    @Test
    fun otpRejectsExpiredCodesAndBacksOff() = runBlocking {
        val fake = FakeTransport { HttpResponse(if (it.url.endsWith("otp")) 429 else 403, byteArrayOf()) }
        val auth = SupabaseAuth(config, fake, TokenVault(MemorySecrets()), clock)
        assertEquals(CloudFailure.RateLimited, (runCatching { auth.requestCode("a@qq.com") }.exceptionOrNull() as CloudException).failure)
        assertEquals(CloudFailure.InvalidCredentials, (runCatching { auth.verifyCode("a@qq.com", "123456") }.exceptionOrNull() as CloudException).failure)
        assertNull(auth.account.value)
    }

    @Test
    fun signingInPostsThePasswordAndKeepsOnlyTheSession() = runBlocking {
        val secrets = MemorySecrets()
        val transport = FakeTransport { HttpResponse(200, sessionJson.toString().toByteArray()) }
        val auth = SupabaseAuth(config, transport, TokenVault(secrets), clock)

        val account = auth.signIn("writer@qq.com", "correct horse")

        assertEquals("uid-1", account.uid)
        assertEquals("writer@qq.com", account.email)
        assertEquals("uid-1", auth.account.value?.uid)
        assertEquals("a1", TokenVault(secrets).load()?.access)
        // 密码只出现在请求体里，一次；令牌只进 Keystore 加密的 vault。
        val stored = secrets.values.values.joinToString()
        assertTrue(!stored.contains("correct horse"))

        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertEquals("https://proj.supabase.co/auth/v1/token?grant_type=password", request.url)
        assertEquals("anon-key", request.headers["apikey"])
        assertEquals("application/json", request.headers["Content-Type"])
        assertEquals("writer@qq.com", body(request).getString("email"))
        assertEquals("correct horse", body(request).getString("password"))
    }

    @Test
    fun aWrongPasswordIsNotTreatedAsAnExpiredSession() = runBlocking {
        val transport = FakeTransport {
            HttpResponse(400, """{"error":"invalid_grant","error_description":"Invalid login credentials"}""".toByteArray())
        }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)

        val failure = runCatching { auth.signIn("writer@qq.com", "wrong") }
            .exceptionOrNull() as CloudException

        assertEquals(CloudFailure.InvalidCredentials, failure.failure)
        assertNull(auth.account.value)
    }

    @Test
    fun anUnconfirmedEmailIsToldApartFromAWrongPassword() = runBlocking {
        val transport = FakeTransport {
            HttpResponse(400, """{"error":"email_not_confirmed","error_code":"email_not_confirmed"}""".toByteArray())
        }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)

        val failure = runCatching { auth.signIn("writer@qq.com", "correct horse") }
            .exceptionOrNull() as CloudException

        assertEquals(CloudFailure.EmailNotConfirmed, failure.failure)
        assertNull(auth.account.value)
    }

    @Test
    fun signingUpWithConfirmationOnOnlySendsTheMail() = runBlocking {
        val secrets = MemorySecrets()
        val transport = FakeTransport {
            HttpResponse(200, """{"id":"uid-1","email":"writer@qq.com","confirmation_sent_at":"2026-11-15T00:00:00Z"}""".toByteArray())
        }
        val auth = SupabaseAuth(config, transport, TokenVault(secrets), clock)

        val outcome = auth.signUp("writer@qq.com", "correct horse")

        assertEquals(SignUpOutcome.ConfirmationSent, outcome)
        assertNull(auth.account.value)
        assertNull(TokenVault(secrets).load())
        assertEquals("https://proj.supabase.co/auth/v1/signup", transport.requests.single().url)
    }

    @Test
    fun signingUpWithConfirmationOffStartsTheSessionRightAway() = runBlocking {
        val transport = FakeTransport { HttpResponse(200, sessionJson.toString().toByteArray()) }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)

        val outcome = auth.signUp("writer@qq.com", "correct horse")

        assertEquals(SignUpOutcome.SessionStarted, outcome)
        assertEquals("uid-1", auth.account.value?.uid)
    }

    @Test
    fun anAddressThatIsAlreadyRegisteredIsNotReportedAsAWeakPassword() = runBlocking {
        val transport = FakeTransport {
            HttpResponse(422, """{"code":422,"error_code":"user_already_exists","msg":"User already registered"}""".toByteArray())
        }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)

        val failure = runCatching { auth.signUp("writer@qq.com", "correct horse") }
            .exceptionOrNull() as CloudException

        assertEquals(CloudFailure.EmailTaken, failure.failure)
    }

    @Test
    fun theResetMailIsRequestedWithTheAddressOnly() = runBlocking {
        val transport = FakeTransport { HttpResponse(200, ByteArray(0)) }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)

        auth.sendResetEmail("writer@qq.com")

        val request = transport.requests.single()
        assertEquals("https://proj.supabase.co/auth/v1/recover", request.url)
        assertEquals("writer@qq.com", body(request).getString("email"))
        assertNull(auth.account.value)
    }

    @Test
    fun askingForMailTooOftenSaysSo() = runBlocking {
        val transport = FakeTransport { HttpResponse(429, "{}".toByteArray()) }
        val auth = SupabaseAuth(config, transport, TokenVault(MemorySecrets()), clock)

        val failure = runCatching { auth.sendResetEmail("writer@qq.com") }
            .exceptionOrNull() as CloudException

        assertEquals(CloudFailure.RateLimited, failure.failure)
    }

    @Test
    fun withoutConfigurationNothingIsSent() = runBlocking {
        val transport = FakeTransport { HttpResponse(200, ByteArray(0)) }
        val auth = SupabaseAuth(SupabaseConfig("", ""), transport, TokenVault(MemorySecrets()), clock)

        val failure = runCatching { auth.signIn("writer@qq.com", "correct horse") }
            .exceptionOrNull() as CloudException

        assertEquals(CloudFailure.NotConfigured, failure.failure)
        assertEquals(CloudAvailability.NotConfigured, auth.availability)
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun anExpiredTokenIsRefreshedBeforeItIsUsed() = runBlocking {
        val secrets = MemorySecrets()
        val expired = JSONObject(sessionJson.toString()).put("expires_at", 1L)
        val refreshed = JSONObject(sessionJson.toString())
            .put("access_token", "a2")
            .put("expires_at", 1795000000L)
        val transport = FakeTransport { request ->
            if (request.url.contains("grant_type=refresh_token")) {
                HttpResponse(200, refreshed.toString().toByteArray())
            } else {
                HttpResponse(200, expired.toString().toByteArray())
            }
        }
        val auth = SupabaseAuth(config, transport, TokenVault(secrets), clock)
        auth.signIn("writer@qq.com", "correct horse")

        assertEquals("a2", auth.accessToken())
        assertEquals("https://proj.supabase.co/auth/v1/token?grant_type=refresh_token", transport.requests.last().url)
        assertEquals("r1", body(transport.requests.last()).getString("refresh_token"))
        assertEquals("a2", TokenVault(secrets).load()?.access)
    }

    @Test
    fun whenRefreshingFailsTheSignInIsDropped() = runBlocking {
        val secrets = MemorySecrets()
        val expired = JSONObject(sessionJson.toString()).put("expires_at", 1L)
        val transport = FakeTransport { request ->
            if (request.url.contains("grant_type=refresh_token")) {
                HttpResponse(401, "{}".toByteArray())
            } else {
                HttpResponse(200, expired.toString().toByteArray())
            }
        }
        val auth = SupabaseAuth(config, transport, TokenVault(secrets), clock)
        auth.signIn("writer@qq.com", "correct horse")

        val failure = runCatching { auth.accessToken() }.exceptionOrNull() as CloudException

        assertEquals(CloudFailure.Unauthorized, failure.failure)
        assertNull(auth.account.value)
        assertNull(TokenVault(secrets).load())
    }

    @Test
    fun signingOutClearsTheVaultAndTellsTheServer() = runBlocking {
        val secrets = MemorySecrets()
        val transport = FakeTransport { HttpResponse(200, sessionJson.toString().toByteArray()) }
        val auth = SupabaseAuth(config, transport, TokenVault(secrets), clock)
        auth.signIn("writer@qq.com", "correct horse")

        auth.signOut()

        assertNull(auth.account.value)
        assertNull(TokenVault(secrets).load())
        assertTrue(secrets.values.isEmpty())
        assertTrue(transport.requests.last().url.endsWith("/auth/v1/logout"))
    }
}
