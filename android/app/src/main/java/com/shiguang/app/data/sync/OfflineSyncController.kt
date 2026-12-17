package com.shiguang.app.data.sync

import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.SyncSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 没有接入任何云服务时的实现：设置页会说明「还没有接入」，登录按钮不会出现，
 * 应用完全按本机记录工作，导出 / 导入照常可用。
 *
 * [ShiguangApp] 的默认值就是它，这样预览、界面测试不需要联网也不需要配置；
 * 正式运行时由 [com.shiguang.app.AppContainer] 传入真正的实现。
 */
object OfflineSyncController : SyncController {
    private val _state = MutableStateFlow(SyncUiState(availability = CloudAvailability.NotConfigured))
    override val state: StateFlow<SyncUiState> = _state

    override fun refresh() = Unit

    override suspend fun signIn(email: String, password: String) {
        throw CloudException(CloudFailure.NotConfigured, "还没有接入云服务")
    }

    override suspend fun signUp(email: String, password: String): Boolean {
        throw CloudException(CloudFailure.NotConfigured, "还没有接入云服务")
    }

    override suspend fun sendResetEmail(email: String) {
        throw CloudException(CloudFailure.NotConfigured, "还没有接入云服务")
    }

    override suspend fun syncNow(confirmedNewAccount: Boolean): SyncSummary {
        throw CloudException(CloudFailure.NotConfigured, "还没有接入云服务")
    }

    override suspend fun signOut() = Unit

    override fun requestBackgroundSync() = Unit
}
