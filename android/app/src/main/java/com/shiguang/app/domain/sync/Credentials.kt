package com.shiguang.app.domain.sync

/**
 * 登录凭据的本地检查。
 *
 * 这里只挡「明显不对劲」的输入（少打一个字符、密码太短），真正的判断在云端。
 * 本地先挡一层是为了不发一个必然失败的请求，也让界面能把按钮提前禁掉，
 * 而不是让用户点了才知道。
 */
object Credentials {

    /** 注册时密码的最短长度。Supabase 默认允许 6 位，这里收得更紧一点。 */
    const val MIN_PASSWORD = 8

    /** 密码最长长度：Supabase 用 bcrypt 存密码，超过 72 字节的部分会被静默截掉。 */
    const val MAX_PASSWORD = 72

    /**
     * 登录前的检查：只要求邮箱像样、密码不为空。
     *
     * 刻意**不**检查密码长度：老账号可能是在别处用更短的密码注册的，
     * 本地拦下来会让人永远登不进去。
     */
    fun signInProblem(email: String, password: String): CloudFailure? = when {
        EmailAddress.normalize(email) == null -> CloudFailure.InvalidEmail
        password.isEmpty() -> CloudFailure.WeakPassword
        else -> null
    }

    /** 注册前的检查：邮箱像样，密码至少 [MIN_PASSWORD] 位。 */
    fun signUpProblem(email: String, password: String): CloudFailure? = when {
        EmailAddress.normalize(email) == null -> CloudFailure.InvalidEmail
        password.length < MIN_PASSWORD -> CloudFailure.WeakPassword
        else -> null
    }
}
