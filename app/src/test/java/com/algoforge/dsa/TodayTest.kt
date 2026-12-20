package com.algoforge.dsa

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TodayTest {
    private val monday = LocalDate.of(2026, 12, 21)

    @Test fun streakAllowsTodayAndWeekRestartsOnMonday() {
        val prior = setOf(monday.minusDays(1),monday.minusDays(2),monday.minusDays(4))
        assertEquals(2, streak(monday, prior))
        assertEquals(3, streak(monday, prior + monday))
        assertEquals(0, streak(monday.plusDays(1), prior))
        assertEquals(0, weeklyDays(monday, prior))
        assertEquals(1, weeklyDays(monday, prior + monday + monday.plusDays(1)))
    }

    @Test fun stableDailyChallengeCyclesThroughEntireCourse() {
        val cycle = (0L..599L).map { dailyIndex(monday.plusDays(it),600) }
        assertEquals((0..599).toSet(),cycle.toSet())
        assertEquals(cycle.first(),dailyIndex(monday.plusDays(600),600))
    }

    @Test fun revisionsExcludeFutureAndInactivePlansAndDeduplicateRevisits() {
        val plans = listOf(RevisionPlanEntity("a",10,true), RevisionPlanEntity("b",11,true),
            RevisionPlanEntity("c",null,true), RevisionPlanEntity("d",null,false))
        assertEquals(setOf("a","c","e"),pendingIds(plans,listOf("a","e"),10))
    }

    @Test fun picksRespectInProgressThenTopicAndExcludeSolvedOrReserved() {
        val all = (1..7).map { Exercise(it,"p$it","$it",if(it==6) "Trees" else "Lists","","","Easy","1","","") }
        val picks = suggestions(all,"Trees",setOf("1","2")) {
            when(it) { "3" -> "SOLVED"; "5" -> "REVISIT"; "7" -> "ATTEMPTING"; else -> "NOT_STARTED" }
        }
        assertEquals(listOf("7","6","4"),picks.map { it.problemId })
    }
}
