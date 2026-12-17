package com.shiguang.app.domain.record

import java.time.LocalDate
import java.time.ZoneId

internal val PlanRecord.openGoal get() = !done && status != PlanStatus.Abandoned && type != PlanType.Daily

internal fun PlanRecord.elapsedPercent(day: LocalDate): Int {
    val length = (endDate.toEpochDay() - startDate.toEpochDay() + 1).coerceAtLeast(1)
    return ((day.toEpochDay() - startDate.toEpochDay()) * 100 / length).coerceIn(0,100).toInt()
}

internal data class Agenda(val urgent: List<PlanRecord>, val ongoing: List<PlanRecord>,
                           val overdue: List<PlanRecord>, val featured: PlanRecord?)

internal fun agenda(plans: List<PlanRecord>, day: LocalDate): Agenda {
    val active = plans.filter { it.openGoal && it.startDate <= day }
        .sortedWith(compareBy({ it.endDate }, { it.meta.id }))
    val (late, current) = active.partition { it.endDate < day }
    val (urgent, rest) = current.partition { it.endDate <= day.plusDays(2) }
    val pool = rest.filter { it.type == PlanType.Custom }.ifEmpty { rest }
    val featured = urgent.firstOrNull() ?: pool.takeIf { it.isNotEmpty() }?.let {
        it[Math.floorMod(day.toEpochDay(), it.size.toLong()).toInt()]
    }
    return Agenda(urgent, rest, late, featured)
}

internal class PlanReview(private val plans: List<PlanRecord>, val start: LocalDate, val end: LocalDate,
                          private val today: LocalDate, private val zone: ZoneId) {
    val daily = plans.filter { it.type == PlanType.Daily && it.meta.day in start..minOf(today,end) }
        .groupBy { it.meta.day }
    val perfect = daily.values.count { list -> list.all { it.done } }
    val completed = plans.filter { it.doneAt?.atZone(zone)?.toLocalDate()?.let { d -> d in start..minOf(today,end) } == true }
        .sortedByDescending { it.doneAt }
    val missed = plans.filter { p ->
        p.type != PlanType.Daily && p.status != PlanStatus.Abandoned && p.endDate in start..end &&
            p.endDate < today && (p.doneAt?.atZone(zone)?.toLocalDate()?.isAfter(p.endDate) ?: true)
    }.sortedBy { it.endDate }
    fun crossing(type: PlanType) = plans.filter {
        it.type == type && it.startDate <= end && it.startDate <= today && it.endDate > end &&
            it.status != PlanStatus.Abandoned && (it.doneAt?.atZone(zone)?.toLocalDate()?.isAfter(end) ?: true)
    }
}
