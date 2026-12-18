package com.shiguang.app.data.sync

import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.Credentials
import com.shiguang.app.domain.sync.EmailAddress
import com.shiguang.app.domain.sync.SyncSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import java.time.Instant

/**
 * 设置页看到的一切同步状态。没有登录时 [account] 为空，应用照常本地工作。
 * 只放显示需要的东西，不含任何令牌、验证码。
 */
data class SyncUiState(
    val availability: CloudAvailability = CloudAvailability.NotConfigured,
    val account: Account? = null,
    val running: Boolean = false,
    val lastSyncAt: Instant? = null,
    val pushed: Int = 0,
    val pulled: Int = 0,
    val deleted: Int = 0,
    val attachments: Int = 0,
    val conflicts: Int = 0,
    val keptLocal: Int = 0,
    val tookCloud: Int = 0,
    val deletedLocal: Int = 0,
    val keptOverDeletion: Int = 0,
    val failure: CloudFailure? = null,
    /** 本机同步过另一个账号，等用户确认是否把本机记录传到新账号。 */
    val needsConfirmation: Boolean = false,
) {
    val signedIn: Boolean get() = account != null

    /** 有东西可显示的上次同步：有失败原因，或者真同步过。 */
    val hasHistory: Boolean get() = lastSyncAt != null || failure != null
}

/**
 * 设置页与同步之间的唯一接口。界面只依赖它，不认识 Firebase、WorkManager 或任何网络细节，
 * 后台要换实现时页面一行都不用改。
 */
interface SyncController {
    val state: StateFlow<SyncUiState>

    /** 重新读一遍账号与上次同步结果（打开应用、回到设置页时调用）。 */
    fun refresh()

    /** 发送邮件和验证分开，验证通过才建立会话。 */
    suspend fun requestCode(email: String): Unit =
        throw com.shiguang.app.domain.sync.CloudException(com.shiguang.app.domain.sync.CloudFailure.NotConfigured, "OTP unavailable")
    suspend fun verifyCode(email: String, code: String): Unit =
        throw com.shiguang.app.domain.sync.CloudException(com.shiguang.app.domain.sync.CloudFailure.NotConfigured, "OTP unavailable")

    /** 登录；邮箱不像样抛 [CloudFailure.InvalidEmail]，密码为空抛 [CloudFailure.WeakPassword]。 */
    suspend fun signIn(email: String, password: String)

    /** 注册；返回是否已经建立会话（云端要求确认邮箱时为 false）。 */
    suspend fun signUp(email: String, password: String): Boolean

    /** 发一封找回密码的邮件；不登录、不发验证码。 */
    suspend fun sendResetEmail(email: String)

    /** 立即同步。会抛 [CloudException]，界面据此显示原因。 */
    suspend fun syncNow(confirmedNewAccount: Boolean = false): SyncSummary

    /** 退出登录：只清登录态，本机记录一条不动。 */
    suspend fun signOut()

    /** 交给 WorkManager 排队，等有网再同步。 */
    fun requestBackgroundSync()
}

/**
 * 把 [CloudSyncCenter] 串起来：[SyncEngine] 做实事，[SyncJournal] 记账，[SyncScheduler] 排队，
 * [CloudAuth] 管登录态。任何时刻只跑一次同步（[mutex]）。
 */
class CloudSyncCenter(
    private val auth: CloudAuth,
    private val engine: SyncEngine,
    private val journal: SyncJournal,
    private val scheduler: SyncScheduler,
) : SyncController {

    private val mutex = Mutex()
    private val _state = MutableStateFlow(read())
    override val state: StateFlow<SyncUiState> = _state.asStateFlow()

    override fun refresh() {
        _state.value = read()
    }

    override suspend fun requestCode(email: String) {
        auth.requestCode(checked(email, null))
    }

    override suspend fun verifyCode(email: String, code: String) {
        auth.verifyCode(checked(email, null), code)
        _state.value = read()
        try {
            syncNow()
        } catch (_: CloudException) {
            // 登录已成功，syncNow 已在账号卡片记录同步失败。
        }
    }

    override suspend fun signIn(email: String, password: String) {
        val normalized = checked(email, Credentials.signInProblem(email, password))
        try {
            auth.signIn(normalized, password)
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudException) {
            record(e.failure)
            throw e
        }
        _state.value = read()
        // 登录成功就已经算成功；同步失败只影响「上次同步」的提示，不让用户以为没登录上。
        runCatching { syncNow() }
    }

    override suspend fun signUp(email: String, password: String): Boolean {
        val normalized = checked(email, Credentials.signUpProblem(email, password))
        val outcome = try {
            auth.signUp(normalized, password)
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudException) {
            record(e.failure)
            throw e
        }
        _state.value = read()
        val started = outcome == SignUpOutcome.SessionStarted
        if (started) runCatching { syncNow() }
        return started
    }

    override suspend fun sendResetEmail(email: String) {
        val normalized = EmailAddress.normalize(email)
            ?: throw CloudException(CloudFailure.InvalidEmail, "邮箱格式不对")
        try {
            auth.sendResetEmail(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudException) {
            record(e.failure)
            throw e
        }
    }

    /** 输入不合规时抛出去，界面据此显示原因；合规就返回规范化后的邮箱。 */
    private fun checked(email: String, problem: CloudFailure?): String {
        if (problem != null) throw CloudException(problem, "登录信息不完整")
        return EmailAddress.normalize(email)
            ?: throw CloudException(CloudFailure.InvalidEmail, "邮箱格式不对")
    }

    override suspend fun syncNow(confirmedNewAccount: Boolean): SyncSummary {
        val account = auth.account.value ?: throw CloudException(CloudFailure.Unauthorized, "没有登录")
        if (!mutex.tryLock()) return SyncSummary.Empty
        _state.value = _state.value.copy(running = true, failure = null, needsConfirmation = false)
        try {
            val summary = engine.sync(account, confirmedNewAccount)
            _state.value = read()
            return summary
        } catch (e: CancellationException) {
            _state.value = read()
            throw e
        } catch (e: CloudException) {
            record(e.failure)
            throw e
        } catch (e: Exception) {
            record(CloudFailure.Unknown)
            throw CloudException(CloudFailure.Unknown, e.message ?: "同步失败", e)
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun signOut() {
        // 只清登录态；本机记录、附件、同步账本都留着，重新登录同一账号可以接着同步。
        auth.signOut()
        scheduler.cancel()
        _state.value = read()
    }

    override fun requestBackgroundSync() {
        if (auth.account.value != null) scheduler.enqueue()
    }

    private fun record(failure: CloudFailure) {
        journal.saveMeta(journal.meta().copy(lastFailure = failure))
        _state.value = read()
    }

    private fun read(): SyncUiState {
        val meta = journal.meta()
        return SyncUiState(
            availability = auth.availability,
            account = auth.account.value,
            lastSyncAt = meta.lastSyncAt,
            pushed = meta.pushed,
            pulled = meta.pulled,
            deleted = meta.deleted,
            attachments = meta.attachments,
            conflicts = meta.conflicts,
            keptLocal = meta.keptLocal,
            tookCloud = meta.tookCloud,
            deletedLocal = meta.deletedLocal,
            keptOverDeletion = meta.keptOverDeletion,
            failure = meta.lastFailure,
            needsConfirmation = meta.lastFailure == CloudFailure.NeedsConfirmation,
        )
    }
}
