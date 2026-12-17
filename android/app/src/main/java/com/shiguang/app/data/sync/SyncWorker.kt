package com.shiguang.app.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shiguang.app.ShiguangApplication
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure

/**
 * 后台同步：网络恢复、周期任务到点时由系统叫起来。没登录就什么也不做，
 * 不会因为后台任务而多耗流量或电。
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? ShiguangApplication)?.container ?: return Result.success()
        val sync = container.sync
        sync.refresh()
        if (sync.state.value.account == null) return Result.success()
        val state = sync.state.value
        if (state.availability != CloudAvailability.Ready) return Result.success()
        return try {
            sync.syncNow()
            Result.success()
        } catch (e: CloudException) {
            when (e.failure) {
                // 断网、服务端暂时不可用：等下一次（系统按退避重试）。
                CloudFailure.Offline, CloudFailure.Unavailable, CloudFailure.RateLimited -> Result.retry()
                // 没配置、登录失效、需要用户确认：重试也没用，别在后台空转。
                else -> Result.success()
            }
        }
    }

    companion object {
        /** 唯一任务名，见 [WorkManagerSyncScheduler]。 */
        const val NAME = "shiguang-sync"
    }
}
