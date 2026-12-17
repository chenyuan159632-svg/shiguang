package com.shiguang.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * 网络恢复后自动同步用的调度。交给系统的 WorkManager：应用被划掉、手机重启之后
 * 任务仍然在，条件（有网）满足时才跑，一次只跑一个，失败按指数退避重试。
 *
 * 抽成接口是为了在没有 WorkManager 的地方（单元测试）换成直接执行。
 */
interface SyncScheduler {
    /** 排队一次同步；只留一个，重复调用不会堆起来。 */
    fun enqueue()

    /** 退出登录时取消排队的任务。 */
    fun cancel()
}

/** 什么都不做，单元测试与「同步未配置」时用。 */
object NoSyncScheduler : SyncScheduler {
    override fun enqueue() = Unit

    override fun cancel() = Unit
}

class WorkManagerSyncScheduler(private val context: Context) : SyncScheduler {

    override fun enqueue() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel() {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    /**
     * 打开应用时登记一次周期任务（12 小时），作为「有网就会自己同步」的兜底：
     * 用户不需要记得点「立即同步」。
     */
    fun ensurePeriodic() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private companion object {
        const val WORK_NAME = "shiguang-sync"
        const val PERIODIC_NAME = "shiguang-sync-periodic"
    }
}
