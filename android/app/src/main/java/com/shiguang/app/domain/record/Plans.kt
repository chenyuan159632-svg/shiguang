package com.shiguang.app.domain.record

import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.domain.time.today
import java.time.LocalDate

/**
 * 今日计划的规则。
 *
 * 跨天：未完成的计划留在原来那天，不自动顺延；今日计划页提示最近
 * [CARRY_OVER_DAYS] 天内没完成的，由用户逐条决定是否「挪到今天」。
 * 更早的不再提示，但记录本身保留，可在回顾中看到。
 */
object Plans {
    const val CARRY_OVER_DAYS = 7L

    /** 新建一条计划，默认属于今天；[day] 可以是之前或之后的某一天。 */
    fun create(input: String, clock: AppClock, day: LocalDate? = null): PlanRecord? {
        val text = input.trim()
        if (text.isEmpty()) return null
        return PlanRecord(RecordMeta.new(clock, day), text)
    }

    fun complete(plan: PlanRecord, clock: AppClock): PlanRecord =
        plan.copy(doneAt = clock.now(), status = PlanStatus.Completed).touched(clock) as PlanRecord

    fun reopen(plan: PlanRecord, clock: AppClock): PlanRecord =
        plan.copy(doneAt = null, status = PlanStatus.InProgress).touched(clock) as PlanRecord

    /** 把一条之前的计划挪到今天：只改归属日期，创建时间保持不变。 */
    fun moveToToday(plan: PlanRecord, clock: AppClock): PlanRecord =
        plan.copy(meta = plan.meta.copy(day = clock.today()), startDate = clock.today(), endDate = clock.today()).touched(clock) as PlanRecord

    fun postpone(plan: PlanRecord, start: LocalDate, end: LocalDate, clock: AppClock): PlanRecord =
        plan.copy(
            meta = plan.meta.copy(day = start),
            startDate = start,
            endDate = end,
            status = PlanStatus.Postponed,
            originalStartDate = plan.originalStartDate ?: plan.startDate,
            originalEndDate = plan.originalEndDate ?: plan.endDate,
        ).touched(clock) as PlanRecord
}
