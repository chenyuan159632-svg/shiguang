package com.shiguang.app.data.settings

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry

/** 测试用的偏好设置：单独的文件名，每次先清空，绝不碰应用正式的设置。 */
object TestSettings {
    private fun prefs() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("test-settings", Context.MODE_PRIVATE)

    fun create(): AppSettings {
        prefs().edit().clear().commit()
        return AppSettings(prefs())
    }

    /** 不清空，按已经存下的值重新读一遍。 */
    fun reopen(): AppSettings = AppSettings(prefs())
}
