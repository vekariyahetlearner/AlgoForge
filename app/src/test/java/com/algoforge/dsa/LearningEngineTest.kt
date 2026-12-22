package com.algoforge.dsa

import org.junit.Assert.*
import org.junit.Test

class LearningEngineTest {
    private fun attempt(day: Int, solo: Boolean=true, source: String="PRACTICE", outcome: String="SOLVED", hint: Boolean=false) =
        AttemptEntity("a$day", "problem",day*LEARNING_DAY,outcome,source,null,hint,false,solo,null,"")

    @Test fun recallRequiresIndependentEvidenceAndActualSpacing() {
        assertEquals("Not assessed",recallEvidence(emptyList()).label)
        assertEquals("With help",recallEvidence(listOf(attempt(1,hint=true))).label)
        assertEquals("Independent",recallEvidence(listOf(attempt(1),attempt(1,source="REVISION"))).label)
        assertEquals("Retained",recallEvidence(listOf(attempt(1),attempt(4,source="REVISION"))).label)
        assertEquals("Practising",recallEvidence(listOf(attempt(1),attempt(4,outcome="REVISIT"))).label)
        assertEquals("Independent",recallEvidence(listOf(attempt(1),attempt(3,solo=false),attempt(6,source="REVISION"))).label)
    }

    @Test fun automaticReviewAdvancesOnlyAfterSpacedIndependentReviewsAndResetsOnHelp() {
        val a=attempt(1)
        assertEquals(4*LEARNING_DAY,automaticReview(listOf(a))!!.plannedAt)
        assertEquals(2*LEARNING_DAY,automaticReview(listOf(a.copy(hintUsed=true)))!!.plannedAt)
        assertEquals(4*LEARNING_DAY,automaticReview(listOf(a,a.copy(id="same",source="REVISION")))!!.plannedAt)
        val b=attempt(4,source="REVISION")
        assertEquals(11*LEARNING_DAY,automaticReview(listOf(a,b))!!.plannedAt)
        val c=attempt(11,source="REVISION")
        assertEquals(32*LEARNING_DAY,automaticReview(listOf(a,b,c))!!.plannedAt)
        assertEquals(13*LEARNING_DAY,automaticReview(listOf(a,b,c,attempt(12,solo=false)))!!.plannedAt)
        assertEquals(17*LEARNING_DAY,automaticReview(listOf(a,b,c,attempt(12,solo=false),attempt(14)))!!.plannedAt)
    }

    @Test fun manualDatesAndPausesOverrideAutomaticReviews() {
        val a=attempt(1)
        val manual=RevisionPlanEntity("problem",99*LEARNING_DAY,true)
        assertEquals(listOf(manual),learningReviews(listOf(a),listOf(manual),true))
        assertEquals(listOf(manual.copy(active=false)),learningReviews(listOf(a),listOf(manual.copy(active=false)),true))
        assertTrue(learningReviews(listOf(a),emptyList(),false).isEmpty())
        assertEquals(emptySet<String>(),pendingIds(listOf(manual.copy(active=false)),listOf("problem"),100*LEARNING_DAY))
        assertEquals(emptySet<String>(),pendingIds(listOf(manual),listOf("problem"),LEARNING_DAY))
    }

    @Test fun sessionOnlyCompletesItsCurrentMatchingCheckpoint() {
        val read=LearningStep("lesson","r1","Arrays","Learn",5,20)
        val code=LearningStep("problem","p1","First problem","Practise",10)
        val session=LearningSession("s","2026-12-22",false,listOf(read,code))
        assertEquals(session,session.complete("lesson","r1",0))
        assertEquals(session,session.complete("problem","p1"))
        val next=session.complete("lesson","r1",20)
        assertEquals(code,next.next)
        assertEquals(10,next.minutes)
        assertEquals(next,next.complete("lesson","r1",20))
        assertTrue(next.complete("problem","p1").finished)
    }

    @Test fun legacyProblemTabsHaveSafeDestinations() {
        assertEquals("Walkthrough",problemTab("Steps"))
        assertEquals("Walkthrough",problemTab("Explain"))
        assertEquals("Code",problemTab("C++"))
        assertEquals("Problem",problemTab("Notes"))
    }

    @Test fun picksPreferStudiedTopicsAndNeverRecommendImportedSolves() {
        val all=listOf(
            Exercise(1,"p1","one","Arrays","","First","Easy","phase1","",""),
            Exercise(2,"p2","two","Trees","","Second","Easy","phase3","",""),
            Exercise(3,"p3","three","Graphs","","Third","Hard","phase4","",""))
        val c=Course(all,listOf(Reading("r1","Trees lesson","Trees",emptyList(),emptyList())))
        assertEquals("p2",learningPicks(c,emptyList(),setOf("r1/0"),"",emptySet()) { "NOT_STARTED" }.first().problem.id)
        assertTrue(learningPicks(c,emptyList(),emptySet(),"",emptySet()) { "SOLVED" }.isEmpty())
        assertEquals("p1",learningPicks(c,emptyList(),emptySet(),"",emptySet()) { "NOT_STARTED" }.first().problem.id)
        assertEquals("p1",learningPicks(c,emptyList(),emptySet(),"problem/p3",emptySet()) { "NOT_STARTED" }.first().problem.id)
    }
}
