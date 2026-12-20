package com.algoforge.dsa

import android.app.job.JobScheduler
import android.net.Uri
import org.json.JSONObject
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class LeetCodeSyncTest {
    @Test fun scheduleIsHourlyNetworkBoundPersistentAndUnique() {
        val app = RuntimeEnvironment.getApplication()
        val scheduler = app.getSystemService(JobScheduler::class.java)
        assertTrue(scheduleSync(app))
        assertTrue(scheduleSync(app))
        val jobs = scheduler.allPendingJobs.filter { it.service.className == LeetCodeSyncJob::class.java.name }
        val job = jobs.single()
        assertTrue(job.isPeriodic)
        assertTrue(job.isPersisted)
        assertEquals(3_600_000L,job.intervalMillis)
        assertNotNull(job.requiredNetwork)
        cancelSync(app)
        assertNull(scheduler.getPendingJob(job.id))
    }

    @Test fun signedInIdentityIsRequiredAndCannotMixAccounts() {
        val user = JSONObject("""{"data":{"userStatus":{"isSignedIn":true,"username":"Alice"}}}""")
        assertEquals("Alice",signedInUser(user,null))
        assertEquals("Alice",signedInUser(user,"alice"))
        assertThrows(LoginRequired::class.java) { signedInUser(user,"other") }
        user.getJSONObject("data").getJSONObject("userStatus").put("isSignedIn",false)
        assertThrows(LoginRequired::class.java) { signedInUser(user,null) }
    }

    @Test fun fullRefreshOnChangesManualRequestAndDailyReconciliation() {
        val p = LeetCodeProfile("alice",1,1,0,0,null,setOf("two-sum"),1000,1000)
        assertTrue(needsAllPages(null,1,2000,false))
        assertFalse(needsAllPages(p,1,SYNC_HOUR+1000,false))
        assertTrue(needsAllPages(p,2,SYNC_HOUR+1000,false))
        assertTrue(needsAllPages(p,1,SYNC_HOUR+1000,true))
        assertTrue(needsAllPages(p,1,24*SYNC_HOUR+1000,false))
        assertTrue(needsAllPages(p.copy(fullSyncAt=0),1,2000,false))
    }

    @Test fun unchangedSolvesStillRefreshTheHeatmapAndChangedTotalsReadAllPages() = runBlocking {
        val today = LocalDate.of(2026,12,20)
        val before = LeetCodeProfile("alice",1,1,0,0,null,setOf("two-sum"),10,10,
            SubmissionCalendar(1,mapOf(today to 1)))
        val calendar = SubmissionCalendar(1,mapOf(today to 6))
        val offsets = mutableListOf<Int>()
        var total = 1
        fun page(offset: Int): JSONObject {
            offsets.add(offset)
            val slug = if (offset==0) "two-sum" else "3sum"
            return JSONObject("""{"data":{"userStatus":{"isSignedIn":true,"username":"Alice"},
                "questionList":{"totalNum":$total,"data":[{"titleSlug":"$slug","status":"ac"}]}}}""")
        }
        val refreshed = syncProfile(before,false,::page) { name, previous ->
            assertEquals("Alice",name)
            previous!!.copy(updated=1000,calendar=calendar)
        }
        assertEquals(calendar,refreshed.calendar)
        assertEquals(before.fullSyncAt,refreshed.fullSyncAt)
        assertEquals(listOf(0),offsets)
        offsets.clear()
        total = 2
        val added = syncProfile(refreshed,false,::page) { _, previous ->
            previous!!.copy(total=2,updated=2000)
        }
        assertEquals(listOf(0,1),offsets)
        assertEquals(setOf("two-sum","3sum"),added.slugs)
    }

    @Test fun returningFromLeetCodeRefreshesOnceEvenAfterProcessRestartAndRecentSync() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        var calls = 0
        val calendar = SubmissionCalendar(1,mapOf(LocalDate.of(2026,12,20) to 1))
        fun account() = LeetCodeAccount(app) { _, _ ->
            calls++
            val accepted = if (calls == 1) emptySet() else setOf("two-sum")
            LeetCodeProfile("alice",accepted.size,accepted.size,0,0,null,accepted,
                System.currentTimeMillis(),System.currentTimeMillis(),calendar)
        }
        val first = account()
        assertTrue(first.sync(signingIn=true))
        first.onLinkOpened(Uri.parse("https://leetcode.com/problems/two-sum/"))
        val restored = account()
        restored.syncOnResume()
        assertEquals(setOf("two-sum"),restored.solvedSlugs)
        restored.syncOnResume()
        assertEquals(2,calls)
        restored.onLinkOpened(Uri.parse("https://www.leetcode.com/discuss/"))
        restored.syncOnResume()
        assertEquals(3,calls)
        for (host in listOf("example.com","fakeleetcode.com","leetcode.com.example.com")) {
            restored.onLinkOpened(Uri.parse("https://$host/"))
            restored.syncOnResume()
        }
        assertEquals(3,calls)
        cancelSync(app)
    }

    @Test fun multipleResumesDuringAnOlderSyncQueueOneFollowUp() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        var calls = 0
        lateinit var account: LeetCodeAccount
        account = LeetCodeAccount(app) { _, _ ->
            calls++
            if (calls == 2) {
                account.onLinkOpened(Uri.parse("https://leetcode.com/problems/two-sum/"))
                account.syncOnResume()
                account.syncOnResume()
            }
            LeetCodeProfile("alice",0,0,0,0,null,emptySet(),System.currentTimeMillis(),
                System.currentTimeMillis(),SubmissionCalendar(0,emptyMap()))
        }
        assertTrue(account.sync(signingIn=true))
        assertTrue(account.sync())
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(3,calls)
        account.syncOnResume()
        assertEquals(3,calls)
        cancelSync(app)
    }
}
