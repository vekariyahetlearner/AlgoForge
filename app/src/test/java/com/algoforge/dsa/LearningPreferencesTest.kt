package com.algoforge.dsa

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class LearningPreferencesTest {
    @Test fun partiallyCompletedSessionAndReviewSettingSurviveRestart() {
        val app=RuntimeEnvironment.getApplication()
        val step=LearningStep("lesson","r4","Introduction","A first chapter",5)
        val next=LearningStep("problem","p1","First problem","Practise",10)
        val session=LearningSession("id","2026-12-22",false,listOf(step,next),setOf(step.key),setOf(step.key,next.key))
        LearningPreferences(app).apply { save(session); automatic(false) }
        val restored=LearningPreferences(app)
        assertEquals(session,restored.session)
        assertFalse(restored.automaticReviews)
        assertNull(LearningPreferences.decode("broken"))
    }

    @Test fun reviewLoggingConsumesManualDateAndProducesPersistentHistory(): Unit = runBlocking {
        val app=RuntimeEnvironment.getApplication() as AlgoForgeApplication
        app.repository.importBundledCatalog()
        val dao=app.repository.dao
        val id=dao.problemIds().first()
        app.repository.planRevision(id,true,1000)
        app.repository.setStatus(id,"SOLVED",source="REVISION",independent=true)
        assertTrue(dao.revisions().first().none { it.problemId==id })
        val history=dao.attempts().first().filter { it.problemId==id }
        assertEquals("Independent",recallEvidence(history).label)
        assertTrue(automaticReview(history)!!.plannedAt!! > System.currentTimeMillis())
        app.repository.setStatus(id,"NOT_STARTED")
        assertFalse(learningReviews(dao.attempts().first(),dao.revisions().first(),true).first { it.problemId==id }.active)
        app.database.close()
    }
}
