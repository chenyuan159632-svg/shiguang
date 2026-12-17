package com.shiguang.app

import android.app.Application
import android.content.Context
import com.shiguang.app.data.RoomRecordRepository
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.data.backup.BackupService
import com.shiguang.app.data.db.ShiguangDatabase
import com.shiguang.app.data.settings.AppSettings
import com.shiguang.app.data.sync.CloudAuth
import com.shiguang.app.data.sync.CloudFiles
import com.shiguang.app.data.sync.CloudStore
import com.shiguang.app.data.sync.CloudSyncCenter
import com.shiguang.app.data.sync.PrivateSnapshot
import com.shiguang.app.data.sync.RoomSyncJournal
import com.shiguang.app.data.sync.SettingsSync
import com.shiguang.app.data.sync.SyncController
import com.shiguang.app.data.sync.SyncEngine
import com.shiguang.app.data.sync.UnconfiguredCloud
import com.shiguang.app.data.sync.WorkManagerSyncScheduler
import com.shiguang.app.data.sync.supabase.SupabaseCloud
import com.shiguang.app.data.sync.supabase.SupabaseConfig
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.SystemClock
import java.io.File

/** 手写的依赖容器：对象少，不引入依赖注入框架。数据库在首次使用时才打开。 */
class AppContainer(private val context: Context) {
    val clock: AppClock = SystemClock
    private val database by lazy { ShiguangDatabase.open(context) }
    val records: RecordRepository by lazy { RoomRecordRepository(database.recordDao(), clock) }
    val settings = AppSettings(context.getSharedPreferences(AppSettings.FILE_NAME, Context.MODE_PRIVATE), clock)
    val attachments = AttachmentStore(File(context.filesDir, "attachments"), File(context.cacheDir, "import-attachments"))

    /**
     * 云端后端：Supabase（Auth + Postgres + Storage）。只用到项目的 URL 与 anon key，
     * 两者来自 `local.properties`，由构建写进 BuildConfig（见 docs/SUPABASE.md）。
     *
     * 两个都为空时（例如还没配置）用 [UnconfiguredCloud]：登录入口会说明「尚未配置」，
     * 不会假装登录成功，也不会偷偷发请求。
     */
    private val supabase: SupabaseCloud? by lazy {
        val config = SupabaseConfig.fromBuild()
        if (config.configured) SupabaseCloud(context, config, clock) else null
    }

    private val fallback by lazy { UnconfiguredCloud() }

    private val auth: CloudAuth by lazy { supabase?.auth ?: fallback }

    private val store: CloudStore by lazy { supabase?.store ?: fallback }

    private val files: CloudFiles by lazy { supabase?.files ?: fallback }

    private val settingsSync: SettingsSync? by lazy {
        supabase?.let { SettingsSync(settings, it.settings, journal, clock) }
    }

    private val backup by lazy {
        BackupService(records, clock, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, attachments)
    }

    private val snapshot by lazy {
        PrivateSnapshot(backup, File(context.filesDir, "sync-snapshots"), clock)
    }

    private val journal by lazy {
        RoomSyncJournal(
            dao = database.syncDao(),
            prefs = context.getSharedPreferences(RoomSyncJournal.FILE_NAME, Context.MODE_PRIVATE),
            clock = clock,
        )
    }

    private val scheduler = WorkManagerSyncScheduler(context)

    /** 账户与云同步：界面只依赖这个接口，不认识云服务实现。 */
    val sync: SyncController by lazy {
        CloudSyncCenter(
            auth = auth,
            engine = SyncEngine(
                records = records,
                journal = journal,
                cloud = store,
                files = files,
                attachments = attachments,
                clock = clock,
                snapshot = snapshot,
                settings = settingsSync,
            ),
            journal = journal,
            scheduler = scheduler,
        )
    }

    /**
     * 每次打开时的整理：先彻底清除「最近删除」里超过 30 天的记录，
     * 再清理没有任何记录引用、且放了一天以上的附件文件（彻底删除的随笔、移除的照片、取消的拍照）。
     * 「最近删除」里的随笔仍算引用，照片和录音留着，恢复时原样回来。
     * 留一天是为了不碰到正在编辑、还没来得及保存的照片；读不出记录时什么也不删。
     */
    suspend fun housekeeping() {
        records.purgeTrash(clock.now().minusMillis(TRASH_KEEP_MILLIS))
        val referenced = (records.all() + records.trashed()).filterIsInstance<EssayRecord>().flatMap { it.attachments }.toSet()
        attachments.sweep(referenced, olderThanMillis = clock.now().toEpochMilli() - SWEEP_AFTER_MILLIS)
        // 同步前留下的自动备份只留最近几份
        PrivateSnapshot.prune(File(context.filesDir, "sync-snapshots"))
        // 登录过才排后台同步；没登录时 WorkManager 里没有任务
        sync.refresh()
        scheduler.ensurePeriodic()
    }

    private companion object {
        const val SWEEP_AFTER_MILLIS = 24L * 60 * 60 * 1000
        const val TRASH_KEEP_MILLIS = TRASH_KEEP_DAYS * 24L * 60 * 60 * 1000
    }
}

/** 「最近删除」里保留的天数。 */
const val TRASH_KEEP_DAYS = 30L

class ShiguangApplication : Application() {
    val container by lazy { AppContainer(this) }
}
