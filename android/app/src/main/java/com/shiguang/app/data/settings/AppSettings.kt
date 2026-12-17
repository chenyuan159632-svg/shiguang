package com.shiguang.app.data.settings

import java.time.Instant
import android.content.SharedPreferences
import androidx.core.content.edit
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 文字大小：在系统字号的基础上再放大；名称会写入偏好设置，改名需兼容旧值。 */
enum class TextSize(val scale: Float) { Standard(1f), Large(1.15f), Larger(1.3f) }

/** 深浅色：跟随系统，或固定浅色 / 深色；名称会写入偏好设置。 */
enum class ThemeMode { System, Light, Dark }

/** 每日提醒：开关与时间（一天中的第几分钟，本地时间）。默认关闭、晚上 9 点。 */
data class Reminder(val enabled: Boolean = false, val minuteOfDay: Int = DEFAULT_MINUTE) {
    companion object {
        const val DEFAULT_MINUTE = 21 * 60
    }
}

/**
 * 应用自己的偏好设置（不是记录）：存在应用私有的 SharedPreferences 里，与数据库一样不进系统备份。
 * 读出来的值以 StateFlow 提供，改了立刻生效。
 */
class AppSettings(private val prefs: SharedPreferences, private val clock: AppClock = SystemClock) {
    private val _textSize = MutableStateFlow(readTextSize())
    val textSize: StateFlow<TextSize> = _textSize.asStateFlow()

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _hideInRecents = MutableStateFlow(prefs.getBoolean(KEY_HIDE_IN_RECENTS, false))

    /** 打开后，最近任务里的缩略图为空白，也不能截屏、录屏（FLAG_SECURE）。默认关闭。 */
    val hideInRecents: StateFlow<Boolean> = _hideInRecents.asStateFlow()

    private val _lastExportAt = MutableStateFlow(
        prefs.getLong(KEY_LAST_EXPORT, 0L).takeIf { it > 0L }?.let(Instant::ofEpochMilli),
    )

    /** 上次成功导出（写完并读回校验通过）的时间；从没导出过（或在这项功能之前导出的）为空。 */
    val lastExportAt: StateFlow<Instant?> = _lastExportAt.asStateFlow()

    private val _reminder = MutableStateFlow(readReminder())
    val reminder: StateFlow<Reminder> = _reminder.asStateFlow()

    private val _settingsUpdatedAt = MutableStateFlow(
        prefs.getLong(KEY_UPDATED_AT, 0L).takeIf { it > 0L }?.let(Instant::ofEpochMilli),
    )

    /**
     * 这几项设置最后一次被改动的时间。云同步靠它判断「本机改动新还是云端新」；
     * 只是改动时刻，不包含任何内容。
     */
    val settingsUpdatedAt: StateFlow<Instant?> = _settingsUpdatedAt.asStateFlow()

    fun setTextSize(size: TextSize) {
        if (_textSize.value == size) return
        prefs.edit { putString(KEY_TEXT_SIZE, size.name) }
        _textSize.value = size
        touch()
    }

    fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode) return
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
        touch()
    }

    fun setHideInRecents(hide: Boolean) {
        prefs.edit { putBoolean(KEY_HIDE_IN_RECENTS, hide) }
        _hideInRecents.value = hide
    }

    fun setLastExportAt(at: Instant) {
        prefs.edit { putLong(KEY_LAST_EXPORT, at.toEpochMilli()) }
        _lastExportAt.value = at
    }

    fun setReminder(reminder: Reminder) {
        if (_reminder.value == reminder) return
        prefs.edit {
            putBoolean(KEY_REMINDER_ON, reminder.enabled)
            putInt(KEY_REMINDER_MINUTE, reminder.minuteOfDay)
        }
        _reminder.value = reminder
        touch()
    }

    /**
     * 采用云端同步下来的设置。时间戳直接写成云端那一份的时间，
     * 否则「采用云端的值」会被当成一次新的本机改动再传回去，两台设备来回推。
     */
    fun applySynced(textSize: TextSize, themeMode: ThemeMode, reminder: Reminder, at: Instant) {
        prefs.edit {
            putString(KEY_TEXT_SIZE, textSize.name)
            putString(KEY_THEME_MODE, themeMode.name)
            putBoolean(KEY_REMINDER_ON, reminder.enabled)
            putInt(KEY_REMINDER_MINUTE, reminder.minuteOfDay)
            putLong(KEY_UPDATED_AT, at.toEpochMilli())
        }
        _textSize.value = textSize
        _themeMode.value = themeMode
        _reminder.value = reminder
        _settingsUpdatedAt.value = at
    }

    private fun touch() {
        val now = clock.now()
        prefs.edit { putLong(KEY_UPDATED_AT, now.toEpochMilli()) }
        _settingsUpdatedAt.value = now
    }

    private fun readTextSize(): TextSize =
        TextSize.entries.find { it.name == prefs.getString(KEY_TEXT_SIZE, null) } ?: TextSize.Standard

    private fun readThemeMode(): ThemeMode =
        ThemeMode.entries.find { it.name == prefs.getString(KEY_THEME_MODE, null) } ?: ThemeMode.System

    private fun readReminder() = Reminder(
        enabled = prefs.getBoolean(KEY_REMINDER_ON, false),
        minuteOfDay = prefs.getInt(KEY_REMINDER_MINUTE, Reminder.DEFAULT_MINUTE).takeIf { it in 0 until 24 * 60 }
            ?: Reminder.DEFAULT_MINUTE,
    )

    companion object {
        const val FILE_NAME = "settings"
        private const val KEY_TEXT_SIZE = "text_size"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_HIDE_IN_RECENTS = "hide_in_recents"
        private const val KEY_LAST_EXPORT = "last_export_at"
        private const val KEY_REMINDER_ON = "reminder_on"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_UPDATED_AT = "settings_updated_at"
    }
}
