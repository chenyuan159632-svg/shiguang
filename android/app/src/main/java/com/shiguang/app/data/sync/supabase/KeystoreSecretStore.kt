package com.shiguang.app.data.sync.supabase

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 用 Android Keystore 里的 AES 密钥加密一小段文本，再放进自己的偏好文件。
 *
 * 为什么不用普通 SharedPreferences：令牌等同于密码，root 或备份工具能直接读明文偏好；
 * 而 Keystore 的密钥不出安全硬件，拷走文件也解不开。
 * 为什么不引入 security-crypto：那个库已停止维护，而这里只需要「加密一个字符串」，
 * 三十行系统 API 就够了。
 *
 * 密钥被系统清掉（换机、恢复出厂、锁屏密码被移除）时读不出来：
 * 这时当作没登录，让用户重新收一次验证码，而不是崩在解密失败上。
 */
class KeystoreSecretStore(context: Context) : SecretStore {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun read(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return runCatching {
            val separator = stored.indexOf(':')
            require(separator > 0) { "令牌格式不对" }
            val iv = Base64.decode(stored.substring(0, separator), Base64.NO_WRAP)
            val payload = Base64.decode(stored.substring(separator + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        }.getOrElse {
            // 解不开就丢掉，别留一段永远解不开的数据。
            erase()
            null
        }
    }

    override fun write(key: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val payload = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val stored = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(payload, Base64.NO_WRAP)
        prefs.edit { putString(key, stored) }
    }

    override fun erase() {
        prefs.edit { clear() }
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val FILE_NAME = "sync-session"
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "shiguang.sync.session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
