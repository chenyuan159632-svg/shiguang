package com.shiguang.app.domain.sync

/**
 * 邮箱地址的规范化与脱敏。登录只有「邮箱 + 一次性验证码」两件事，不做密码，
 * 所以这里只需要判断「像不像一个邮箱」，不做更复杂的 RFC 校验——
 * 真正的有效性由云端发出验证码、用户收到并填回来证明。
 */
object EmailAddress {
    /** 本地部分 + @ + 至少一个点分域名；不接受空格、连续的点、以点开头或结尾。 */
    private val SHAPE = Regex("^[a-z0-9._%+\\-]+@[a-z0-9\\-]+(\\.[a-z0-9\\-]+)+$")

    /**
     * 去掉首尾空白、整体转小写；不像邮箱时返回 null（不猜、不纠正、不猜用户想打的是什么）。
     * 统一小写是因为邮箱的本地部分虽然理论上区分大小写，实际上没有人这么做，
     * 而大小写不一致会让「同一个邮箱注册出两个账号」。
     */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim().lowercase()
        if (trimmed.length !in 6..254) return null
        if (!SHAPE.matches(trimmed)) return null
        val local = trimmed.substringBefore('@')
        if (local.startsWith(".") || local.endsWith(".") || local.contains("..")) return null
        return trimmed
    }
}

/**
 * 邮箱脱敏：ab***@qq.com。只遮本地部分，域名留着——用户要能认出是自己的哪个邮箱，
 * 而域名不泄露身份。
 */
fun maskedEmail(email: String): String {
    val at = email.lastIndexOf('@')
    if (at <= 0) return email
    val local = email.substring(0, at)
    val domain = email.substring(at)
    val head = if (local.length >= 3) local.take(2) else local.take(1)
    return "$head***$domain"
}
