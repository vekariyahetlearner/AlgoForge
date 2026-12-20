package com.algoforge.dsa

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TopicReviewTest {
    @Test fun everyCourseTopicHasACompleteReview() {
        val app = RuntimeEnvironment.getApplication()
        val reviews = app.readTopicReviews()
        assertEquals(app.readCourse().topics.map { it.name }.toSet(), reviews.keys)
        reviews.forEach { (name, review) ->
            assertTrue(name, review.summary.isNotBlank())
            assertTrue(name, review.questions.size >= 2)
            assertEquals(name, review.questions.size, review.questions.distinctBy { it.prompt }.size)
            review.questions.forEach { q ->
                assertTrue(name, q.prompt.isNotBlank() && q.explanation.isNotBlank())
                assertTrue(name, q.choices.size >= 3 && q.choices.none { it.isBlank() })
                assertEquals(name, q.choices.size, q.choices.distinct().size)
                assertTrue(name, q.answer in q.choices.indices)
            }
        }
    }

    @Test fun restoresAnswersLocksChoicesAndKeepsBestAcrossRetries() {
        val app = RuntimeEnvironment.getApplication()
        val (name, review) = app.readTopicReviews().entries.first()
        val first = ReviewProgress().choose(review, 0, review.questions.first().answer)
        ReviewStore(app, name).save(first)
        val store = ReviewStore(app, name)
        val restored = store.load(review)
        assertEquals(first, restored)
        assertEquals(first, restored.choose(review, 0, (first.answers.first() + 1) % 3))
        assertEquals(ReviewProgress(), ReviewStore(app, "another topic").load(review))
        val perfect = review.questions.indices.drop(1).fold(restored) { state, i ->
            state.choose(review, i, review.questions[i].answer)
        }
        store.save(perfect)
        assertEquals(review.questions.size, store.load(review).score(review))
        store.save(perfect.retry())
        assertTrue(store.load(review).answers.isEmpty())
        val missed = review.questions.indices.fold(store.load(review)) { state, i ->
            val q = review.questions[i]
            state.choose(review, i, (q.answer + 1) % q.choices.size)
        }
        store.save(missed)
        assertEquals(0, store.load(review).score(review))
        assertEquals(review.questions.size, store.load(review).best)
    }
}
