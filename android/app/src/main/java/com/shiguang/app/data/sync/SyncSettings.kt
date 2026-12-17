package com.shiguang.app.data.sync

import com.shiguang.app.data.settings.AppSettings
import com.shiguang.app.data.settings.Reminder
import com.shiguang.app.data.settings.TextSize
import com.shiguang.app.data.settings.ThemeMode
import com.shiguang.app.domain.time.AppClock
import org.json.JSONObject
import java.time.Instant

/**
 * 跟着账号走的一小份设置：外观与每日提醒。
 *
 * 刻意不含这些：
 * - 「在最近任务里隐藏内容」——这是本机隐私开关，换台手机应该有自己的一份；
 * - 「上次导出时间」——那是这台手机上的备份历史，跟账号无关。
 *
 * 冲突规则与记录一致：比 [updatedAt]，晚改的一方留下。
 */
data class SyncSettings(
    val textSize: TextSize,
    val themeMode: ThemeMode,
    val reminder: Reminder,
    val updatedAt: Instant,
)

/** 设置在云端的读写。与记录分开，因为它是「一个账号一份」，不是「一条记录一份」。 */
interface CloudSettings {
    suspend fun put(uid: String, settings: SyncSettings)

    suspend fun get(uid: String): SyncSettings?
}

/** 设置的云端文档格式，前后端共用一个形状，单测直接覆盖。 */
object SyncSettingsCodec {

    fun document(settings: SyncSettings): JSONObject = JSONObject().apply {
        put("textSize", settings.textSize.name)
        put("themeMode", settings.themeMode.name)
        put("reminderOn", settings.reminder.enabled)
        put("reminderMinute", settings.reminder.minuteOfDay)
        put("updatedAt", settings.updatedAt.toEpochMilli())
    }

    fun parse(json: JSONObject): SyncSettings? = runCatching {
        SyncSettings(
            textSize = TextSize.entries.first { it.name == json.getString("textSize") },
            themeMode = ThemeMode.entries.first { it.name == json.getString("themeMode") },
            reminder = Reminder(
                enabled = json.getBoolean("reminderOn"),
                minuteOfDay = json.getInt("reminderMinute").takeIf { it in 0 until 24 * 60 }
                    ?: Reminder.DEFAULT_MINUTE,
            ),
            updatedAt = Instant.ofEpochMilli(json.getLong("updatedAt")),
        )
    }.getOrNull()
}

/**
 * 同步设置。逻辑只有两条：
 * 1. 云端的更晚 → 采用云端（并记住它的时间，避免又被当成新的本机改动）；
 * 2. 否则本机改过（时间戳与上次同步时不同）→ 上传。
 */
class SettingsSync(
    private val settings: AppSettings,
    private val cloud: CloudSettings,
    private val journal: SyncJournal,
    private val clock: AppClock,
) {

    /** 返回是否发生了改动（界面不需要因此变状态，测试用它判断）。 */
    suspend fun sync(uid: String): Boolean {
        val localUpdatedAt = settings.settingsUpdatedAt.value
        val remote = cloud.get(uid)
        if (remote != null && (localUpdatedAt == null || remote.updatedAt.isAfter(localUpdatedAt))) {
            settings.applySynced(remote.textSize, remote.themeMode, remote.reminder, remote.updatedAt)
            journal.saveMeta(journal.meta().copy(settingsAt = remote.updatedAt))
            return true
        }
        if (localUpdatedAt != null && localUpdatedAt != journal.meta().settingsAt) {
            cloud.put(
                uid,
                SyncSettings(
                    textSize = settings.textSize.value,
                    themeMode = settings.themeMode.value,
                    reminder = settings.reminder.value,
                    updatedAt = localUpdatedAt,
                ),
            )
            journal.saveMeta(journal.meta().copy(settingsAt = localUpdatedAt))
            return true
        }
        return false
    }

    /** 首次登录、本机还没有任何设置记录时：把当前设置当成本机这一份传上去。 */
    suspend fun pushInitial(uid: String) {
        if (journal.meta().settingsAt != null) return
        val at = clock.now()
        cloud.put(
            uid,
            SyncSettings(settings.textSize.value, settings.themeMode.value, settings.reminder.value, at),
        )
        journal.saveMeta(journal.meta().copy(settingsAt = at))
    }
}
