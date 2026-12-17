package com.shiguang.app.data.sync

import com.shiguang.app.data.settings.Reminder
import com.shiguang.app.data.settings.TextSize
import com.shiguang.app.data.settings.ThemeMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * 「必要设置」的云端文档：外观与每日提醒跟账号走，隐私开关与备份历史不跟账号走。
 * 格式由前后端共用，这里直接钉住字段名与容错行为。
 */
class SyncSettingsCodecTest {

    private val at = Instant.parse("2026-11-15T10:00:00Z")

    private val settings = SyncSettings(
        textSize = TextSize.Large,
        themeMode = ThemeMode.Dark,
        reminder = Reminder(enabled = true, minuteOfDay = 7 * 60 + 30),
        updatedAt = at,
    )

    @Test
    fun roundTripKeepsEveryField() {
        val parsed = SyncSettingsCodec.parse(SyncSettingsCodec.document(settings))!!

        assertEquals(TextSize.Large, parsed.textSize)
        assertEquals(ThemeMode.Dark, parsed.themeMode)
        assertEquals(true, parsed.reminder.enabled)
        assertEquals(7 * 60 + 30, parsed.reminder.minuteOfDay)
        assertEquals(at, parsed.updatedAt)
    }

    @Test
    fun theDocumentNamesAreStable() {
        val json = SyncSettingsCodec.document(settings)

        assertEquals("Large", json.getString("textSize"))
        assertEquals("Dark", json.getString("themeMode"))
        assertEquals(true, json.getBoolean("reminderOn"))
        assertEquals(450, json.getInt("reminderMinute"))
        assertEquals(at.toEpochMilli(), json.getLong("updatedAt"))
    }

    @Test
    fun somethingWrittenByAnotherVersionIsRefusedInsteadOfGuessed() {
        val json = SyncSettingsCodec.document(settings).put("themeMode", "Sepia")

        assertNull(SyncSettingsCodec.parse(json))
    }

    @Test
    fun anImpossibleReminderMinuteFallsBackToTheDefault() {
        val json = SyncSettingsCodec.document(settings).put("reminderMinute", 99_999)

        assertEquals(Reminder.DEFAULT_MINUTE, SyncSettingsCodec.parse(json)!!.reminder.minuteOfDay)
    }

    @Test
    fun anEmptyDocumentIsRefused() {
        assertNull(SyncSettingsCodec.parse(JSONObject()))
    }
}
