package com.shiguang.app

import com.shiguang.app.ui.components.UiLanguage
import android.view.WindowManager
import com.shiguang.app.data.settings.ThemeMode
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.SystemBarStyle
import android.graphics.Color
import com.shiguang.app.reminder.DailyReminder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.shiguang.app.ui.ShiguangApp
import com.shiguang.app.ui.theme.ShiguangTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 语言跟随系统（Android 13 起也可以在系统设置里单独给拾光选语言，改了系统会重建这个 Activity）
        UiLanguage.code = getString(R.string.lang_code)
        enableEdgeToEdge()
        val container = (application as ShiguangApplication).container
        setContent {
            val textSize by container.settings.textSize.collectAsState()
            val themeMode by container.settings.themeMode.collectAsState()
            val dark = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            // 状态栏与导航条的图标颜色跟着深浅色走（不跟系统时也要对）
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val hideInRecents by container.settings.hideInRecents.collectAsState()
            LaunchedEffect(hideInRecents) {
                if (hideInRecents) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            ShiguangTheme(dark = dark, textScale = textSize.scale) {
                ShiguangApp(
                    records = container.records,
                    clock = container.clock,
                    attachments = container.attachments,
                    settings = container.settings,
                    sync = container.sync,
                    onReminderChange = { DailyReminder.apply(this, it) },
                )
            }
        }
        if (savedInstanceState == null) {
            lifecycleScope.launch(Dispatchers.IO) { runCatching { container.housekeeping() } }
            // 每次打开都按设置重排一次提醒，万一系统丢了闹钟也能补上
            DailyReminder.schedulePlan(this)
            DailyReminder.apply(this, container.settings.reminder.value)
        }
    }
}
