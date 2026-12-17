package com.shiguang.app.domain.record

import com.shiguang.app.reminder.PlanAlert
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlanTimelineTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val start = LocalDate.of(2026,12,25)
    private val now = start.atStartOfDay(zone).toInstant()
    private fun goal(name: String, days: Long, type: PlanType = PlanType.Weekly) =
        PlanRecord(RecordMeta(name,now,now,start), name, type = type, endDate = start.plusDays(days))
    @Test fun datesDoNotCompleteAnything() {
        val g = goal("test", 29)
        assertEquals(0,g.elapsedPercent(start))
        assertEquals(50,g.elapsedPercent(start.plusDays(15)))
        assertEquals(96,g.elapsedPercent(g.endDate))
        assertEquals(100,g.elapsedPercent(g.endDate.plusDays(1)))
        assertFalse(g.done)
    }
    @Test fun lateAcrossYear() {
        val p = goal("book",6).copy(doneAt = Instant.parse("2026-12-31T16:01:00Z"))
        val next = start.plusDays(7)
        val dec = PlanReview(listOf(p),start,p.endDate,next,zone)
        val jan = PlanReview(listOf(p),next,next.plusDays(30),next,zone)
        assertEquals(listOf(p),dec.missed)
        assertTrue(dec.completed.isEmpty())
        assertEquals(listOf(p),jan.completed)
        assertTrue(jan.missed.isEmpty())
    }
    @Test fun carryThenComplete() {
        val p = goal("book",9).copy(doneAt = now.plusSeconds(86400*5))
        val first = PlanReview(listOf(p),start,start.plusDays(2),p.endDate,zone)
        assertEquals(listOf(p),first.crossing(p.type))
        assertTrue(first.completed.isEmpty())
        assertTrue(first.daily.isEmpty())
        assertEquals(0,first.perfect)
        assertEquals(listOf(p),PlanReview(listOf(p),start.plusDays(3),p.endDate,p.endDate,zone).completed)
    }
    @Test fun rotationAndUrgency() {
        val pool = listOf(goal("alpha",89,PlanType.Custom),goal("beta",59,PlanType.Custom),goal("week",5))
        val pick = agenda(pool,start).featured
        assertEquals(PlanType.Custom,pick!!.type)
        assertNotEquals(pick,agenda(pool,start.plusDays(1)).featured)
        val items = pool + goal("urgent",1) + goal("now",0) + goal("other",0)
        val a = agenda(items,start)
        assertEquals(3,a.urgent.size)
        assertEquals(start,a.featured!!.endDate)
        assertEquals(2,agenda(items,start.plusDays(1)).overdue.size)
        assertEquals("今天截止 2 项，未来两天截止 1 项",PlanAlert().message(items,start,false))
        assertNull(PlanAlert(longTerm = false).message(pool,start,false))
    }
}
