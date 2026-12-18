package com.shiguang.app.data.sync

import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudPull
import com.shiguang.app.domain.sync.CloudPush
import com.shiguang.app.domain.sync.CloudRecord
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** 云服务是否已经接好。没接好时应用照常可用，只是「登录」不可用并说明缺什么。 */
enum class CloudAvailability {
    /** 后端已接好，可以登录与同步。 */
    Ready,

    /** 还没有接入（缺少配置文件或密钥），只走本机。 */
    NotConfigured,
}

/** 邮箱验证码与密码共用账号和会话，验证码及密码均不落盘。 */
interface CloudAuth {
    val availability: CloudAvailability

    /** 当前登录的账号；没有登录时为 null。 */
    val account: StateFlow<Account?>

    /** 发送邮件和验证分开，验证通过才建立会话。 */
    suspend fun requestCode(email: String): Unit =
        throw com.shiguang.app.domain.sync.CloudException(com.shiguang.app.domain.sync.CloudFailure.NotConfigured, "OTP unavailable")
    suspend fun verifyCode(email: String, code: String): Unit =
        throw com.shiguang.app.domain.sync.CloudException(com.shiguang.app.domain.sync.CloudFailure.NotConfigured, "OTP unavailable")

    /** 登录；成功后 [account] 变为登录态。失败抛 [com.shiguang.app.domain.sync.CloudException]。 */
    suspend fun signIn(email: String, password: String): Account

    /** 注册。云端开了「邮箱确认」时返回 [SignUpOutcome.ConfirmationSent]，此时还没登录。 */
    suspend fun signUp(email: String, password: String): SignUpOutcome

    /** 发一封「重置密码」的邮件；不会登录，也不发验证码。 */
    suspend fun sendResetEmail(email: String)

    /** 退出登录：只清掉登录态，不动本机记录。 */
    suspend fun signOut()
}

/** 注册之后的状态：云端如果要求确认邮箱，就先不建立会话。 */
enum class SignUpOutcome {
    /** 云端没要求确认邮箱，注册即登录。 */
    SessionStarted,

    /** 已发确认邮件；用户点开链接之后才能登录。 */
    ConfirmationSent,
}

/**
 * 记录的云存储。所有方法都带 [uid]，实现方必须只在 `users/{uid}/` 之下读写，
 * 并让安全规则保证一个人读不到另一个人的数据。
 *
 * [push] 的约定（实现了冲突策略的一半）：云端若已有更新的版本，必须把这一条放进
 * [CloudPush.rejected] 并附上云端版本，不能直接覆盖——否则首次登录时先上传本机、
 * 再拉取合并的做法会盖掉云端更新的内容。
 */
interface CloudStore {
    /** 拉取 [cursor] 之后的变化（含删除标记）。[cursor] 为 null 表示从头拉。 */
    suspend fun pull(uid: String, cursor: String?): CloudPull

    /** 推送一批记录；`record` 为空、`deletedAt` 不为空表示墓碑。 */
    suspend fun push(uid: String, items: List<CloudRecord>): CloudPush
}

/** 附件（随笔里的照片、录音）。路径同样必须带 [uid]，只有本人能读写。 */
interface CloudFiles {
    suspend fun upload(uid: String, name: String, file: File)

    /** 把云端的附件写到 [target]；云端没有这个文件时抛 [CloudException]。 */
    suspend fun download(uid: String, name: String, target: File)
}
