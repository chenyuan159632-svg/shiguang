package com.shiguang.app.reminder

import android.content.Context
import com.shiguang.app.ShiguangApplication
import com.shiguang.app.domain.record.*
import java.time.LocalDate
import com.shiguang.app.AppLanguage
import com.shiguang.app.R
import kotlinx.coroutines.flow.first

internal data class PlanAlert(
    val enabled: Boolean = false, val minute: Int = 480,
    val daily: Boolean = true, val due: Boolean = true, val longTerm: Boolean = true,
    val names: Boolean = false
) {
    fun save(context: Context) {
        context.getSharedPreferences("plan_alert",0).edit()
            .putBoolean("enabled",enabled).putInt("minute",minute)
            .putBoolean("daily",daily).putBoolean("due",due).putBoolean("long",longTerm)
            .putBoolean("names",names).apply()
        DailyReminder.schedulePlan(context)
    }

    fun message(plans: List<PlanRecord>, day: LocalDate, english: Boolean, traditional: Boolean = false): String? {
        val agenda = agenda(plans,day)
        val parts = mutableListOf<String>()
        fun label(zh: String, tw: String) = if (traditional) tw else zh
        fun add(list: List<PlanRecord>, zh: String, en: String, index: Int = 0) {
            if (list.isEmpty()) return
            val title = if (names) " · " + list[index].text.replace('\n',' ').take(24) else ""
            parts.add((if (english) "$en ${list.size}" else "$zh ${list.size} " + label("项","項")) + title)
        }
        if (daily) add(plans.filter { it.type == PlanType.Daily && it.meta.day == day && !it.done &&
            it.status != PlanStatus.Abandoned }, label("今日待办","今日待辦"),"Tasks today")
        if (due) {
            val (now, soon) = agenda.urgent.partition { it.endDate == day }
            add(now,"今天截止","Due today")
            add(soon,label("未来两天截止","未來兩天截止"),"Due in the next two days")
        }
        if (longTerm && (!due || agenda.urgent.isEmpty())) {
            val pool = (agenda.urgent + agenda.ongoing).filter { it.type == PlanType.Custom }
            if (pool.isNotEmpty()) add(pool,label("长期目标","長期目標"),"Long-term goals",
                Math.floorMod(day.toEpochDay(), pool.size.toLong()).toInt())
        }
        return parts.joinToString(if (english) " • " else "，").ifBlank { null }
    }

    companion object {
        fun read(context: Context) = context.getSharedPreferences("plan_alert",0).run {
            PlanAlert(getBoolean("enabled",false),getInt("minute",480),getBoolean("daily",true),
                getBoolean("due",true),getBoolean("long",true),getBoolean("names",false))
        }
        suspend fun deliver(context: Context) {
            val repo = (context.applicationContext as ShiguangApplication).container.records
            val plans = repo.observeKind(RecordKind.Plan).first().filterIsInstance<PlanRecord>()
            val options = read(context)
            if (!options.enabled) return
            val lang = AppLanguage.localized(context).getString(R.string.lang_code)
            options.message(plans, LocalDate.now(), lang == "en", lang == "zh-Hant")?.let { DailyReminder.show(context,it) }
        }
    }
}
