package com.shiguang.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shiguang.app.MainActivity
import com.shiguang.app.R
import com.shiguang.app.ShiguangApplication
import com.shiguang.app.data.settings.Reminder
import kotlinx.coroutines.*
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 每日提醒：在设置的时间发一条本地通知「记一笔」，点开进入拾光。全程在手机上，不联网。
 * 用不精确的系统闹钟（不需要「精确闹钟」权限），手机省电时可能晚几分钟。
 * 每次响过就排下一次；开机、改时间或换时区后重新排。通知里没有任何记录内容。
 */
object DailyReminder {
    const val PLAN = "com.shiguang.app.action.PLAN_ALERT"
    fun schedulePlan(context: Context) {
        val alert = PlanAlert.read(context)
        schedule(context, Reminder(alert.enabled,alert.minute), PLAN)
    }
    private const val CHANNEL_ID = "daily_reminder"
    private const val NOTIFICATION_ID = 1
    internal const val ACTION_FIRE = "com.shiguang.app.action.DAILY_REMINDER"

    /** [now] 之后最近的一次提醒时间：今天这个时刻还没到就是今天，否则是明天。 */
    fun nextTrigger(now: ZonedDateTime, minuteOfDay: Int): Instant {
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        val today = ZonedDateTime.of(now.toLocalDate(), time, now.zone)
        return (if (today.isAfter(now)) today else ZonedDateTime.of(now.toLocalDate().plusDays(1), time, now.zone)).toInstant()
    }

    /** 按当前设置排好下一次提醒，或在关闭时取消。 */
    fun apply(context: Context, reminder: Reminder) = schedule(context, reminder, ACTION_FIRE)

    private fun schedule(context: Context, reminder: Reminder, action: String) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = firePendingIntent(context, action)
        if (!reminder.enabled) {
            alarms.cancel(pending)
            return
        }
        val at = nextTrigger(ZonedDateTime.now(ZoneId.systemDefault()), reminder.minuteOfDay)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pending)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun show(base: Context, summary: String? = null) {
        val context = com.shiguang.app.AppLanguage.localized(base)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = if (summary == null) context.getString(R.string.reminder_title)
            else context.getString(R.string.plan_alert_title)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(summary ?: context.getString(R.string.reminder_text))
            .apply { if (summary != null) setStyle(NotificationCompat.BigTextStyle().bigText(summary)) }
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(if (summary == null) NOTIFICATION_ID else 2, notification)
    }

    private fun firePendingIntent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    internal fun settingsOf(context: Context) =
        (context.applicationContext as ShiguangApplication).container.settings
}

/** 闹钟响了：发通知，再排明天的。只接收拾光自己的闹钟，不对外公开。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DailyReminder.PLAN) {
            if (!PlanAlert.read(context).enabled) return
            DailyReminder.schedulePlan(context)
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try { withTimeout(8000) { PlanAlert.deliver(context) } }
                catch (_: Exception) { android.util.Log.w("PlanAlert","Reminder unavailable") }
                finally { pending.finish() }
            }
            return
        }
        if (intent.action != DailyReminder.ACTION_FIRE) return
        val reminder = DailyReminder.settingsOf(context).reminder.value
        if (!reminder.enabled) return
        DailyReminder.show(context)
        DailyReminder.apply(context, reminder)
    }
}

/** 开机、改了系统时间或时区：按设置重新排下一次提醒（系统广播，所以要对外接收）。 */
class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                DailyReminder.schedulePlan(context)
                DailyReminder.apply(context, DailyReminder.settingsOf(context).reminder.value)
            }
        }
    }
}
