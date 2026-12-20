package com.algoforge.dsa

import org.junit.Assert.*
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LeetCodeAccountTest {
    private val response = """
        {"data":{"matchedUser":{"username":"example","submitStatsGlobal":{"acSubmissionNum":[
        {"difficulty":"All","count":12},{"difficulty":"Hard","count":2},
        {"difficulty":"Easy","count":7},{"difficulty":"Medium","count":3}]}},
        "userContestRanking":{"rating":1600.8},
        "recentAcSubmissionList":[{"titleSlug":"3sum"},{"titleSlug":"3sum"},{"titleSlug":"two-sum"}]}}
    """

    @Test fun parsesPublicStatsAndMatchesCatalog() {
        val profile = parseLeetCode(response)
        assertEquals(listOf(12, 7, 3, 2, 1601), listOf(profile.total, profile.easy,
            profile.medium, profile.hard, profile.rating))
        assertEquals(setOf("3sum", "two-sum"), profile.slugs)
        val course = RuntimeEnvironment.getApplication().readCourse()
        assertEquals(600, course.problems.map { it.leetCodeSlug }.distinct().size)
        assertEquals(2, course.problems.count { it.leetCodeSlug in profile.slugs })
    }

    @Test fun preservesEarlierMatchesOnlyForSameProfile() {
        val previous = parseLeetCode(response)
        val next = response.replace("two-sum", "4sum").replace("""{"rating":1600.8}""", "null")
        val updated = parseLeetCode(next, previous)
        assertNull(updated.rating)
        assertEquals(listOf("3sum", "4sum", "two-sum"), updated.slugs.toList())
        assertFalse("two-sum" in parseLeetCode(next.replace("example", "other"), previous).slugs)
    }

    @Test fun rejectsMissingOrPartialProfile() {
        assertThrows(Exception::class.java) { parseLeetCode("""{"data":{"matchedUser":null}}""") }
        assertThrows(Exception::class.java) {
            parseLeetCode(response.replaceFirst("{", """{"errors":[{"message":"unavailable"}],"""))
        }
    }

    @Test fun submissionStreakCrossesNewYearAndPreservesProfileBest() {
        val first = LocalDate.of(2026,1,1)
        val calendar = SubmissionCalendar(17,mapOf(first to 4,first.plusDays(1) to 1))
        val older = SubmissionCalendar(24,mapOf(first.minusDays(1) to 2))
        val root = JSONObject(response)
        root.getJSONObject("data").getJSONObject("matchedUser")
            .put("userCalendar",calendar.encode()).put("previousYear",older.encode())
        val result = requireNotNull(parseLeetCode(root.toString()).calendar)
        assertEquals(17,result.best)
        assertEquals(4,result.counts[first])
        assertEquals(3,streak(first.plusDays(1),result.counts.keys))
        assertEquals(3,streak(first.plusDays(2),result.counts.keys))
        assertEquals(0,streak(first.plusDays(3),result.counts.keys))
        assertEquals(result,SubmissionCalendar.read(result.encode()))
    }

    @Test fun utcDatesAndZeroCountsAreIndependentOfPhoneTimezone() {
        val data = JSONObject().put("streak",1)
            .put("submissionCalendar","""{"1767225600":6,"1767312000":0}""")
        assertEquals(mapOf(LocalDate.of(2026,1,1) to 6),SubmissionCalendar.read(data).counts)
        assertNull(parseLeetCode(response).calendar)
    }

    @Test fun unbrokenStreakLoadsOnlyTheExtraYearsNeeded() {
        val today = LocalDate.of(2026,1,1)
        val dates = (0L..365L).associate { today.minusDays(it) to 1 }
        val extended = SubmissionCalendar(365,dates).extendRun(today) { year ->
            assertEquals(2024,year)
            SubmissionCalendar(1,mapOf(LocalDate.of(year,12,31) to 5))
        }
        assertEquals(367,streak(today,extended.counts.keys))
        SubmissionCalendar(0,emptyMap()).extendRun(today) { error("Unexpected request") }
    }

    @Test fun leetCodeIdentityIsCachedAndNeverInheritedFromAnotherAccount() = kotlinx.coroutines.runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val data = JSONObject(response)
        val fields = JSONObject("""{"realName":"  Alice  ","userAvatar":"https://assets.leetcode.com/users/a.png","ranking":42}""")
        data.getJSONObject("data").getJSONObject("matchedUser").put("profile",fields)
        val profile = parseLeetCode(data.toString())
        val identity = LeetCodeIdentity("Alice","https://assets.leetcode.com/users/a.png",42)
        assertEquals(identity,profile.identity)
        assertNotNull(photoUrl(identity.userAvatar))
        assertNull(photoUrl("https://assets.leetcode.com.example.org/photo.png"))
        assertNull(photoUrl("http://assets.leetcode.com/photo.png"))
        val account = LeetCodeAccount(app) { _,_ -> profile }
        assertTrue(account.sync(signingIn=true))
        assertEquals(identity,LeetCodeAccount(app).profile?.identity)
        cancelSync(app)
        assertNull(parseLeetCode(response.replace("example","other"),profile).identity)
        fields.put("realName",JSONObject.NULL).put("ranking",0).remove("userAvatar")
        assertEquals(LeetCodeIdentity("","",null),parseLeetCode(data.toString(),profile).identity)
    }

    @Test fun copiedSolutionsUseFullFormattedTextAndPreserveDiagrams() {
        val app = RuntimeEnvironment.getApplication()
        val clipboard = ClipboardCode(app)
        val original = app.readCourse().problems.asSequence().flatMap { app.readBlocks(it.id).asSequence() }
            .first { it.type == "solution" && "//" in it.text && it.text.lines().size > 24 }.text
        val copy = clipboard.lookup("C++",original)
        assertFalse(copy.contains("//"))
        assertTrue(copy.contains("class Solution"))
        assertTrue(copy.endsWith("};"))
        assertTrue(copy.contains("\n    "))
        assertEquals("A // B",clipboard.lookup("","A // B"))
    }
}
