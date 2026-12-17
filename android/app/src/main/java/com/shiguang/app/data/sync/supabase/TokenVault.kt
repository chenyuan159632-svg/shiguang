package com.shiguang.app.data.sync.supabase

import com.shiguang.app.domain.sync.Account
import org.json.JSONObject
import java.time.Instant

/** 一次登录会话：访问令牌、刷新令牌、过期时间，以及用来显示与隔离数据的账号。 */
data class Session(
    val access: String,
    val refresh: String,
    val expiresAt: Instant,
    val account: Account,
)

/**
 * 存一小段敏感字符串的地方。正式实现用 Android Keystore 加密
 * （[KeystoreSecretStore]），测试用内存实现。
 */
interface SecretStore {
    fun read(key: String): String?

    fun write(key: String, value: String)

    /** 抹掉所有内容（退出登录、令牌失效时）。 */
    fun erase()
}

/**
 * 令牌仓：只存 [Session]，只从 [SecretStore] 拿加密后的字节。
 *
 * 这里刻意只放「令牌」这一件事：
 * - 不进 Room、不进普通设置、不进日志、不进导出备份、不进界面；
 * - 读不出来（换机、清数据、Keystore 重置）就当没登录，让用户重新登录一次，
 *   而不是让应用崩在解密失败上。
 */
class TokenVault(private val secrets: SecretStore) {

    fun load(): Session? = runCatching {
        secrets.read(KEY)?.let { decode(JSONObject(it)) }
    }.getOrNull()

    fun save(session: Session) {
        secrets.write(KEY, encode(session).toString())
    }

    fun clear() {
        secrets.erase()
    }

    private fun encode(session: Session): JSONObject = JSONObject().apply {
        put("access", session.access)
        put("refresh", session.refresh)
        put("expiresAt", session.expiresAt.toEpochMilli())
        put("uid", session.account.uid)
        put("email", session.account.email)
    }

    private fun decode(json: JSONObject): Session = Session(
        access = json.getString("access"),
        refresh = json.getString("refresh"),
        expiresAt = Instant.ofEpochMilli(json.getLong("expiresAt")),
        account = Account(json.getString("uid"), json.getString("email")),
    )

    private companion object {
        const val KEY = "session"
    }
}
