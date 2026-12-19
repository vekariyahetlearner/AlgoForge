package com.algoforge.dsa

import org.junit.Assert.assertEquals
import org.junit.Test

class MasteryTest {
    private val p = PlacementEntity("p", "phase1", "s01", "p", 1, "Problem", "PENDING", "", "", "", "")

    @Test fun noEvidenceIsNotAssessed() {
        assertEquals("Not yet assessed", assessMastery("s01", setOf("s01"), listOf(p), emptyList(), emptyList(), emptyList()).level)
    }

    @Test fun solvedStatusWithoutIndependentEvidenceDoesNotBecomeProficient() {
        val attempt = AttemptEntity("a", "p", 10L, "SOLVED", "PRACTICE", null, false, true, false, null, "")
        assertEquals("Learning", assessMastery("s01", setOf("s01"), listOf(p), listOf(attempt), emptyList(), emptyList()).level)
    }

    @Test fun independentSolveNeedsBroaderEvidenceForHigherLevels() {
        val attempt = AttemptEntity("a", "p", 10L, "SOLVED", "PRACTICE", null, false, false, true, null, "")
        assertEquals("Practising", assessMastery("s01", setOf("s01"), listOf(p), listOf(attempt), emptyList(), emptyList()).level)
    }

    @Test fun viewedSolutionDoesNotCountAsIndependentEvidence() {
        val attempt = AttemptEntity("a", "p", 10L, "SOLVED", "PRACTICE", null, false, true, true, null, "")
        assertEquals("Learning", assessMastery("s01", setOf("s01"), listOf(p), listOf(attempt), emptyList(), emptyList()).level)
    }
}
