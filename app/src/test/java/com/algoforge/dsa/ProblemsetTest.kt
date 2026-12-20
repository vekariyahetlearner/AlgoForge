package com.algoforge.dsa

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class ProblemsetTest {
    private fun page(slugs: List<String>, total: Int, user: String = "Alice", signed: Boolean = true): JSONObject {
        val rows = slugs.joinToString(",") { """{"titleSlug":"$it","status":"ac"}""" }
        return JSONObject("""{"data":{"userStatus":{"username":"$user","isSignedIn":$signed},
            "questionList":{"totalNum":$total,"data":[$rows]}}}""")
    }

    @Test fun coversEveryCourseProblemAndOutsideSolvesAcrossShortPages() {
        val course = RuntimeEnvironment.getApplication().readCourse()
        val slugs = course.problems.map { it.leetCodeSlug } + "outside-course"
        val pages = AcceptedPages("alice")
        for (chunk in slugs.chunked(93)) {
            assertFalse(pages.complete)
            pages.append(page(chunk,slugs.size))
        }
        assertTrue(pages.complete)
        assertEquals(601,pages.offset)
        val profile = LeetCodeProfile("alice",601,201,200,200,null,emptySet(),100)
        val result = fullProfile(profile,pages.result())
        assertEquals(600,course.problems.count { it.leetCodeSlug in result.slugs })
        assertTrue(result.fullSyncAt > 0)
        assertThrows(ProfileError::class.java) { fullProfile(profile,slugs.take(20).toSet()) }
    }

    @Test fun rejectsWrongAccountSignedOutAndPartialResults() {
        val pages = AcceptedPages("Alice")
        assertThrows(ProfileError::class.java) { pages.append(page(emptyList(),0,"Bob")) }
        assertThrows(ProfileError::class.java) { pages.append(page(emptyList(),0,signed=false)) }
        pages.append(page(listOf("two-sum"),2))
        assertThrows(IllegalStateException::class.java) { pages.result() }
        assertThrows(ProfileError::class.java) { pages.append(page(emptyList(),2)) }
        assertThrows(ProfileError::class.java) { pages.append(page(listOf("3sum"),3)) }
        assertThrows(ProfileError::class.java) { pages.append(page(listOf("two-sum"),2)) }
    }

}
