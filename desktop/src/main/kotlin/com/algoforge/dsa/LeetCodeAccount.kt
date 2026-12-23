package com.algoforge.dsa

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

internal val Exercise.leetCodeSlug: String
    get() = leetcode.trimEnd('/').substringAfterLast('/').lowercase()

internal data class LeetCodeProfile(
    val username: String, val total: Int, val easy: Int, val medium: Int, val hard: Int,
    val rating: Int?, val slugs: Set<String>, val updated: Long, val fullSyncAt: Long = 0,
    val calendar: SubmissionCalendar? = null,
    val identity: LeetCodeIdentity? = null,
)

internal data class LeetCodeIdentity(val realName: String, val userAvatar: String, val ranking: Int?) {
    fun encode() = JSONObject().put("realName", realName).put("userAvatar", userAvatar).put("ranking", ranking)

    companion object {
        fun read(data: JSONObject): LeetCodeIdentity {
            fun field(key: String) = if (data.isNull(key)) "" else data.optString(key).trim()
            return LeetCodeIdentity(field("realName"), field("userAvatar"), data.optInt("ranking").takeIf { it > 0 })
        }
    }
}

internal data class SubmissionCalendar(val best: Int, val counts: Map<LocalDate, Int>) {
    fun encode() = JSONObject().put("streak", best).put(
        "submissionCalendar",
        JSONObject(counts.mapKeys { it.key.toEpochDay().times(86400L).toString() }).toString(),
    )

    companion object {
        fun read(data: JSONObject): SubmissionCalendar {
            val entries = JSONObject(data.getString("submissionCalendar"))
            val counts = buildMap {
                entries.keys().forEach { key ->
                    val count = entries.getInt(key)
                    if (count > 0) put(Instant.ofEpochSecond(key.toLong()).atZone(ZoneOffset.UTC).toLocalDate(), count)
                }
            }
            return SubmissionCalendar(data.getInt("streak"), counts)
        }
    }
}

internal open class ProfileError(message: String) : Exception(message)

internal fun parseLeetCode(response: String, previous: LeetCodeProfile? = null): LeetCodeProfile {
    val root = JSONObject(response)
    val data = root.optJSONObject("data")
    if (data != null && data.has("matchedUser") && data.isNull("matchedUser")) {
        throw ProfileError("Public profile unavailable. Check the username and try again.")
    }
    if (data == null || (root.optJSONArray("errors")?.length() ?: 0) > 0) {
        throw ProfileError("LeetCode couldn't load the full profile. Try again later.")
    }
    val user = data.getJSONObject("matchedUser")
    val name = user.getString("username")
    val stats = user.getJSONObject("submitStatsGlobal").getJSONArray("acSubmissionNum")
    val counts = (0 until stats.length()).associate {
        val stat = stats.getJSONObject(it)
        stat.getString("difficulty") to stat.getInt("count")
    }
    val rating = data.optJSONObject("userContestRanking")?.getDouble("rating")?.roundToInt()
    val recent = data.getJSONArray("recentAcSubmissionList")
    val slugs = buildSet {
        for (i in 0 until recent.length()) add(recent.getJSONObject(i).getString("titleSlug").lowercase())
        if (previous != null && previous.username.equals(name, true)) addAll(previous.slugs)
    }
    val prior = previous?.takeIf { it.username.equals(name, true) }
    val calendar = user.optJSONObject("userCalendar")?.let { current ->
        val period = SubmissionCalendar.read(current)
        val older = user.optJSONObject("previousYear")?.let(SubmissionCalendar::read)
        period.copy(counts = older?.counts.orEmpty() + period.counts)
    }
    return LeetCodeProfile(
        name, counts.getValue("All"), counts.getValue("Easy"),
        counts.getValue("Medium"), counts.getValue("Hard"), rating, slugs, System.currentTimeMillis(),
        prior?.fullSyncAt ?: 0, calendar, user.optJSONObject("profile")?.let(LeetCodeIdentity::read),
    )
}

internal fun SubmissionCalendar.extendRun(today: LocalDate, load: (Int) -> SubmissionCalendar): SubmissionCalendar {
    var first = today.minusYears(1).withDayOfYear(1)
    var day = if (today in counts) today else today.minusDays(1)
    var days = counts
    while (day in days) {
        if (day == first && first.year > 2011) {
            first = first.minusYears(1)
            days = load(first.year).counts + days
        }
        day = day.minusDays(1)
    }
    return copy(counts = days)
}

private fun fetchLeetCode(username: String, previous: LeetCodeProfile?): LeetCodeProfile {
    val query = """
        query PublicProfile(${'$'}username: String!) {
          matchedUser(username: ${'$'}username) {
            username profile { realName userAvatar ranking }
            submitStatsGlobal { acSubmissionNum { difficulty count } }
            userCalendar { streak submissionCalendar }
            previousYear: userCalendar(year: ${LocalDate.now(ZoneOffset.UTC).year - 1}) { streak submissionCalendar }
          }
          userContestRanking(username: ${'$'}username) { rating }
          recentAcSubmissionList(username: ${'$'}username, limit: 20) { titleSlug }
        }
    """.trimIndent()
    val profile = parseLeetCode(requestProfile(username, query, cookies = null), previous)
    val calendar = profile.calendar ?: return profile
    val extended = calendar.extendRun(LocalDate.now(ZoneOffset.UTC)) { year ->
        val history = """query Calendar(${'$'}username: String!) {
            matchedUser(username: ${'$'}username) { userCalendar(year: $year) { streak submissionCalendar } }
        }"""
        val user = JSONObject(requestProfile(username, history, cookies = null)).getJSONObject("data").getJSONObject("matchedUser")
        SubmissionCalendar.read(user.getJSONObject("userCalendar"))
    }
    return profile.copy(calendar = extended)
}

private const val ENDPOINT = "https://leetcode.com/graphql/"

private fun requestProfile(username: String, query: String, cookies: String?): String {
    val body = JSONObject().put("query", query).put("variables", JSONObject().put("username", username))
    val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 10000
        connection.readTimeout = 15000
        connection.instanceFollowRedirects = false
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Referer", "https://leetcode.com/")
        if (!cookies.isNullOrBlank()) {
            connection.setRequestProperty("Cookie", cookies)
            connection.setRequestProperty("Origin", "https://leetcode.com")
            cookies.split(';').map { it.trim() }.firstOrNull { it.startsWith("csrftoken=") }
                ?.let { connection.setRequestProperty("X-CSRFToken", it.substringAfter('=')) }
        }
        connection.outputStream.use { it.write(body.toString().toByteArray()) }
        when (connection.responseCode) {
            200 -> connection.inputStream.bufferedReader().use { it.readText() }
            401, 403 -> throw LoginRequired("LeetCode needs you to sign in again.")
            429 -> throw ProfileError("Too many requests. Wait a few minutes and retry.")
            else -> throw ProfileError("LeetCode is unavailable. Try again later.")
        }
    } finally {
        connection.disconnect()
    }
}

internal const val SYNC_HOUR = 3_600_000L

internal fun needsAllPages(previous: LeetCodeProfile?, total: Int, now: Long, force: Boolean) =
    force || previous == null || previous.total != total || previous.fullSyncAt == 0L ||
        previous.slugs.size < total || now - previous.fullSyncAt !in 0 until 24 * SYNC_HOUR

internal suspend fun syncProfile(
    previous: LeetCodeProfile?,
    force: Boolean,
    cookies: String?,
): LeetCodeProfile {
    if (cookies.isNullOrBlank()) {
        val name = previous?.username ?: throw LoginRequired("Sign in to LeetCode in the browser tab to resume sync.")
        return fetchLeetCode(name, previous)
    }
    fun acceptedPage(offset: Int): JSONObject {
        val query = """query CourseSolved {
                userStatus {isSignedIn username}
                questionList(categorySlug:"",skip:$offset,limit:100,filters:{status:AC}) {
                    totalNum data {titleSlug status}
                }
            }"""
        return JSONObject(requestProfile("", query, cookies = cookies))
    }
    val first = acceptedPage(0)
    val name = signedInUser(first, previous?.username)
    val pages = AcceptedPages(name)
    pages.append(first)
    currentCoroutineContext().ensureActive()
    val fresh = fetchLeetCode(name, previous)
    if (!fresh.username.equals(name, true)) throw LoginRequired("LeetCode account changed. Sign in again.")
    if (fresh.calendar == null) throw ProfileError("LeetCode's activity calendar is unavailable. Try again later.")
    if (pages.total == fresh.total && !needsAllPages(previous, pages.total, fresh.updated, force)) {
        return fresh
    }
    while (!pages.complete) {
        currentCoroutineContext().ensureActive()
        pages.append(acceptedPage(pages.offset))
    }
    return fullProfile(fresh, pages.result())
}

class LeetCodeAccount internal constructor(
    private val application: Application,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = application.getSharedPreferences("leetcode", 0)

    private fun restore(): LeetCodeProfile? = runCatching {
        val data = JSONObject(prefs.getString("profile", null) ?: return null)
        val slugs = data.getJSONArray("slugs")
        LeetCodeProfile(
            data.getString("username"), data.getInt("total"), data.getInt("easy"),
            data.getInt("medium"), data.getInt("hard"), data.optInt("rating", -1).takeIf { it >= 0 },
            List(slugs.length()) { slugs.getString(it) }.toSet(), data.getLong("updated"), data.optLong("fullSyncAt", 0),
            data.optJSONObject("calendar")?.let(SubmissionCalendar::read),
            data.optJSONObject("identity")?.let(LeetCodeIdentity::read),
        )
    }.getOrNull()

    internal var profile by mutableStateOf(restore())
        private set
    val solvedSlugs: Set<String> get() = profile?.slugs.orEmpty()
    internal var loading by mutableStateOf(false)
        private set
    internal var error by mutableStateOf<String?>(null)
        private set
    internal var needsLogin by mutableStateOf(
        prefs.getBoolean("needsLogin", (profile?.fullSyncAt ?: 0L) == 0L),
    )
        private set
    internal var scheduled by mutableStateOf(false)
        private set
    private var lastCheck = 0L
    private var generation = 0
    private var returnQueued = false

    private suspend fun resolveCookies(): String? {
        val app = application as? AlgoForgeApplication
        val live = app?.browser?.readLeetCodeCookies()
        if (!live.isNullOrBlank()) {
            prefs.edit().putString("cookieHeader", live).apply()
            return live
        }
        return prefs.getString("cookieHeader", null)?.takeIf { it.isNotBlank() }
    }

    internal suspend fun connectPublic(username: String): Boolean {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) {
            error = "Enter a LeetCode username."
            return false
        }
        if (loading) return false
        val start = generation
        loading = true
        error = null
        try {
            val result = withContext(Dispatchers.IO) { fetchLeetCode(clean, profile?.takeIf { it.username.equals(clean, true) }) }
            if (start != generation) return false
            prefs.edit().remove("cookieHeader").apply()
            save(result)
            needsLogin = false
            scheduled = scheduleSync(application)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (start != generation) return false
            error = when (e) {
                is ProfileError -> e.message
                is java.io.IOException -> "Can't reach LeetCode. Check your internet connection."
                else -> "Couldn’t load LeetCode profile. Try again later."
            }
            return false
        } finally {
            if (start == generation) loading = false
        }
    }

    internal fun onLinkOpened(uri: Uri) {
        val user = profile?.username ?: return
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return
        if (needsLogin || uri.scheme != "https" || (host != "leetcode.com" && !host.endsWith(".leetcode.com"))) return
        prefs.edit().putString("returnFromLeetCode", user).apply()
    }

    internal fun onForeground() {
        if (profile == null || needsLogin) return
        scheduled = scheduleSync(application)
        scope.launch { syncOnResume() }
    }

    internal suspend fun syncOnResume() {
        val user = profile?.username ?: return
        if (needsLogin) return
        if (prefs.getString("returnFromLeetCode", null) != user) {
            syncIfDue()
            return
        }
        if (loading) {
            returnQueued = true
            return
        }
        prefs.edit().remove("returnFromLeetCode").apply()
        sync()
    }

    internal suspend fun syncIfDue() {
        val previous = profile ?: return
        val now = System.currentTimeMillis()
        if (needsLogin || now - lastCheck in 0 until 5 * 60_000L) return
        if (previous.identity == null || previous.calendar == null || now - previous.updated !in 0 until 15 * 60_000L) {
            sync()
        }
    }

    internal fun refresh() {
        scope.launch { sync(force = true) }
    }

    internal suspend fun sync(force: Boolean = false, signingIn: Boolean = false): Boolean {
        if (loading || (!signingIn && (needsLogin || profile == null))) return false
        val start = generation
        val previous = profile
        lastCheck = System.currentTimeMillis()
        loading = true
        error = null
        try {
            val cookies = resolveCookies()
            if (signingIn && cookies.isNullOrBlank()) {
                throw LoginRequired("Sign in to LeetCode in the browser pane first, then click Finish sign-in.")
            }
            val result = withContext(Dispatchers.IO) { syncProfile(previous, force || signingIn, cookies) }
            if (start != generation) return false
            save(result)
            needsLogin = false
            if (signingIn) scheduled = scheduleSync(application)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (start != generation) return false
            if (e is LoginRequired) {
                needsLogin = true
                prefs.edit().putBoolean("needsLogin", true).apply()
                if (signingIn || scheduled) cancelSync(application)
            }
            error = when (e) {
                is ProfileError -> e.message
                is java.io.IOException -> "Can't reach LeetCode. Saved activity is still available."
                else -> "Couldn’t update LeetCode. Try again later."
            }
            return false
        } finally {
            if (start == generation) {
                loading = false
                if (returnQueued) {
                    returnQueued = false
                    scope.launch { syncOnResume() }
                }
            }
        }
    }

    private fun save(result: LeetCodeProfile) {
        val cached = JSONObject().put("username", result.username).put("total", result.total)
            .put("easy", result.easy).put("medium", result.medium).put("hard", result.hard)
            .put("rating", result.rating ?: -1).put("updated", result.updated)
            .put("slugs", JSONArray(result.slugs)).put("fullSyncAt", result.fullSyncAt)
        result.identity?.let { cached.put("identity", it.encode()) }
        result.calendar?.let { cached.put("calendar", it.encode()) }
        prefs.edit().putString("profile", cached.toString()).putBoolean("needsLogin", false).apply()
        profile = result
    }

    internal fun disconnect() {
        (application as? AlgoForgeApplication)?.browser?.clearLeetCodeCookies()
        application.cacheDir.resolve("leetcode-photo").delete()
        generation++
        returnQueued = false
        cancelSync(application)
        needsLogin = true
        scheduled = false
        prefs.edit().clear().apply()
        profile = null
        loading = false
        error = null
    }
}
