package com.algoforge.dsa

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReadingToolsTest {
    @Test fun marksAndCompletionSurviveReopeningAndCanBeRemovedIndependently() {
        val app = RuntimeEnvironment.getApplication()
        val note = ReadingMark("arrays", 5, "note")
        val first = note.copy(kind = "highlight")
        val second = first.copy(offset = 8)
        val bookmark = ReadingMark("lists", 5, "animation")
        ReadingTools(app).apply {
            save(note, "Review boundary cases")
            save(first, "Repeat.")
            save(second, "Repeat.")
            save(bookmark, "Insert")
            toggleChapter("arrays/3")
            rememberFrame("110", 4)
            typography(20, 11)
        }
        ReadingTools(app).apply {
            assertEquals(4, savedCount)
            assertEquals("Review boundary cases", get(note))
            assertEquals("Insert", get(bookmark))
            assertTrue(completedAt.getValue("arrays/3") > 0)
            assertEquals(4, frame("110"))
            assertEquals(20, fontSize)
            assertEquals(11, spacing)
            save(first, null)
            save(note, " ")
            toggleChapter("arrays/3")
        }
        ReadingTools(app).apply {
            assertEquals(2, savedCount)
            assertNull(get(note))
            assertNull(get(first))
            assertEquals("Repeat.", get(second))
            assertTrue(completedAt.isEmpty())
        }
    }

    @Test fun rangesKeepRepeatedSentencesDistinct() {
        val text = "Repeat. Repeat.  Try 3.14 next!"
        val ranges = readingSentences(text)
        assertEquals(listOf("Repeat.", "Repeat.", "Try 3.14 next!"), ranges.map { text.substring(it) })
        assertEquals(8, ranges[1].first)
        assertTrue(readingSentences("").isEmpty())
    }

    @Test fun estimatesRoundUpAtTwoHundredWordsPerMinute() {
        assertEquals(0, remainingMinutes(0))
        assertEquals(1, remainingMinutes(200))
        assertEquals(2, remainingMinutes(201))
    }
}
