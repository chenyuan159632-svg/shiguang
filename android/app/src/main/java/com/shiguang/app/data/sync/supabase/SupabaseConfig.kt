package com.shiguang.app.data.sync.supabase

import com.shiguang.app.BuildConfig

/**
 * Supabase 项目的客户端配置。只有两样东西，都是可以公开的：
 * 项目 URL 与 anon key（匿名公钥，权限由 RLS 决定，泄露也读不到别人的数据）。
 * service_role key、SMTP 密码、用户密码之类的密钥一律不进客户端，也不在这个类里留位置。
 *
 * 值来自构建时读 `local.properties` 的 `supabase.url` / `supabase.anon.key`（见 docs/SUPABASE.md），
 * 没有填写时两者为空，[configured] 为 false，应用照常离线可用，登录入口会说明「尚未配置」。
 */
data class SupabaseConfig(val url: String, val anonKey: String) {

    val configured: Boolean get() = url.isNotBlank() && anonKey.isNotBlank()

    /** 去掉末尾斜杠，拼路径时不会出现双斜杠。 */
    val base: String get() = url.trim().trimEnd('/')

    companion object {
        fun fromBuild(): SupabaseConfig =
            SupabaseConfig(url = BuildConfig.SUPABASE_URL, anonKey = BuildConfig.SUPABASE_ANON_KEY)
    }
}
