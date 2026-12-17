package com.shiguang.app.data.sync

import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.CloudPull
import com.shiguang.app.domain.sync.CloudPush
import com.shiguang.app.domain.sync.CloudRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * 还没有接入后端时用的实现：一切云操作都明确地抛 [CloudFailure.NotConfigured]，
 * 界面据此显示「云同步尚未配置」。刻意不伪造登录成功，也不在本地假装同步过。
 *
 * 接好后端的做法见 docs/CLOUD-SYNC.md：实现 [CloudAuth]、[CloudStore]、[CloudFiles] 三个接口，
 * 在 AppContainer 里换掉这三个对象即可，界面与同步逻辑都不用改。
 */
class UnconfiguredCloud : CloudAuth, CloudStore, CloudFiles {

    override val availability: CloudAvailability get() = CloudAvailability.NotConfigured

    private val signedOut = MutableStateFlow<Account?>(null)

    override val account: StateFlow<Account?> = signedOut.asStateFlow()

    override suspend fun signIn(email: String, password: String): Account = notConfigured()

    override suspend fun signUp(email: String, password: String): SignUpOutcome = notConfigured()

    override suspend fun sendResetEmail(email: String) = notConfigured()

    override suspend fun signOut() {
        signedOut.value = null
    }

    override suspend fun pull(uid: String, cursor: String?): CloudPull = notConfigured()

    override suspend fun push(uid: String, items: List<CloudRecord>): CloudPush = notConfigured()

    override suspend fun upload(uid: String, name: String, file: File) = notConfigured()

    override suspend fun download(uid: String, name: String, target: File) = notConfigured()

    private fun notConfigured(): Nothing = throw CloudException(
        CloudFailure.NotConfigured,
        "云同步尚未配置：缺少后端配置文件（见 docs/CLOUD-SYNC.md）",
    )
}
